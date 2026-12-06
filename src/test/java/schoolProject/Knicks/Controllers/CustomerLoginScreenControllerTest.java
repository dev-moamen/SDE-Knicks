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

class CustomerLoginScreenControllerTest extends AbstractParkifyTest {

    private FxTestSupport.Loaded<CustomerLoginScreenController> loaded;

    @BeforeEach
    void seedAndLoadScreen() throws Exception {
        seedApplicationData();
        h2db.getCurrentUser().setCustomer(null);
        loaded = FxTestSupport.load("CustomerLoginScreen");
    }

    @AfterEach
    void removeScene() {
        FxTestSupport.clearScene();
    }

    @Test
    void initializeShowsTheDemoHintAndHidesErrorsWhenTyping() {
        JavaFxTestSupport.run(() -> {
            Label hint = (Label) loaded.root().lookup("#hintLabel");
            Label error = (Label) loaded.root().lookup("#errorLabel");
            TextField email = (TextField) loaded.root().lookup("#emailField");
            PasswordField password = (PasswordField) loaded.root().lookup("#passwordField");

            assertEquals("Demo account \u2014 lajos@parkify.local / parkify123", hint.getText());

            email.setText("typing while hidden");
            error.setVisible(true);
            email.setText("lajos");
            assertFalse(error.isVisible());

            error.setVisible(true);
            password.setText("parkify123");
            assertFalse(error.isVisible());
        });
    }

    @Test
    void signsInWithTheDemoAccountAndOpensTheHomeScreen() {
        Scene scene = FxTestSupport.installScene();

        JavaFxTestSupport.run(() -> {
            TextField email = (TextField) loaded.root().lookup("#emailField");
            PasswordField password = (PasswordField) loaded.root().lookup("#passwordField");

            email.setText("  lajos@parkify.local  ");
            password.setText("parkify123");
            loaded.controller().signIn(new ActionEvent());

            assertTrue(scene.getRoot().getStyleClass().contains("screen"));
            assertNotNull(h2db.getCurrentUser().getCustomer());
            assertEquals("Lajos", h2db.getCurrentUser().getCustomer().getName());
        });
    }

    @Test
    void rejectsWrongCredentialsAndClearsThePassword() {
        JavaFxTestSupport.run(() -> {
            TextField email = (TextField) loaded.root().lookup("#emailField");
            PasswordField password = (PasswordField) loaded.root().lookup("#passwordField");
            Label error = (Label) loaded.root().lookup("#errorLabel");

            email.setText(CustomerAuthManager.DEMO_EMAIL);
            password.setText("wrong");
            loaded.controller().signIn(new ActionEvent());

            assertEquals("Wrong email or password.", error.getText());
            assertTrue(error.isVisible());
            assertEquals("", password.getText());
            assertNull(h2db.getCurrentUser().getCustomer());
        });
    }

    @Test
    void emptyCredentialsAreRejected() {
        JavaFxTestSupport.run(() -> {
            TextField email = (TextField) loaded.root().lookup("#emailField");
            PasswordField password = (PasswordField) loaded.root().lookup("#passwordField");
            Label error = (Label) loaded.root().lookup("#errorLabel");

            email.setText(null);
            password.setText(null);
            loaded.controller().signIn(new ActionEvent());
            assertEquals("Wrong email or password.", error.getText());

            email.setText("   ");
            password.setText("");
            loaded.controller().signIn(new ActionEvent());
            assertEquals("Wrong email or password.", error.getText());
            assertNull(h2db.getCurrentUser().getCustomer());
        });
    }

    @Test
    void reportsWhenTheHomeScreenCannotBeOpened() {
        JavaFxTestSupport.run(() -> {
            TextField email = (TextField) loaded.root().lookup("#emailField");
            PasswordField password = (PasswordField) loaded.root().lookup("#passwordField");
            email.setText(CustomerAuthManager.DEMO_EMAIL);
            password.setText(CustomerAuthManager.DEMO_PASSWORD);

            try (MockedStatic<JavaFX> javaFx = mockStatic(JavaFX.class)) {
                javaFx.when(() -> JavaFX.getBean(CustomerAuthManager.class))
                        .thenReturn(h2db.getCustomerAuthManager());
                javaFx.when(() -> JavaFX.getBean(CurrentUser.class))
                        .thenReturn(h2db.getCurrentUser());
                javaFx.when(() -> JavaFX.setRoot(anyString()))
                        .thenThrow(new IOException("disk"));

                loaded.controller().signIn(new ActionEvent());

                Label error = (Label) loaded.root().lookup("#errorLabel");
                assertTrue(error.isVisible());
                assertEquals("Could not open the app. Please try again.", error.getText());
                assertNull(h2db.getCurrentUser().getCustomer());
            }
        });
    }

    @Test
    void backLinkReturnsToTheIntroduction() {
        Scene scene = FxTestSupport.installScene();

        JavaFxTestSupport.run(() -> {
            try {
                loaded.controller().switchToIntroductionScreen(new ActionEvent());
            } catch (IOException e) {
                throw new RuntimeException(e);
            }
            assertTrue(scene.getRoot().getStyleClass().contains("intro-screen"));
        });
    }

    @Test
    void createAccountLinkOpensTheRegistrationScreen() {
        Scene scene = FxTestSupport.installScene();

        JavaFxTestSupport.call(() -> {
            loaded.controller().switchToRegisterScreen(new ActionEvent());
            return null;
        });

        assertNotNull(scene.getRoot().lookup("#nameField"));
        assertNotNull(scene.getRoot().lookup("#confirmPasswordField"));
    }
}
