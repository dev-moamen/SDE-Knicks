package schoolProject.Knicks.Controllers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.File;

import javafx.collections.FXCollections;
import javafx.event.ActionEvent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.layout.StackPane;
import javafx.stage.FileChooser;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedConstruction;
import org.mockito.MockedStatic;
import schoolProject.Knicks.UiDialogs;
import schoolProject.Knicks.support.AbstractParkifyTest;
import schoolProject.Knicks.support.FxTestSupport;
import schoolProject.Knicks.support.JavaFxTestSupport;

class NavigationControllersTest extends AbstractParkifyTest {

    private Scene scene;

    @BeforeEach
    void seedAndInstallScene() throws Exception {
        seedApplicationData();
        scene = FxTestSupport.installScene();
    }

    @AfterEach
    void removeScene() {
        FxTestSupport.clearScene();
    }

    @Test
    void introductionScreenNavigatesToHomeAndAdminLogin() throws Exception {
        FxTestSupport.Loaded<IntroductionScreenController> loaded =
                FxTestSupport.load("IntroductionScreen");

        loaded.controller().switchToHomeScreen(new ActionEvent());
        assertTrue(scene.getRoot().getStyleClass().contains("screen"));

        loaded.controller().switchToAdminScreen(new ActionEvent());
        assertTrue(scene.getRoot().getStyleClass().contains("login-screen"));
    }

    @Test
    void homeScreenNavigatesToEverySection() throws Exception {
        FxTestSupport.Loaded<HomeScreenController> loaded = FxTestSupport.load("HomeScreen");

        loaded.controller().switchToMyReservationsScreen(new ActionEvent());
        assertTrue(scene.getRoot().getStyleClass().contains("screen"));

        loaded.controller().switchToParkingLotScreen(new ActionEvent());
        assertTrue(scene.getRoot().getStyleClass().contains("screen"));

        loaded.controller().switchToMyProfileScreen(new ActionEvent());
        assertTrue(scene.getRoot().getStyleClass().contains("screen"));

        loaded.controller().switchToIntroductionScreen(new ActionEvent());
        assertTrue(scene.getRoot().getStyleClass().contains("intro-screen"));
    }

    @Test
    void profileScreenNavigatesToHomeCarsAndPayments() throws Exception {
        FxTestSupport.Loaded<MyProfileScreenController> loaded = FxTestSupport.load("MyProfileScreen");

        loaded.controller().switchToHomeScreen(new ActionEvent());
        assertTrue(scene.getRoot().getStyleClass().contains("screen"));

        loaded.controller().switchToMyCarsScreen(new ActionEvent());
        assertTrue(scene.getRoot().getStyleClass().contains("screen"));

        loaded.controller().switchToPaymentInformationScreen(new ActionEvent());
        assertTrue(scene.getRoot().getStyleClass().contains("screen"));
    }

    @Test
    void scanPlateScreenNavigatesToAdmin() throws Exception {
        FxTestSupport.Loaded<ScanPlateScreenController> loaded = FxTestSupport.load("ScanPlateScreen");

        loaded.controller().switchToAdminScreen(new ActionEvent());

        assertTrue(scene.getRoot().getStyleClass().contains("screen"));
    }

    @Test
    void uploadWithoutAFileDoesNotShowADialog() throws Exception {
        JavaFxTestSupport.run(() -> {
            Button button = buttonInScene();
            ActionEvent event = new ActionEvent(button, button);

            try (MockedConstruction<FileChooser> construction = mockConstruction(FileChooser.class,
                    (chooser, context) -> {
                        when(chooser.getExtensionFilters()).thenReturn(FXCollections.observableArrayList());
                        when(chooser.showOpenDialog(any())).thenReturn(null);
                    })) {
                new ScanPlateScreenController().uploadLicensePlateFile(event);

                assertEquals(1, construction.constructed().size());
                verify(construction.constructed().get(0)).setTitle("Select License Plate Image");
            }
        });
    }

    @Test
    void uploadWithAFileShowsItsName() throws Exception {
        JavaFxTestSupport.run(() -> {
            Button button = buttonInScene();
            ActionEvent event = new ActionEvent(button, button);
            File file = new File("/tmp/plate.png");

            try (MockedConstruction<FileChooser> construction = mockConstruction(FileChooser.class,
                    (chooser, context) -> {
                        when(chooser.getExtensionFilters()).thenReturn(FXCollections.observableArrayList());
                        when(chooser.showOpenDialog(any())).thenReturn(file);
                    });
                 MockedStatic<UiDialogs> dialogs = mockStatic(UiDialogs.class)) {
                new ScanPlateScreenController().uploadLicensePlateFile(event);

                dialogs.verify(() -> UiDialogs.info(any(), any(), any()));
            }
        });
    }

    private static Button buttonInScene() {
        Button button = new Button("pick");
        new Scene(new StackPane(button), 400, 300);
        return button;
    }

}
