package schoolProject.Knicks;

import static org.junit.jupiter.api.Assertions.assertNotNull;

import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import org.junit.jupiter.api.Test;
import schoolProject.Knicks.support.JavaFxTestSupport;

class FxSmokeTest {

    @Test
    void loadsIntroductionScreenOnTheJavaFxThread() {
        Parent root = JavaFxTestSupport.call(() -> {
            FXMLLoader loader = new FXMLLoader(
                    getClass().getResource("/javafxml/IntroductionScreen.fxml"));
            return loader.load();
        });
        assertNotNull(root);
    }
}
