package schoolProject.Knicks;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import javafx.scene.control.Alert;
import javafx.scene.control.DialogPane;
import javafx.stage.Window;
import org.junit.jupiter.api.Test;
import org.mockito.MockedConstruction;
import schoolProject.Knicks.support.JavaFxTestSupport;

class UiDialogsTest {

    @Test
    void addsTheStylesheetAndStyleClassOnlyOnce() {
        JavaFxTestSupport.run(() -> {
            DialogPane pane = new DialogPane();

            UiDialogs.style(pane);
            UiDialogs.style(pane);

            assertEquals(1, pane.getStylesheets().stream()
                    .filter(style -> style.endsWith("app.css"))
                    .count());
            assertEquals(1, pane.getStyleClass().stream()
                    .filter(style -> style.equals("app-dialog"))
                    .count());
        });
    }

    @Test
    void infoAndWarningStyleAndShowAnAlert() {
        JavaFxTestSupport.run(() -> {
            DialogPane pane = new DialogPane();
            Window owner = mock(Window.class);

            try (MockedConstruction<Alert> construction = mockConstruction(Alert.class,
                    (alert, context) -> when(alert.getDialogPane()).thenReturn(pane))) {

                UiDialogs.info(owner, "Heading", "Message");
                UiDialogs.warning(null, "Careful", "Something happened");

                assertEquals(2, construction.constructed().size());
                Alert info = construction.constructed().get(0);
                Alert warning = construction.constructed().get(1);

                verify(info).initOwner(owner);
                verify(info).setTitle("Parkify");
                verify(info).setHeaderText("Heading");
                verify(info).setContentText("Message");
                verify(info).setGraphic(null);
                verify(info).showAndWait();

                verify(warning).setHeaderText("Careful");
                verify(warning).setContentText("Something happened");
                verify(warning).showAndWait();
            }

            assertTrue(pane.getStylesheets().stream().anyMatch(style -> style.endsWith("app.css")));
            assertTrue(pane.getStyleClass().contains("app-dialog"));
        });
    }
}
