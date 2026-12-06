package schoolProject.Knicks;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;

import javafx.scene.Scene;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;
import schoolProject.Knicks.Models.CustomerRepo;
import schoolProject.Knicks.support.AbstractParkifyTest;
import schoolProject.Knicks.support.FxTestSupport;
import schoolProject.Knicks.support.JavaFxTestSupport;

class JavaFXTest extends AbstractParkifyTest {

    @AfterEach
    void cleanUp() {
        FxTestSupport.clearScene();
    }

    @Test
    void getBeanReadsFromTheInstalledSpringContext() {
        assertSame(applicationContext.getBean(CustomerRepo.class),
                JavaFX.getBean(CustomerRepo.class));
    }

    @Test
    void startBuildsTheIntroductionSceneAndStopClosesSpring() {
        ConfigurableApplicationContext context = mock(ConfigurableApplicationContext.class);
        ConfigurableApplicationContext previous = JavaFxTestSupport.getSpringContext();
        Stage[] stageHolder = new Stage[1];
        try {
            JavaFxTestSupport.run(() -> {
                try (MockedStatic<SpringApplication> application =
                             mockStatic(SpringApplication.class)) {
                    application.when(() -> SpringApplication.run(SpringInit.class))
                            .thenReturn(context);

                    JavaFX app = new JavaFX();
                    Stage stage = new Stage();
                    app.start(stage);
                    stageHolder[0] = stage;

                    assertTrue(stage.isShowing());
                    assertEquals("Parkify", stage.getTitle());
                    assertNotNull(stage.getScene());
                    assertNotNull(stage.getScene().getRoot());
                    assertTrue(stage.getMinWidth() >= 1024);
                    assertTrue(stage.getMinHeight() >= 700);
                    assertTrue(stage.getScene().getStylesheets().stream()
                            .anyMatch(style -> style.endsWith("app.css")));

                    app.stop();
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            });
        } finally {
            JavaFxTestSupport.setSpringContext(previous);
        }

        verify(context).close();
        FxTestSupport.close(stageHolder[0]);
    }

    @Test
    void setRootSwapsTheSceneContent() {
        Scene scene = FxTestSupport.installScene();
        var original = scene.getRoot();

        JavaFxTestSupport.run(() -> {
            try {
                JavaFX.setRoot("/javafxml/HomeScreen");
                assertNotNull(scene.getRoot());
                assertNotSame(original, scene.getRoot());

                JavaFX.setRoot("/javafxml/IntroductionScreen");
                assertNotNull(scene.getRoot());
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        });

        assertFalse(scene.getRoot() instanceof StackPane);
    }

    @Test
    void stopDoesNothingWithoutAContext() {
        JavaFxTestSupport.setSpringContext(null);
        new JavaFX().stop();
        JavaFxTestSupport.setSpringContext(applicationContext);
    }
}
