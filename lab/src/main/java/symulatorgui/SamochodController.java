package symulatorgui;

import agh.po.symulator.*;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.image.ImageView;
import javafx.scene.layout.Pane;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;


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
    private Samochod samochod;

    private ObservableList<Samochod> samochody =
            FXCollections.observableArrayList();

    @FXML
    private void onStartButton() {
        samochod.wlacz();
        refresh();
    }

    @FXML
    private void onStopButton() {
        samochod.wylacz();
        refresh();
    }

    @FXML
    private void onAccelerateButton() {
        samochod.getSilnik().zwiekszObroty();
        refresh();
    }

    @FXML
    private void onDecelerateButton() {
        samochod.getSilnik().zmniejszObroty();
        refresh();
    }

    @FXML
    private void onPressClutchButton() {
        samochod.getSkrzynia().getSprzeglo().wcisnij();
        refresh();
    }

    @FXML
    private void onReleaseClutchButton() {
        samochod.getSkrzynia().getSprzeglo().zwolnij();
        refresh();
    }
    @FXML
    private void onGearUpButton() {
        try {
            if (!samochod.isStanWlaczenia()
                    && samochod.getSkrzynia().getAktualnyBieg() >= 1) {

                throw new Exception("Ruszamy z jedynki");
            }

            samochod.getSkrzynia().zwiekszBieg();

        } catch (Exception e) {
            pokazBlad(e.getMessage()); // pobieramy nasz glowny exception z klasy skrzynia_biegow
        }

        refresh();
    }

    @FXML
    private void onGearDownButton() {
        try {
            samochod.getSkrzynia().zmniejszBieg();
        } catch (Exception e) {
            pokazBlad(e.getMessage());
        }
        refresh();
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

        // pobieramy dane silnika, skrzyni, sprzegla
        Silnik silnik = samochod.getSilnik();
        Skrzynia_biegow skrzynia = samochod.getSkrzynia();
        Sprzeglo sprzeglo = skrzynia.getSprzeglo();

        engineNameTextField.setText(silnik.getNazwa());
        enginePriceTextField.setText(String.valueOf(silnik.getCena()));
        engineWeightTextField.setText(String.valueOf(silnik.getWaga()));

        gearboxNameTextField.setText(skrzynia.getNazwa());
        gearboxPriceTextField.setText(String.valueOf(skrzynia.getCena()));
        gearboxWeightTextField.setText(String.valueOf(skrzynia.getWaga()));

        clutchNameTextField.setText(sprzeglo.getNazwa());
        clutchPriceTextField.setText(String.valueOf(sprzeglo.getCena()));
        clutchWeightTextField.setText(String.valueOf(sprzeglo.getWaga()));

        clutchStateTextField.setText(sprzeglo.isSprzeglo() ? "Wciśnięte" : "Zwolnione");

        // Aktualizacja pozycji samochodu na mapie
        carImageView.setTranslateX(samochod.getAktPozycja().getX());
        carImageView.setTranslateY(samochod.getAktPozycja().getY());
    }
    private void pokazBlad(String wiadomosc) {
        Alert alert = new Alert(Alert.AlertType.ERROR);

        alert.setTitle("Błąd");
        alert.setHeaderText(null);
        alert.setContentText(wiadomosc);
        alert.showAndWait();
    }
    @FXML
    public void initialize() {

        // Tworzenie samochodów
        samochody.add(utworzSamochod("KR 42021", "Cadilac"));
        samochody.add(utworzSamochod("KR 21371", "Audi"));
        samochody.add(utworzSamochod("KR 77777", "BMW"));

        // Przekazanie listy do ComboBox
        carComboBox.setItems(samochody);

        // Wybranie pierwszego samochodu
        carComboBox.getSelectionModel().selectFirst();

        samochod = carComboBox.getSelectionModel().getSelectedItem();

        refresh();

        // Obsługa zmiany wybranego samochodu
        carComboBox.setOnAction(event -> {
            samochod = carComboBox.getSelectionModel().getSelectedItem();

            if (samochod != null) {
                refresh();
            }
        });
    }
    @FXML
    private void onRemoveCarButton() {

        if (samochody.size() <= 1) {
            pokazBlad("Nie można usunąć ostatniego samochodu!");
            return;
        }

        samochody.remove(samochod);

        carComboBox.getSelectionModel().selectFirst();

        samochod = carComboBox.getSelectionModel().getSelectedItem();

        refresh();
    }
}