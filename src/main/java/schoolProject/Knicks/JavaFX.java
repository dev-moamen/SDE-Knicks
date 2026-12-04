package schoolProject.Knicks;

import java.io.IOException;
import java.sql.SQLException;

import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.text.Font;
import javafx.stage.Stage;

public class JavaFX extends Application{
    private static Scene scene;
    private static ConfigurableApplicationContext springContext;

    public static <T> T getBean(Class<T> type) { return springContext.getBean(type); }

	@Override
	public void start(Stage stage) throws IOException, SQLException {
	    springContext = SpringApplication.run(SpringInit.class);

        Font.loadFont(
                JavaFX.class.getResourceAsStream("/javafxml/fonts/NotoSans-CondensedBlack.ttf"), 12);

        scene = new Scene(loadFXML("/javafxml/IntroductionScreen"), 1180, 820);
        scene.getStylesheets().add(
                JavaFX.class.getResource("/javafxml/app.css").toExternalForm());
        stage.setScene(scene);
        stage.setTitle("Parkify");
        stage.setMinWidth(1024);
        stage.setMinHeight(700);
        stage.show();
        stage.centerOnScreen();
    }

    @Override
    public void stop() {
        PlateScanner.shutdown();
        if (springContext != null) {
            springContext.close();
        }
    }

	public static void setRoot(String fxml) throws IOException {
	    scene.setRoot(loadFXML(fxml));
	}

 private static Parent loadFXML(String fxml) throws IOException {
        FXMLLoader fxmlLoader =
                new FXMLLoader(JavaFX.class.getResource(fxml + ".fxml"));
        return fxmlLoader.load();
    }
}
