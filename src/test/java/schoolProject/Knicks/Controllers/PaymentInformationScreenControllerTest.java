package schoolProject.Knicks.Controllers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mockStatic;

import javafx.event.ActionEvent;
import javafx.scene.Scene;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import schoolProject.Knicks.UiDialogs;
import schoolProject.Knicks.Models.Customer;
import schoolProject.Knicks.Models.Payment;
import schoolProject.Knicks.support.AbstractParkifyTest;
import schoolProject.Knicks.support.FxTestSupport;
import schoolProject.Knicks.support.JavaFxTestSupport;

class PaymentInformationScreenControllerTest extends AbstractParkifyTest {

    private FxTestSupport.Loaded<PaymentInformationScreenController> loaded;

    @BeforeEach
    void seedAndLoadScreen() throws Exception {
        seedApplicationData();
        loaded = FxTestSupport.load("PaymentInformationScreen");
    }

    @AfterEach
    void removeScene() {
        FxTestSupport.clearScene();
    }

    @Test
    void initializeLoadsTheCustomersCardsAndMasksLongNumbers() {
        JavaFxTestSupport.run(() -> {
            TableView<Payment> table = table();
            assertEquals(1, table.getItems().size());
            assertNotNull(table.getPlaceholder());
            assertNotNull(table.getColumnResizePolicy());

            TableColumn<Payment, String> column = cardColumn();
            Payment payment = table.getItems().get(0);
            String shown = column.getCellValueFactory()
                    .call(new TableColumn.CellDataFeatures<>(null, column, payment)).getValue();
            assertEquals("\u2022\u2022\u2022\u2022 3451", shown);
        });
    }

    @Test
    void masksShortCardNumbersWithoutSlicing() {
        Customer customer = h2db.getCurrentUser().getCustomer();
        paymentRepo.save(Payment.builder()
                .number(1234)
                .name("Short")
                .month(1)
                .year(2030)
                .cvv(999)
                .customer(customer)
                .build());
        loaded = FxTestSupport.load("PaymentInformationScreen");

        JavaFxTestSupport.run(() -> {
            TableView<Payment> table = table();
            Payment payment = table.getItems().stream()
                    .filter(candidate -> candidate.getNumber() == 1234)
                    .findFirst()
                    .orElseThrow();
            TableColumn<Payment, String> column = cardColumn();
            String shown = column.getCellValueFactory()
                    .call(new TableColumn.CellDataFeatures<>(null, column, payment)).getValue();
            assertEquals("\u2022\u2022\u2022\u2022 1234", shown);
        });
    }

    @Test
    void warnsWhenAnyFieldIsMissing() {
        JavaFxTestSupport.run(() -> {
            setField("cardNumberLoader", "4000123412341234");
            try (MockedStatic<UiDialogs> dialogs = mockStatic(UiDialogs.class)) {
                loaded.controller().loadPaymentInformationInputs(new ActionEvent());
                dialogs.verify(() -> UiDialogs.warning(any(), any(), any()));
            }
        });
    }

    @Test
    void warnsForEachMissingFieldIndividually() {
        JavaFxTestSupport.run(() -> {
            try (MockedStatic<UiDialogs> dialogs = mockStatic(UiDialogs.class)) {
                fillAllFields("4000123412341234", "12/30", "123");
                setField("cardNumberLoader", "");
                loaded.controller().loadPaymentInformationInputs(new ActionEvent());

                fillAllFields("4000123412341234", "", "123");
                loaded.controller().loadPaymentInformationInputs(new ActionEvent());

                fillAllFields("4000123412341234", "12/30", "");
                loaded.controller().loadPaymentInformationInputs(new ActionEvent());

                fillAllFields("4000123412341234", "12/30", "123");
                setField("nameLoader", "");
                loaded.controller().loadPaymentInformationInputs(new ActionEvent());

                dialogs.verify(() -> UiDialogs.warning(any(), any(), any()),
                        org.mockito.Mockito.times(4));
            }
        });
    }

    @Test
    void warnsWhenNoCustomerIsSignedIn() {
        h2db.getCurrentUser().setCustomer(null);
        loaded = FxTestSupport.load("PaymentInformationScreen");

        JavaFxTestSupport.run(() -> {
            fillAllFields("4000123412341234", "12/30", "123");
            try (MockedStatic<UiDialogs> dialogs = mockStatic(UiDialogs.class)) {
                loaded.controller().loadPaymentInformationInputs(new ActionEvent());
                dialogs.verify(() -> UiDialogs.warning(any(), any(), any()));
            }
        });
    }

