package schoolProject.Knicks.Controllers;

import java.io.IOException;

import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.image.ImageView;
import javafx.scene.layout.VBox;
import schoolProject.Knicks.JavaFX;

public class IntroductionScreenController {

    @FXML
    private Button getStarted;

    @FXML
    private VBox asphaltPanel;

    @FXML
    private ImageView brandLogo;

    @FXML
    public void initialize() {
        brandLogo.fitWidthProperty().bind(asphaltPanel.widthProperty().subtract(96));
    }

    @FXML
    void switchToHomeScreen(ActionEvent event) throws IOException {
        JavaFX.setRoot("/javafxml/HomeScreen");
    }

    @FXML
    void switchToAdminScreen(ActionEvent event) throws IOException {
        JavaFX.setRoot("/javafxml/AdminLoginScreen");
    }

}
