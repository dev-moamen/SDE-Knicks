package schoolProject.Knicks.Controllers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;

import javafx.event.ActionEvent;
import javafx.scene.Scene;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.stage.Stage;
import javafx.stage.Window;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import schoolProject.Knicks.UiDialogs;
import schoolProject.Knicks.Models.Car;
import schoolProject.Knicks.support.AbstractParkifyTest;
import schoolProject.Knicks.support.FxTestSupport;
import schoolProject.Knicks.support.JavaFxTestSupport;

class MyCarsScreenControllerTest extends AbstractParkifyTest {

    private FxTestSupport.Loaded<MyCarsScreenController> loaded;

    @BeforeEach
    void seedAndLoadScreen() throws Exception {
        seedApplicationData();
        loaded = FxTestSupport.load("MyCarsScreen");
    }

    @AfterEach
    void removeScene() {
        FxTestSupport.clearScene();
    }

    @Test
    void initializeLoadsTheCustomersCars() {
        JavaFxTestSupport.run(() -> {
            TableView<Car> table = table();
            assertEquals(2, table.getItems().size());
            assertTrue(table.getItems().stream()
                    .anyMatch(car -> "1-ABC-123".equals(car.getLicensePlate())));
            assertTrue(table.getItems().stream()
                    .anyMatch(car -> "B-58-BPS".equals(car.getLicensePlate())));
            assertNotNull(table.getPlaceholder());
            assertNotNull(table.getColumnResizePolicy());
        });
    }

    @Test
    void warnsWhenAnyFieldIsMissing() {
        JavaFxTestSupport.run(() -> {
            setField("licensePlateLoader", "ABC-123");
            try (MockedStatic<UiDialogs> dialogs = mockStatic(UiDialogs.class)) {
                loaded.controller().loadCarInputs(new ActionEvent());

                dialogs.verify(() -> UiDialogs.warning(any(), any(), any()));
            }
            assertEquals(2, table().getItems().size());
        });
    }

    @Test
    void warnsWhenNoCustomerIsSignedIn() {
        h2db.getCurrentUser().setCustomer(null);
        loaded = FxTestSupport.load("MyCarsScreen");

        JavaFxTestSupport.run(() -> {
            fillAllFields();
            try (MockedStatic<UiDialogs> dialogs = mockStatic(UiDialogs.class)) {
                loaded.controller().loadCarInputs(new ActionEvent());

                dialogs.verify(() -> UiDialogs.warning(any(), any(), any()));
            }
        });
    }

    @Test
    void warnsForEachMissingFieldIndividually() {
        JavaFxTestSupport.run(() -> {
            try (MockedStatic<UiDialogs> dialogs = mockStatic(UiDialogs.class)) {
                for (String field : new String[]{"licensePlateLoader", "brandLoader",
                        "modelLoader", "colorLoader", "yearLoader"}) {
                    fillAllFields();
                    setField(field, "");
                    loaded.controller().loadCarInputs(new ActionEvent());
                }

                dialogs.verify(() -> UiDialogs.warning(any(), any(), any()),
                        org.mockito.Mockito.times(5));
            }
            assertEquals(2, carRepo.count());
        });
    }

    @Test
    void warnsAboutAnInvalidYear() {
        JavaFxTestSupport.run(() -> {
            fillAllFields();
            setField("yearLoader", "not-a-year");
            try (MockedStatic<UiDialogs> dialogs = mockStatic(UiDialogs.class)) {
                loaded.controller().loadCarInputs(new ActionEvent());

                dialogs.verify(() -> UiDialogs.warning(any(), any(), any()));
            }
            assertEquals(2, carRepo.count());
        });
    }

    @Test
    void addsTheCarAndClearsTheForm() {
        JavaFxTestSupport.run(() -> {
            fillAllFields();
            loaded.controller().loadCarInputs(new ActionEvent());

            assertEquals(3, carRepo.count());
            assertEquals(3, table().getItems().size());
            assertEquals("", ((TextField) loaded.root().lookup("#licensePlateLoader")).getText());
            assertEquals("", ((TextField) loaded.root().lookup("#brandLoader")).getText());
            assertEquals("", ((TextField) loaded.root().lookup("#modelLoader")).getText());
            assertEquals("", ((TextField) loaded.root().lookup("#colorLoader")).getText());
            assertEquals("", ((TextField) loaded.root().lookup("#yearLoader")).getText());
        });
    }

    @Test
    void reportsValidationErrorsWithTheWindowAsOwner() {
        Stage stage = FxTestSupport.show(loaded.root());
        try {
            JavaFxTestSupport.run(() -> {
                try (MockedStatic<UiDialogs> dialogs = mockStatic(UiDialogs.class)) {
                    loaded.controller().loadCarInputs(new ActionEvent());

                    ArgumentCaptor<Window> owner = ArgumentCaptor.forClass(Window.class);
                    dialogs.verify(() -> UiDialogs.warning(owner.capture(), any(), any()));
                    assertNotNull(owner.getValue());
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
    private TableView<Car> table() {
        return (TableView<Car>) loaded.root().lookup("#carsTable");
    }

    private void fillAllFields() {
        setField("licensePlateLoader", "X-123-YZ");
        setField("brandLoader", "Volvo");
        setField("modelLoader", "V40");
        setField("colorLoader", "Blue");
        setField("yearLoader", "2020");
    }

    private void setField(String id, String value) {
        ((TextField) loaded.root().lookup("#" + id)).setText(value);
    }
}
