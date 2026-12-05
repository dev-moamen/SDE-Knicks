package schoolProject.Knicks.Controllers;

import java.io.IOException;

import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import schoolProject.Knicks.JavaFX;
import schoolProject.Knicks.Models.Customer;
import schoolProject.Knicks.Models.CustomerAuthManager;
import schoolProject.Knicks.Models.CurrentUser;

public class CustomerLoginScreenController {

    @FXML private TextField emailField;
    @FXML private PasswordField passwordField;
    @FXML private Label errorLabel;
    @FXML private Label hintLabel;
    @FXML private Button signInButton;

    @FXML
    public void initialize() {
        hintLabel.setText("Demo account \u2014 " + CustomerAuthManager.DEMO_EMAIL
                + " / " + CustomerAuthManager.DEMO_PASSWORD);
        emailField.textProperty().addListener((observable, oldText, text) -> hideError());
        passwordField.textProperty().addListener((observable, oldText, text) -> hideError());
        Platform.runLater(emailField::requestFocus);
    }

    @FXML
    void signIn(ActionEvent event) {
        String email = emailField.getText();
        String password = passwordField.getText();

        Customer customer = JavaFX.getBean(CustomerAuthManager.class)
                .authenticate(email, password)
                .orElse(null);
        if (customer == null) {
            passwordField.clear();
            passwordField.requestFocus();
            showError("Wrong email or password.");
            return;
        }

        CurrentUser currentUser = JavaFX.getBean(CurrentUser.class);
        currentUser.setCustomer(customer);
        try {
            JavaFX.setRoot("/javafxml/HomeScreen");
        } catch (IOException exception) {
            currentUser.setCustomer(null);
            showError("Could not open the app. Please try again.");
        }
    }

    private void showError(String message) {
        errorLabel.setText(message);
        errorLabel.setVisible(true);
    }

    private void hideError() {
        if (errorLabel.isVisible()) {
            errorLabel.setVisible(false);
        }
    }

    @FXML
    void switchToIntroductionScreen(ActionEvent event) throws IOException {
        JavaFX.setRoot("/javafxml/IntroductionScreen");
    }

    @FXML
    void switchToRegisterScreen(ActionEvent event) throws IOException {
        JavaFX.setRoot("/javafxml/CustomerRegisterScreen");
    }
}
