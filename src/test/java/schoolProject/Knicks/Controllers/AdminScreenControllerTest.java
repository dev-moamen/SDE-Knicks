package schoolProject.Knicks.Controllers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import javafx.event.ActionEvent;
import javafx.scene.Scene;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.stage.Stage;
import javafx.util.StringConverter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import schoolProject.Knicks.Models.Car;
import schoolProject.Knicks.Models.Customer;
import schoolProject.Knicks.Models.Payment;
import schoolProject.Knicks.Models.Reservation;
import schoolProject.Knicks.Models.Transaction;
import schoolProject.Knicks.PlateScanSession;
import schoolProject.Knicks.support.AbstractParkifyTest;
import schoolProject.Knicks.support.FxTestSupport;
import schoolProject.Knicks.support.JavaFxTestSupport;

class AdminScreenControllerTest extends AbstractParkifyTest {

    private FxTestSupport.Loaded<AdminScreenController> loaded;
    private Stage stage;

    @BeforeEach
    void seedAndLoadScreen() throws Exception {
        seedApplicationData();
        loaded = FxTestSupport.load("AdminScreen");
    }

    @AfterEach
    void removeScene() {
        FxTestSupport.close(stage);
        FxTestSupport.clearScene();
    }

    @Test
    void initializeConfiguresThePickerAndShowsTheSelectedCustomer() {
        JavaFxTestSupport.run(() -> {
            ComboBox<Customer> picker = picker();
            assertEquals(1, picker.getItems().size());
            assertTrue(picker.isEditable());
            assertEquals(8, picker.getVisibleRowCount());
            assertNotNull(picker.getCellFactory());
            assertNotNull(picker.getButtonCell());

            Customer customer = picker.getItems().get(0);
            picker.setValue(customer);

            assertEquals(2, carsTable().getItems().size());
            assertEquals(1, paymentsTable().getItems().size());
            assertEquals(1, transactionsTable().getItems().size());
            String summary = summary().getText();
            assertTrue(summary.startsWith("Viewing Lajos"));
            assertTrue(summary.contains("2 vehicles"));
            assertTrue(summary.contains("1 payment method"));
            assertTrue(summary.contains("1 transaction"));

            picker.setValue(null);
            assertEquals("No customer selected", summary().getText());
            assertEquals(0, carsTable().getItems().size());
            assertEquals(0, paymentsTable().getItems().size());
            assertEquals(0, transactionsTable().getItems().size());
        });
    }

    @Test
    void appliesAScannedCarToTheMatchingCustomer() {
        Car scanned = carRepo.findAll().get(0);
        PlateScanSession.remember(scanned);
        loaded = FxTestSupport.load("AdminScreen");
        FxTestSupport.flush();

        JavaFxTestSupport.run(() -> {
            assertNotNull(picker().getValue());
            assertEquals(scanned.getCustomer().getId(), picker().getValue().getId());
            assertNotNull(carsTable().getSelectionModel().getSelectedItem());
            assertEquals(scanned.getLicensePlate(),
                    carsTable().getSelectionModel().getSelectedItem().getLicensePlate());
            assertTrue(summary().getText().startsWith("Scanned plate " + scanned.getLicensePlate()));
        });
    }

    @Test
    void ignoresAScannedCarWithoutAnOwner() {
        PlateScanSession.remember(Car.builder().licensePlate("ORPHAN1").build());
        loaded = FxTestSupport.load("AdminScreen");
        FxTestSupport.flush();

        JavaFxTestSupport.run(() -> {
            assertNull(picker().getValue());
            assertEquals("No customer selected", summary().getText());
        });
    }

    @Test
    void appliesAScanForACustomerOutsideTheLoadedPicker() {
        Customer outsider = Customer.builder().id(999).name("Outsider").build();
        PlateScanSession.remember(Car.builder()
                .licensePlate("OUT123")
                .customer(outsider)
                .build());
        loaded = FxTestSupport.load("AdminScreen");
        FxTestSupport.flush();

        JavaFxTestSupport.run(() -> {
            assertNotNull(picker().getValue());
            assertEquals(999, picker().getValue().getId());
            assertNull(carsTable().getSelectionModel().getSelectedItem());
            assertTrue(summary().getText().contains("Scanned plate OUT123"));
        });
    }

