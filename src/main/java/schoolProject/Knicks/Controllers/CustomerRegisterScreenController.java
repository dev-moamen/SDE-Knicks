package schoolProject.Knicks.Controllers;

import java.io.IOException;
import java.util.Objects;

import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.control.Control;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import schoolProject.Knicks.JavaFX;
import schoolProject.Knicks.Models.Customer;
import schoolProject.Knicks.Models.CustomerAuthManager;
import schoolProject.Knicks.Models.CurrentUser;

public class CustomerRegisterScreenController {

    @FXML private TextField nameField;
    @FXML private TextField emailField;
    @FXML private PasswordField passwordField;
    @FXML private PasswordField confirmPasswordField;
    @FXML private Label errorLabel;

    @FXML
    public void initialize() {
        nameField.textProperty().addListener((observable, oldText, text) -> hideError());
        emailField.textProperty().addListener((observable, oldText, text) -> hideError());
        passwordField.textProperty().addListener((observable, oldText, text) -> hideError());
        confirmPasswordField.textProperty().addListener((observable, oldText, text) -> hideError());
        Platform.runLater(nameField::requestFocus);
    }

    @FXML
    void register(ActionEvent event) {
        String name = Objects.toString(nameField.getText(), "").trim();
        String email = Objects.toString(emailField.getText(), "").trim();
        String password = Objects.toString(passwordField.getText(), "");
        String confirmation = Objects.toString(confirmPasswordField.getText(), "");

        if (name.isEmpty()) {
            showError("Enter your name.", nameField);
            return;
        }
        if (!CustomerAuthManager.isValidEmail(email)) {
            showError("Enter a valid email address.", emailField);
            return;
        }
        if (password.length() < CustomerAuthManager.MIN_PASSWORD_LENGTH) {
            showError("Use at least " + CustomerAuthManager.MIN_PASSWORD_LENGTH + " characters.", passwordField);
            return;
        }
        if (!password.equals(confirmation)) {
            showError("Passwords do not match.", confirmPasswordField);
            return;
        }

        Customer customer = JavaFX.getBean(CustomerAuthManager.class)
                .register(name, email, password)
                .orElse(null);
        if (customer == null) {
            showError("An account with that email already exists.", emailField);
            return;
        }

        CurrentUser currentUser = JavaFX.getBean(CurrentUser.class);
        currentUser.setCustomer(customer);
        try {
            JavaFX.setRoot("/javafxml/HomeScreen");
        } catch (IOException exception) {
            currentUser.setCustomer(null);
            showError("Your account was created, but the app could not open. Try signing in.", emailField);
        }
    }

    private void showError(String message, Control focusTarget) {
        errorLabel.setText(message);
        errorLabel.setVisible(true);
        focusTarget.requestFocus();
    }

    private void hideError() {
        if (errorLabel.isVisible()) {
            errorLabel.setVisible(false);
        }
    }

    @FXML
    void switchToLoginScreen(ActionEvent event) throws IOException {
        JavaFX.setRoot("/javafxml/CustomerLoginScreen");
    }
}
