package symulatorgui;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.stage.Stage;
import javafx.scene.control.ColorPicker;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;

public class SamochodApp extends Application {
    @Override
    public void start(Stage stage) throws Exception {
        FXMLLoader loader = new FXMLLoader(
                getClass().getResource("/agh/po/symulatorgui/samochod-view.fxml")
        );
        stage.setTitle("Symulator samochodu");
        stage.setScene(new Scene(loader.load(), 1000, 600));
        // Pobieramy kontrolkę wyboru koloru z pliku FXML
        ColorPicker backgroundColorPicker =
                (ColorPicker) loader.getNamespace().get("backgroundColorPicker");
        // Pobieramy kontener naszej mapy z pliku FXML

        Pane mapPane = (Pane) loader.getNamespace().get("mapPane");
        // Wykonujemy kod za każdym razem, gdy wybierzemy kolor

        backgroundColorPicker.setOnAction(event -> {
            // Pobieramy aktualnie wybrany kolor
            Color color = backgroundColorPicker.getValue();

            // Zamieniamy kolor na zapis szesnastkowy RGB
            String hex = "#" + color.toString().substring(2, 8);

            // Zmieniamy kolor tła mapy
            mapPane.setStyle("-fx-background-color: " + hex + ";");

        });
        // wyswietlenie okna
        stage.show();
    }
    public static void main(String[] args) {
        launch(args);
    }
}