    @Test
    void selectingACustomerWithoutDataUsesPluralCounts() {
        Customer empty = customerRepo.save(Customer.builder().name("Empty").build());
        loaded = FxTestSupport.load("AdminScreen");

        JavaFxTestSupport.run(() -> {
            picker().setValue(picker().getItems().stream()
                    .filter(customer -> customer.getId() == empty.getId())
                    .findFirst()
                    .orElseThrow());
            String summary = summary().getText();
            assertTrue(summary.contains("0 vehicles"));
            assertTrue(summary.contains("0 payment methods"));
            assertTrue(summary.contains("0 transactions"));
        });
    }

    @Test
    void selectingACustomerWithOneCarUsesTheSingularVehicleLabel() {
        Customer single = customerRepo.save(Customer.builder().name("Single").build());
        carRepo.save(Car.builder()
                .licensePlate("SINGLE1")
                .manufacturer("Fiat")
                .model("500")
                .color("White")
                .year(2020)
                .customer(single)
                .build());
        loaded = FxTestSupport.load("AdminScreen");

        JavaFxTestSupport.run(() -> {
            picker().setValue(picker().getItems().stream()
                    .filter(customer -> customer.getId() == single.getId())
                    .findFirst()
                    .orElseThrow());
            assertTrue(summary().getText().contains("1 vehicle"));
        });
    }

    @Test
    void displayNameFallsBackToTheCustomerNumberAndOmitsBlankEmails() {
        JavaFxTestSupport.run(() -> {
            StringConverter<Customer> converter = picker().getConverter();
            Customer unnamed = customerRepo.save(Customer.builder().build());
            Customer blankNameWithEmail = customerRepo.save(Customer.builder()
                    .name("  ")
                    .email("blank@example.com")
                    .build());
            Customer namedWithEmail = customerRepo.save(Customer.builder()
                    .name("Jane Doe")
                    .email("jane@example.com")
                    .build());
            Customer blankEmail = customerRepo.save(Customer.builder()
                    .name("Blank Email")
                    .email("   ")
                    .build());

            assertEquals("", converter.toString(null));
            assertEquals("Customer #" + unnamed.getId() + " \u00b7 #" + unnamed.getId(),
                    converter.toString(unnamed));
            assertEquals("Customer #" + blankNameWithEmail.getId() + " \u00b7 blank@example.com",
                    converter.toString(blankNameWithEmail));
            assertEquals("Jane Doe \u00b7 jane@example.com", converter.toString(namedWithEmail));
            assertEquals("Blank Email \u00b7 #" + blankEmail.getId(),
                    converter.toString(blankEmail));
        });
    }

    @Test
    void converterResolvesExactLabelsAndFallsBackToTheFirstFilteredCustomer() {
        JavaFxTestSupport.run(() -> {
            ComboBox<Customer> picker = picker();
            StringConverter<Customer> converter = picker.getConverter();
            Customer customer = picker.getItems().get(0);

            assertNull(converter.fromString(null));
            assertNull(converter.fromString("   "));
            assertEquals(customer.getId(), converter.fromString(converter.toString(customer)).getId());
            assertEquals(customer.getId(), converter.fromString("no such customer").getId());

            picker.getEditor().setText("no-match-at-all");
            assertNull(converter.fromString("no-match-at-all"));
        });
    }

    @Test
    void typingFiltersByEverySupportedField() {
        Customer jane = customerRepo.save(Customer.builder()
                .name("Jane Doe")
                .email("jane@example.com")
                .build());
        loaded = FxTestSupport.load("AdminScreen");

        JavaFxTestSupport.run(() -> {
            ComboBox<Customer> picker = picker();
            Customer first = picker.getItems().get(0);
            picker.setValue(first);
            picker.getEditor().setText(picker.getConverter().toString(first));
            picker.setValue(null);

            picker.getEditor().setText("jane");
            assertEquals(1, picker.getItems().size());
            assertEquals(jane.getId(), picker.getItems().get(0).getId());

            picker.getEditor().setText("jane@example");
            assertEquals(1, picker.getItems().size());

            picker.getEditor().setText(String.valueOf(jane.getId()));
            assertEquals(1, picker.getItems().size());

            picker.getEditor().setText("missing");
            assertEquals(0, picker.getItems().size());

            picker.getEditor().setText("");
            assertEquals(2, picker.getItems().size());

            picker.getEditor().setText(null);
            assertEquals(2, picker.getItems().size());

            picker.hide();
            picker.getEditor().setText("Lajos");
            picker.hide();
            picker.getEditor().setText("");
            assertEquals(2, picker.getItems().size());
        });
    }

