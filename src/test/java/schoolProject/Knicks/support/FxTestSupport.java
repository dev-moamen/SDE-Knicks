package schoolProject.Knicks.support;

import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

/** Small helpers shared by the JavaFX controller tests. */
public final class FxTestSupport {

    private FxTestSupport() {
    }

    public static <T> Loaded<T> load(String fxmlName) {
        return JavaFxTestSupport.call(() -> {
            FXMLLoader loader = new FXMLLoader(
                    FxTestSupport.class.getResource("/javafxml/" + fxmlName + ".fxml"));
            Parent root = loader.load();
            return new Loaded<>(root, loader.getController());
        });
    }

    /** Installs a real scene so controllers that navigate can load the next screen. */
    public static Scene installScene() {
        return JavaFxTestSupport.call(() -> {
            Scene scene = new Scene(new StackPane(), 1180, 820);
            JavaFxTestSupport.setScene(scene);
            return scene;
        });
    }

    public static void clearScene() {
        JavaFxTestSupport.run(() -> JavaFxTestSupport.setScene(null));
    }

    public static Stage show(Parent root) {
        return JavaFxTestSupport.call(() -> {
            Stage stage = new Stage();
            stage.setScene(new Scene(root, 1180, 820));
            stage.show();
            root.applyCss();
            root.layout();
            return stage;
        });
    }

    public static void close(Stage stage) {
        if (stage == null) {
            return;
        }
        JavaFxTestSupport.run(stage::close);
    }

    /** Runs one pending pulse so Platform.runLater work and layout have happened. */
    public static void flush() {
        JavaFxTestSupport.call(() -> null);
        JavaFxTestSupport.call(() -> null);
    }

    public record Loaded<T>(Parent root, T controller) {
    }
}
