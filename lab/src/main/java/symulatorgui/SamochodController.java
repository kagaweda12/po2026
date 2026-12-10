package symulatorgui;

import agh.po.symulator.*;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.image.ImageView;
import javafx.scene.layout.Pane;


public class SamochodController {

    // Przyciski
    @FXML private Button addCarButton;
    @FXML private Button removeCarButton;
    @FXML private Button startButton;
    @FXML private Button stopButton;
    @FXML private Button accelerateButton;
    @FXML private Button decelerateButton;
    @FXML private Button gearUpButton;
    @FXML private Button gearDownButton;
    @FXML private Button pressClutchButton;
    @FXML private Button releaseClutchButton;

    // Pola podglądu
    @FXML private TextField modelTextField;
    @FXML private TextField registrationTextField;
    @FXML private TextField weightTextField;
    @FXML private TextField speedTextField;
    @FXML private TextField carStateTextField;
    @FXML private TextField engineNameTextField;
    @FXML private TextField enginePriceTextField;
    @FXML private TextField engineWeightTextField;
    @FXML private TextField rpmTextField;
    @FXML private TextField gearboxNameTextField;
    @FXML private TextField gearboxPriceTextField;
    @FXML private TextField gearboxWeightTextField;
    @FXML private TextField gearTextField;
    @FXML private TextField clutchNameTextField;
    @FXML private TextField clutchPriceTextField;
    @FXML private TextField clutchWeightTextField;
    @FXML private TextField clutchStateTextField;

    // Pozostałe kontrolki
    @FXML private ComboBox<Samochod> carComboBox;
    @FXML private ColorPicker backgroundColorPicker;
    @FXML private Pane mapPane;
    @FXML private ImageView carImageView;

    private Samochod utworzSamochod(String nrRejest, String model) {
        Silnik silnik = new Silnik("1.6", 150, 5000, 6000);

        Sprzeglo sprzeglo = new Sprzeglo("Tarczowe", 10,300);

        Skrzynia_biegow skrzynia = new Skrzynia_biegow("Manual", 50, 2000, 5, sprzeglo);

        Pozycja pozycja = new Pozycja(0, 0);

        return new Samochod(nrRejest, model, 180, silnik, skrzynia, pozycja);
    }
    private Samochod samochod = utworzSamochod("KR 12345", "Fiat");

    @FXML
    private void onStartButton() {
        samochod.wlacz();
    }

    @FXML
    private void onStopButton() {
        samochod.wylacz();
    }

    @FXML
    private void onAccelerateButton() {
        samochod.getSilnik().zwiekszObroty();
    }

    @FXML
    private void onDecelerateButton() {
        samochod.getSilnik().zmniejszObroty();
    }

    @FXML
    private void onPressClutchButton() {
        samochod.getSkrzynia().getSprzeglo().wcisnij();
    }

    @FXML
    private void onReleaseClutchButton() {
        samochod.getSkrzynia().getSprzeglo().zwolnij();
    }
    @FXML
    private void onGearUpButton() {
        try {
            samochod.getSkrzynia().zwiekszBieg();
        } catch (Exception e) {
            System.out.println(e.getMessage());
        }
    }

    @FXML
    private void onGearDownButton() {
        try {
            samochod.getSkrzynia().zmniejszBieg();
        } catch (Exception e) {
            System.out.println(e.getMessage());
        }
    }
    private void refresh() {
        modelTextField.setText(samochod.getModel());

        registrationTextField.setText(samochod.getNrRejest());

        weightTextField.setText(
                String.valueOf(samochod.getWaga()));

        speedTextField.setText(
                String.valueOf(samochod.getAktPredkosc()));

        carStateTextField.setText(
                samochod.isStanWlaczenia()
                        ? "Włączony" : "Wyłączony");

        rpmTextField.setText(
                String.valueOf(samochod.getSilnik().getObroty()));

        gearTextField.setText(
                String.valueOf(samochod.getSkrzynia().getAktualnyBieg()));
    }
}