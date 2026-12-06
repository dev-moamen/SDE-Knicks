package schoolProject.Knicks;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;

import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.springframework.boot.SpringApplication;

class LauncherMainTest {

    @Test
    void springInitMainDelegatesToSpringApplication() {
        try (MockedStatic<SpringApplication> application = mockStatic(SpringApplication.class)) {
            SpringInit.main(new String[]{"--test"});

            application.verify(() -> SpringApplication.run(eq(SpringInit.class), any(String[].class)));
        }
    }

    @Test
    void initMainLaunchesJavaFx() throws Exception {
        try (MockedStatic<javafx.application.Application> application =
                     mockStatic(javafx.application.Application.class)) {
            new Init();
            Init.main(new String[]{"--test"});

            application.verify(() -> javafx.application.Application.launch(
                    eq(JavaFX.class), any(String[].class)));
        }
    }
}
