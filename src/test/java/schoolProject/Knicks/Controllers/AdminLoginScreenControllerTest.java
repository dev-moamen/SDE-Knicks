package schoolProject.Knicks.Controllers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import schoolProject.Knicks.JavaFX;
import schoolProject.Knicks.Models.AdminManager;
import schoolProject.Knicks.support.AbstractParkifyTest;
import schoolProject.Knicks.support.FxTestSupport;
import schoolProject.Knicks.support.JavaFxTestSupport;

class AdminLoginScreenControllerTest extends AbstractParkifyTest {

    @AfterEach
    void removeScene() {
        FxTestSupport.clearScene();
    }

    @Test
    void initializeShowsTheDemoHintAndHidesErrorsWhenTyping() {
        FxTestSupport.Loaded<AdminLoginScreenController> loaded =
                FxTestSupport.load("AdminLoginScreen");

        JavaFxTestSupport.run(() -> {
            Label hint = (Label) loaded.root().lookup("#hintLabel");
            Label error = (Label) loaded.root().lookup("#errorLabel");
            TextField username = (TextField) loaded.root().lookup("#usernameField");
            PasswordField password = (PasswordField) loaded.root().lookup("#passwordField");

            assertEquals("Demo account \u2014 admin / admin123", hint.getText());

            error.setVisible(true);
            username.setText("a");
            assertFalse(error.isVisible());

            error.setVisible(true);
            password.setText("b");
            assertFalse(error.isVisible());
        });
    }

    @Test
    void rejectsWrongCredentialsAndClearsThePassword() {
        h2db.getAdminManager().seedDefaultAdmin();
        FxTestSupport.Loaded<AdminLoginScreenController> loaded =
                FxTestSupport.load("AdminLoginScreen");

        JavaFxTestSupport.run(() -> {
            TextField username = (TextField) loaded.root().lookup("#usernameField");
            PasswordField password = (PasswordField) loaded.root().lookup("#passwordField");
            Label error = (Label) loaded.root().lookup("#errorLabel");

            username.setText("admin");
            password.setText("wrong");
            loaded.controller().signIn(new ActionEvent());

            assertEquals("Wrong username or password.", error.getText());
            assertEquals("", password.getText());
        });
    }

    @Test
    void emptyCredentialsAreRejected() {
        h2db.getAdminManager().seedDefaultAdmin();
        FxTestSupport.Loaded<AdminLoginScreenController> loaded =
                FxTestSupport.load("AdminLoginScreen");

        JavaFxTestSupport.run(() -> {
            TextField username = (TextField) loaded.root().lookup("#usernameField");
            PasswordField password = (PasswordField) loaded.root().lookup("#passwordField");
            Label error = (Label) loaded.root().lookup("#errorLabel");

            username.setText(null);
            password.setText(null);
            loaded.controller().signIn(new ActionEvent());
            assertEquals("Wrong username or password.", error.getText());

            username.setText("   ");
            password.setText("");
            loaded.controller().signIn(new ActionEvent());
            assertEquals("Wrong username or password.", error.getText());
        });
    }

    @Test
    void signsInWithTheDemoAccountAndOpensTheDashboard() {
        h2db.getAdminManager().seedDefaultAdmin();
        FxTestSupport.Loaded<AdminLoginScreenController> loaded =
                FxTestSupport.load("AdminLoginScreen");
        Scene scene = FxTestSupport.installScene();

        JavaFxTestSupport.run(() -> {
            TextField username = (TextField) loaded.root().lookup("#usernameField");
            PasswordField password = (PasswordField) loaded.root().lookup("#passwordField");

            username.setText("  admin  ");
            password.setText("admin123");
            loaded.controller().signIn(new ActionEvent());

            assertTrue(scene.getRoot().getStyleClass().contains("screen"));
        });
    }

    @Test
    void reportsWhenTheDashboardCannotBeOpened() {
        h2db.getAdminManager().seedDefaultAdmin();
        FxTestSupport.Loaded<AdminLoginScreenController> loaded =
                FxTestSupport.load("AdminLoginScreen");

        JavaFxTestSupport.run(() -> {
            TextField username = (TextField) loaded.root().lookup("#usernameField");
            PasswordField password = (PasswordField) loaded.root().lookup("#passwordField");
            username.setText("admin");
            password.setText("admin123");

            try (MockedStatic<JavaFX> javaFx = mockStatic(JavaFX.class)) {
                javaFx.when(() -> JavaFX.getBean(AdminManager.class))
                        .thenReturn(h2db.getAdminManager());
                javaFx.when(() -> JavaFX.setRoot(anyString()))
                        .thenThrow(new IOException("disk"));

                loaded.controller().signIn(new ActionEvent());

                Label error = (Label) loaded.root().lookup("#errorLabel");
                assertTrue(error.isVisible());
                assertEquals("Could not open the dashboard. Please try again.", error.getText());
            }
        });
    }

    @Test
    void backLinkReturnsToTheIntroduction() {
        FxTestSupport.Loaded<AdminLoginScreenController> loaded =
                FxTestSupport.load("AdminLoginScreen");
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
}