    @Test
    void typingWhileThePopupIsShowingKeepsTheFilteredList() {
        stage = FxTestSupport.show(loaded.root());

        JavaFxTestSupport.run(() -> picker().show());
        FxTestSupport.flush();

        JavaFxTestSupport.run(() -> {
            ComboBox<Customer> picker = picker();
            assertTrue(picker.isShowing());
            picker.getEditor().setText("Lajos");
        });
        FxTestSupport.flush();

        JavaFxTestSupport.run(() -> {
            ComboBox<Customer> picker = picker();
            assertEquals(1, picker.getItems().size());
            picker.hide();
        });
    }

    @Test
    void textListenerHandlesMatchingAndNonMatchingSelections() {
        JavaFxTestSupport.run(() -> {
            ComboBox<Customer> picker = picker();
            Customer first = picker.getItems().get(0);
            String label = picker.getConverter().toString(first);

            picker.setValue(first);
            picker.getEditor().setText(label + " changed");
            assertEquals(0, picker.getItems().size());

            picker.getEditor().setText(label);
            assertEquals(0, picker.getItems().size());

            picker.setValue(null);
            picker.getEditor().setText("something");
            picker.getEditor().setText("");
            assertEquals(1, picker.getItems().size());
        });
    }

    @Test
    void focusingTheEditorSelectsTheExistingText() {
        JavaFxTestSupport.run(() -> {
            ComboBox<Customer> picker = picker();
            picker.getEditor().setText("Lajos");

            try {
                Method setFocused = javafx.scene.Node.class.getDeclaredMethod(
                        "setFocused", boolean.class);
                setFocused.setAccessible(true);
                setFocused.invoke(picker.getEditor(), true);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        });
        FxTestSupport.flush();

        JavaFxTestSupport.run(() -> {
            ComboBox<Customer> picker = picker();
            assertEquals("Lajos", picker.getEditor().getSelectedText());

            try {
                Method setFocused = javafx.scene.Node.class.getDeclaredMethod(
                        "setFocused", boolean.class);
                setFocused.setAccessible(true);
                setFocused.invoke(picker.getEditor(), false);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        });
    }

    @Test
    void customerCellsRenderTheDisplayName() {
        JavaFxTestSupport.run(() -> {
            ComboBox<Customer> picker = picker();
            Customer customer = picker.getItems().get(0);
            ListCell<Customer> cell = picker.getCellFactory().call(null);

            setListItem(cell, customer, false);
            assertEquals(customer.getName() + " \u00b7 #" + customer.getId(), cell.getText());

            setListItem(cell, null, true);
            assertNull(cell.getText());

            setListItem(cell, customer, true);
            assertNull(cell.getText());

            setListItem(cell, null, false);
            assertNull(cell.getText());
        });
    }

    @Test
    void paymentColumnsMaskTheNumberAndFormatTheExpiry() {
        JavaFxTestSupport.run(() -> {
            selectFirstCustomer();
            Payment seeded = paymentsTable().getItems().get(0);

            TableColumn<Payment, String> card = column("cardNumberEntry");
            assertEquals("\u2022\u2022\u2022\u2022 3451", valueOf(card, seeded));
            assertEquals("\u2022\u2022\u2022\u2022 1234",
                    valueOf(card, Payment.builder().number(1234).build()));

            TableColumn<Payment, String> expiry = column("expiryEntry");
            assertEquals("08/29", valueOf(expiry, seeded));
        });
    }

    @Test
    void transactionCellsFormatThePaidTimeAndAmountAndHandleMissingSpots() {
        JavaFxTestSupport.run(() -> {
            selectFirstCustomer();
            Transaction seeded = transactionsTable().getItems().get(0);

            TableColumn<Transaction, LocalDateTime> paid = column("paidEntry");
            assertEquals(seeded.getPaidAt(), paid.getCellValueFactory()
                    .call(new TableColumn.CellDataFeatures<>(null, paid, seeded)).getValue());

            TableColumn<Transaction, BigDecimal> amount = column("amountEntry");
            assertEquals(seeded.getAmount(), amount.getCellValueFactory()
                    .call(new TableColumn.CellDataFeatures<>(null, amount, seeded)).getValue());

            TableColumn<Transaction, String> spot = column("spotEntry");
            assertEquals(seeded.getReservation().getSpot().getCode(), valueOf(spot, seeded));
            assertEquals("", valueOf(spot, new Transaction()));
            Transaction reservationWithoutSpot = new Transaction();
            reservationWithoutSpot.setReservation(new Reservation());
            assertEquals("", valueOf(spot, reservationWithoutSpot));
        });
    }

    @Test
    void transactionDateAndMoneyCellsFormatValuesAndClearEmptyRows() {
        JavaFxTestSupport.run(() -> {
            LocalDateTime when = LocalDateTime.of(2026, 12, 3, 14, 5);
            TableColumn<Transaction, LocalDateTime> paid = column("paidEntry");
            TableCell<Transaction, LocalDateTime> paidCell = paid.getCellFactory().call(paid);
            setItem(paidCell, LocalDateTime.class, when, false);
            assertEquals(DateTimeFormatter.ofPattern("MMM d, HH:mm").format(when), paidCell.getText());
            setItem(paidCell, LocalDateTime.class, null, true);
            assertNull(paidCell.getText());
            setItem(paidCell, LocalDateTime.class, null, false);
            assertNull(paidCell.getText());
            setItem(paidCell, LocalDateTime.class, when, true);
            assertNull(paidCell.getText());

            TableColumn<Transaction, BigDecimal> amount = column("amountEntry");
            TableCell<Transaction, BigDecimal> amountCell = amount.getCellFactory().call(amount);
            setItem(amountCell, BigDecimal.class, new BigDecimal("8.5"), false);
            assertEquals("\u20ac8.50", amountCell.getText());
            assertEquals(javafx.geometry.Pos.CENTER_RIGHT, amountCell.getAlignment());
            setItem(amountCell, BigDecimal.class, null, true);
            assertNull(amountCell.getText());
            setItem(amountCell, BigDecimal.class, null, false);
            assertNull(amountCell.getText());
            setItem(amountCell, BigDecimal.class, new BigDecimal("2.5"), true);
            assertNull(amountCell.getText());
        });
    }

    @Test
    void backAndScanLinksNavigate() {
        Scene scene = FxTestSupport.installScene();

        JavaFxTestSupport.run(() -> {
            try {
                loaded.controller().switchToScanPlateScreen(new ActionEvent());
                assertTrue(scene.getRoot().getStyleClass().contains("screen"));

                loaded.controller().switchToIntroductionScreen(new ActionEvent());
                assertTrue(scene.getRoot().getStyleClass().contains("intro-screen"));
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        });
    }

    private void selectFirstCustomer() {
        ComboBox<Customer> picker = picker();
        picker.setValue(picker.getItems().get(0));
    }

    @SuppressWarnings("unchecked")
    private ComboBox<Customer> picker() {
        return (ComboBox<Customer>) loaded.root().lookup("#customerPicker");
    }

    private Label summary() {
        return (Label) loaded.root().lookup("#customerSummary");
    }

    @SuppressWarnings("unchecked")
    private TableView<Car> carsTable() {
        return (TableView<Car>) loaded.root().lookup("#carsTable");
    }

    @SuppressWarnings("unchecked")
    private TableView<Payment> paymentsTable() {
        return (TableView<Payment>) loaded.root().lookup("#paymentTable");
    }

    @SuppressWarnings("unchecked")
    private TableView<Transaction> transactionsTable() {
        return (TableView<Transaction>) loaded.root().lookup("#transactionTable");
    }

    @SuppressWarnings("unchecked")
    private <T, C> TableColumn<T, C> column(String id) {
        for (TableView<?> table : java.util.List.of(
                carsTable(), paymentsTable(), transactionsTable())) {
            for (TableColumn<?, ?> column : table.getColumns()) {
                if (id.equals(column.getId())) {
                    return (TableColumn<T, C>) column;
                }
            }
        }
        throw new IllegalArgumentException("No column " + id);
    }

    @SuppressWarnings("unchecked")
    private static <T, C> String valueOf(TableColumn<T, C> column, T row) {
        return (String) column.getCellValueFactory()
                .call(new TableColumn.CellDataFeatures<>(null, column, row)).getValue();
    }

    @SuppressWarnings("unchecked")
    private static <T> void setItem(TableCell<T, ?> cell, Class<?> type,
                                    Object value, boolean empty) {
        try {
            Method method = cell.getClass().getDeclaredMethod("updateItem", type, boolean.class);
            method.setAccessible(true);
            method.invoke(cell, value, empty);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void setListItem(ListCell<Customer> cell, Customer customer,
                                    boolean empty) {
        try {
            Method method = cell.getClass().getDeclaredMethod("updateItem", Customer.class, boolean.class);
            method.setAccessible(true);
            method.invoke(cell, customer, empty);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
