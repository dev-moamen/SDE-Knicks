package schoolProject.Knicks.Controllers;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import javafx.event.ActionEvent;
import javafx.scene.Scene;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import schoolProject.Knicks.support.AbstractParkifyTest;
import schoolProject.Knicks.support.FxTestSupport;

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
    void introductionSendsSignedOutVisitorsToTheCustomerLogin() throws Exception {
        h2db.getCurrentUser().setCustomer(null);
        FxTestSupport.Loaded<IntroductionScreenController> loaded =
                FxTestSupport.load("IntroductionScreen");

        loaded.controller().switchToHomeScreen(new ActionEvent());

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
    void profileSignOutClearsTheSessionAndReturnsToTheCustomerLogin() throws Exception {
        FxTestSupport.Loaded<MyProfileScreenController> loaded = FxTestSupport.load("MyProfileScreen");

        loaded.controller().signOut(new ActionEvent());

        assertTrue(scene.getRoot().getStyleClass().contains("login-screen"));
        assertNull(h2db.getCurrentUser().getCustomer());
    }

    @Test
    void scanPlateScreenNavigatesToAdmin() throws Exception {
        FxTestSupport.Loaded<ScanPlateScreenController> loaded = FxTestSupport.load("ScanPlateScreen");

        loaded.controller().switchToAdminScreen(new ActionEvent());

        assertTrue(scene.getRoot().getStyleClass().contains("screen"));
    }
}
