package schoolProject.Knicks.Controllers;

import java.io.IOException;

import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import schoolProject.Knicks.JavaFX;
import schoolProject.Knicks.Models.CurrentUser;

public class IntroductionScreenController {

    @FXML
    private Button getStarted;

    @FXML
    void switchToHomeScreen(ActionEvent event) throws IOException {
        CurrentUser currentUser = JavaFX.getBean(CurrentUser.class);
        JavaFX.setRoot(currentUser.getCustomer() == null
                ? "/javafxml/CustomerLoginScreen"
                : "/javafxml/HomeScreen");
    }

    @FXML
    void switchToAdminScreen(ActionEvent event) throws IOException {
        JavaFX.setRoot("/javafxml/AdminLoginScreen");
    }

}
