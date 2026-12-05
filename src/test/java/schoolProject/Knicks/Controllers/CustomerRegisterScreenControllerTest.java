package schoolProject.Knicks.Controllers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mockStatic;

import java.io.IOException;

import javafx.event.ActionEvent;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import schoolProject.Knicks.JavaFX;
import schoolProject.Knicks.Models.CustomerAuthManager;
import schoolProject.Knicks.Models.CurrentUser;
import schoolProject.Knicks.support.AbstractParkifyTest;
import schoolProject.Knicks.support.FxTestSupport;
import schoolProject.Knicks.support.JavaFxTestSupport;

class CustomerRegisterScreenControllerTest extends AbstractParkifyTest {

    private FxTestSupport.Loaded<CustomerRegisterScreenController> loaded;
    private Scene scene;

    @BeforeEach
    void seedAndLoadScreen() throws Exception {
        seedApplicationData();
        h2db.getCurrentUser().setCustomer(null);
        scene = FxTestSupport.installScene();
        loaded = FxTestSupport.load("CustomerRegisterScreen");
    }

    @AfterEach
    void removeScene() {
        FxTestSupport.clearScene();
    }

    @Test
    void initializeHidesErrorsWhenTypingInAnyField() {
        JavaFxTestSupport.run(() -> {
            Label error = (Label) loaded.root().lookup("#errorLabel");

            text("#nameField").setText("typing while hidden");
            assertFalse(error.isVisible());

            error.setVisible(true);
            text("#emailField").setText("jane@example.com");
            assertFalse(error.isVisible());

            error.setVisible(true);
            text("#passwordField").setText("longenough");
            assertFalse(error.isVisible());

            error.setVisible(true);
            text("#confirmPasswordField").setText("longenough");
            assertFalse(error.isVisible());
        });
    }

    @Test
    void registersASignsInAndOpensTheHomeScreen() {
        JavaFxTestSupport.run(() -> {
            fill("  Jane Doe  ", "  jane@example.com  ", "longenough", "longenough");

            loaded.controller().register(new ActionEvent());

            assertTrue(scene.getRoot().getStyleClass().contains("screen"));
            assertNotNull(h2db.getCurrentUser().getCustomer());
            assertEquals("Jane Doe", h2db.getCurrentUser().getCustomer().getName());
            assertEquals(2, customerRepo.count());
            assertEquals(2, customerAccountRepo.count());
            assertTrue(customerAccountRepo.findByEmailIgnoreCase("jane@example.com").isPresent());
        });
    }

    @Test
    void rejectsABlankName() {
        JavaFxTestSupport.run(() -> {
            fill("   ", "jane@example.com", "longenough", "longenough");

            loaded.controller().register(new ActionEvent());

            assertError("Enter your name.");
            assertEquals(1, customerRepo.count());
            assertNull(h2db.getCurrentUser().getCustomer());
        });
    }

    @Test
    void rejectsAnInvalidEmail() {
        JavaFxTestSupport.run(() -> {
            fill("Jane", "jane.example.com", "longenough", "longenough");

            loaded.controller().register(new ActionEvent());

            assertError("Enter a valid email address.");
            assertEquals(1, customerRepo.count());
            assertNull(h2db.getCurrentUser().getCustomer());
        });
    }

    @Test
    void rejectsAShortPassword() {
        JavaFxTestSupport.run(() -> {
            fill("Jane", "jane@example.com", "short", "short");

            loaded.controller().register(new ActionEvent());

            assertError("Use at least 8 characters.");
            assertEquals(1, customerRepo.count());
            assertNull(h2db.getCurrentUser().getCustomer());
        });
    }

    @Test
    void rejectsMismatchedPasswords() {
        JavaFxTestSupport.run(() -> {
            fill("Jane", "jane@example.com", "longenough", "different");

            loaded.controller().register(new ActionEvent());

            assertError("Passwords do not match.");
            assertEquals(1, customerRepo.count());
            assertNull(h2db.getCurrentUser().getCustomer());
        });
    }

    @Test
    void rejectsAnEmailThatIsAlreadyRegistered() {
        JavaFxTestSupport.run(() -> {
            fill("Jane", CustomerAuthManager.DEMO_EMAIL, "longenough", "longenough");

            loaded.controller().register(new ActionEvent());

            assertError("An account with that email already exists.");
            assertEquals(1, customerRepo.count());
            assertEquals(1, customerAccountRepo.count());
            assertNull(h2db.getCurrentUser().getCustomer());
        });
    }

    @Test
    void reportsWhenTheHomeScreenCannotBeOpenedAfterRegistration() {
        JavaFxTestSupport.run(() -> {
            fill("Jane", "jane@example.com", "longenough", "longenough");

            try (MockedStatic<JavaFX> javaFx = mockStatic(JavaFX.class)) {
                javaFx.when(() -> JavaFX.getBean(CustomerAuthManager.class))
                        .thenReturn(h2db.getCustomerAuthManager());
                javaFx.when(() -> JavaFX.getBean(CurrentUser.class))
                        .thenReturn(h2db.getCurrentUser());
                javaFx.when(() -> JavaFX.setRoot(anyString()))
                        .thenThrow(new IOException("disk"));

                loaded.controller().register(new ActionEvent());

                assertError("Your account was created, but the app could not open. Try signing in.");
                assertNull(h2db.getCurrentUser().getCustomer());
                assertEquals(2, customerRepo.count());
            }
        });
    }

    @Test
    void backLinkReturnsToTheCustomerSignIn() throws Exception {
        JavaFxTestSupport.call(() -> {
            loaded.controller().switchToLoginScreen(new ActionEvent());
            return null;
        });

        assertTrue(scene.getRoot().getStyleClass().contains("login-screen"));
        assertNotNull(scene.getRoot().lookup("#emailField"));
        assertNull(scene.getRoot().lookup("#nameField"));
    }

    private TextField text(String selector) {
        return (TextField) loaded.root().lookup(selector);
    }

    private void fill(String name, String email, String password, String confirmation) {
        text("#nameField").setText(name);
        text("#emailField").setText(email);
        ((PasswordField) loaded.root().lookup("#passwordField")).setText(password);
        ((PasswordField) loaded.root().lookup("#confirmPasswordField")).setText(confirmation);
    }

    private void assertError(String message) {
        Label error = (Label) loaded.root().lookup("#errorLabel");
        assertEquals(message, error.getText());
        assertTrue(error.isVisible());
    }
}
