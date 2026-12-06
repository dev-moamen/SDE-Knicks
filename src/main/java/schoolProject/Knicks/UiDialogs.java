package schoolProject.Knicks;

import javafx.scene.control.Alert;
import javafx.scene.control.DialogPane;
import javafx.stage.Window;

/** Applies the Parkify stylesheet to native JavaFX dialogs so they match the app. */
public final class UiDialogs {

    private static final String STYLESHEET =
            UiDialogs.class.getResource("/javafxml/app.css").toExternalForm();

    private UiDialogs() {
    }

    public static void style(DialogPane pane) {
        if (!pane.getStylesheets().contains(STYLESHEET)) {
            pane.getStylesheets().add(STYLESHEET);
        }
        if (!pane.getStyleClass().contains("app-dialog")) {
            pane.getStyleClass().add("app-dialog");
        }
    }

    public static void info(Window owner, String header, String message) {
        show(Alert.AlertType.INFORMATION, owner, header, message);
    }

    public static void warning(Window owner, String header, String message) {
        show(Alert.AlertType.WARNING, owner, header, message);
    }

    private static void show(Alert.AlertType type, Window owner, String header, String message) {
        Alert alert = new Alert(type);
        if (owner != null) {
            alert.initOwner(owner);
        }
        alert.setTitle("Parkify");
        alert.setHeaderText(header);
        alert.setContentText(message);
        alert.setGraphic(null);
        style(alert.getDialogPane());
        alert.showAndWait();
    }
}
