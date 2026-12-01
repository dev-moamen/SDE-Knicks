package schoolProject.Knicks.Controllers;

import java.io.File;
import java.io.IOException;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.stage.FileChooser;
import javafx.stage.Window;
import schoolProject.Knicks.JavaFX;
import schoolProject.Knicks.UiDialogs;

// NEW: Provides the file picker for selecting a license plate image.
public class ScanPlateScreenController {

    @FXML
    void switchToAdminScreen(ActionEvent event) throws IOException {
        JavaFX.setRoot("/javafxml/AdminScreen");
    }

    @FXML
    void uploadLicensePlateFile(ActionEvent event) {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Select License Plate Image");
        chooser.getExtensionFilters().add(
                new FileChooser.ExtensionFilter("Image Files", ".png", ".jpg", ".jpeg", ".bmp")
        );

        Window window = ((Node) event.getSource()).getScene().getWindow();
        File selectedFile = chooser.showOpenDialog(window);

        if (selectedFile != null) {
            UiDialogs.info(window, "License plate image selected",
                    "Selected file: " + selectedFile.getName()
                            + "\nAutomatic plate recognition is not connected yet.");
        }
    }
}