    @Test
    void rejectsInvalidCardNumbersExpirationsAndCvvs() {
        JavaFxTestSupport.run(() -> {
            try (MockedStatic<UiDialogs> dialogs = mockStatic(UiDialogs.class)) {
                fillAllFields("123456789012", "12/30", "123");
                loaded.controller().loadPaymentInformationInputs(new ActionEvent());

                fillAllFields("4000123412341234", "13/30", "123");
                loaded.controller().loadPaymentInformationInputs(new ActionEvent());

                fillAllFields("4000123412341234", "1/30", "123");
                loaded.controller().loadPaymentInformationInputs(new ActionEvent());

                fillAllFields("4000123412341234", "12/30", "12");
                loaded.controller().loadPaymentInformationInputs(new ActionEvent());

                fillAllFields("9999999999999999999", "12/30", "123");
                loaded.controller().loadPaymentInformationInputs(new ActionEvent());

                dialogs.verify(() -> UiDialogs.warning(any(), any(), any()),
                        org.mockito.Mockito.times(5));
            }
            assertEquals(1, paymentRepo.count());
        });
    }

    @Test
    void addsACardWithATwoDigitExpirationYear() {
        JavaFxTestSupport.run(() -> {
            fillAllFields("4000123412341234", "12/30", "123");
            loaded.controller().loadPaymentInformationInputs(new ActionEvent());

            Payment payment = paymentRepo.findAll().stream()
                    .filter(candidate -> candidate.getNumber() == 4000123412341234L)
                    .findFirst()
                    .orElseThrow();
            assertEquals(12, payment.getMonth());
            assertEquals(2030, payment.getYear());
            assertEquals(123, payment.getCvv());
            assertEquals(2, table().getItems().size());
            assertEquals("", ((TextField) loaded.root().lookup("#cardNumberLoader")).getText());
        });
    }

    @Test
    void addsACardWithAFourDigitExpirationYear() {
        JavaFxTestSupport.run(() -> {
            fillAllFields("4000123412341234", "01/2031", "9999");
            loaded.controller().loadPaymentInformationInputs(new ActionEvent());

            Payment payment = paymentRepo.findAll().stream()
                    .filter(candidate -> candidate.getNumber() == 4000123412341234L)
                    .findFirst()
                    .orElseThrow();
            assertEquals(1, payment.getMonth());
            assertEquals(2031, payment.getYear());
            assertEquals(9999, payment.getCvv());
        });
    }

    @Test
    void initializeToleratesAMissingTableReference() throws Exception {
        PaymentInformationScreenController controller = new PaymentInformationScreenController();
        setPrivate(controller, "cardNumberLoader", new TextField());
        setPrivate(controller, "expirationLoader", new TextField());
        setPrivate(controller, "cvvLoader", new TextField());
        setPrivate(controller, "nameLoader", new TextField());
        setPrivate(controller, "cardNumberEntry", new TableColumn<Payment, String>());
        setPrivate(controller, "monthEntry", new TableColumn<Payment, Integer>());
        setPrivate(controller, "yearEntry", new TableColumn<Payment, Integer>());
        setPrivate(controller, "cvvEntry", new TableColumn<Payment, Integer>());
        setPrivate(controller, "nameEntry", new TableColumn<Payment, String>());

        JavaFxTestSupport.run(controller::initialize);
    }

    @Test
    void warningsUseTheWindowAsOwnerWhenTheScreenIsShown() {
        javafx.stage.Stage stage = FxTestSupport.show(loaded.root());
        try {
            JavaFxTestSupport.run(() -> {
                try (MockedStatic<UiDialogs> dialogs = mockStatic(UiDialogs.class)) {
                    setField("cardNumberLoader", "123");
                    loaded.controller().loadPaymentInformationInputs(new ActionEvent());

                    org.mockito.ArgumentCaptor<javafx.stage.Window> owner =
                            org.mockito.ArgumentCaptor.forClass(javafx.stage.Window.class);
                    dialogs.verify(() -> UiDialogs.warning(owner.capture(), any(), any()));
                    assertEquals(stage, owner.getValue());
                }
            });
        } finally {
            FxTestSupport.close(stage);
        }
    }

    @Test
    void backLinkReturnsToTheProfile() {
        Scene scene = FxTestSupport.installScene();

        JavaFxTestSupport.run(() -> {
            try {
                loaded.controller().switchToMyProfileScreen(new ActionEvent());
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
            assertTrue(scene.getRoot().getStyleClass().contains("screen"));
        });
    }

    @SuppressWarnings("unchecked")
    private TableView<Payment> table() {
        return (TableView<Payment>) loaded.root().lookup("#paymentTable");
    }

    @SuppressWarnings("unchecked")
    private TableColumn<Payment, String> cardColumn() {
        return (TableColumn<Payment, String>) table().getColumns().stream()
                .filter(column -> "cardNumberEntry".equals(column.getId()))
                .findFirst()
                .orElseThrow();
    }

    private void fillAllFields(String cardNumber, String expiration, String cvv) {
        setField("cardNumberLoader", cardNumber);
        setField("expirationLoader", expiration);
        setField("cvvLoader", cvv);
        setField("nameLoader", "Lajos");
    }

    private void setField(String id, String value) {
        ((TextField) loaded.root().lookup("#" + id)).setText(value);
    }

    private static void setPrivate(Object target, String name, Object value) throws Exception {
        java.lang.reflect.Field field = PaymentInformationScreenController.class
                .getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }
}
