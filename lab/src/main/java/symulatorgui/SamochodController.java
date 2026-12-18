package symulatorgui;

import agh.po.symulator.*;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.image.ImageView;
import javafx.scene.layout.Pane;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.stage.Stage;
import java.io.IOException;

public class SamochodController implements SamochodListener {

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

    private Samochod samochod;

    private ObservableList<Samochod> samochody =
            FXCollections.observableArrayList();

    private Samochod utworzSamochod(String nrRejest, String model) {

        Silnik silnik = new Silnik("1.6", 150, 5000, 6000);

        Sprzeglo sprzeglo = new Sprzeglo("Tarczowe", 10, 300);

        Skrzynia_biegow skrzynia =
                new Skrzynia_biegow("Manual", 50, 2000, 5, sprzeglo);

        Pozycja pozycja = new Pozycja(0, 0);

        return new Samochod(nrRejest, model, 180, silnik, skrzynia, pozycja);
    }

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
        samochod.zwiekszObroty();
    }

    @FXML
    private void onDecelerateButton() {
        samochod.zmniejszObroty();
    }

    @FXML
    private void onPressClutchButton() {
        samochod.wcisnijSprzeglo();
    }

    @FXML
    private void onReleaseClutchButton() {
        samochod.zwolnijSprzeglo();
    }

    @FXML
    private void onGearUpButton() {
        try {
            if (!samochod.isStanWlaczenia()
                    && samochod.getSkrzynia().getAktualnyBieg() >= 1) {

                throw new Exception("Ruszamy z jedynki");
            }

            samochod.zwiekszBieg();

        } catch (Exception e) {
            pokazBlad(e.getMessage());
        }
    }

    @FXML
    private void onGearDownButton() {
        try {
            samochod.zmniejszBieg();
        } catch (Exception e) {
            pokazBlad(e.getMessage());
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

        // Pobieramy dane silnika, skrzyni i sprzęgła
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

        clutchStateTextField.setText(
                sprzeglo.isSprzeglo() ? "Wciśnięte" : "Zwolnione");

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

        // Obsługa zmiany wybranego samochodu
        carComboBox.setOnAction(event ->
                ustawAktywny(carComboBox.getSelectionModel().getSelectedItem()));

        // Wybranie pierwszego samochodu
        carComboBox.getSelectionModel().selectFirst();
        ustawAktywny(carComboBox.getSelectionModel().getSelectedItem());

        mapPane.setOnMouseClicked(event -> { // zmodyfikowana funckcja przemieszczenie się do pozycji

            double x = event.getX() - carImageView.getLayoutX() // ogryginalna wersja nie zatrzymywała samochodu w pkt
                    // docelowym myszki tylko była względem lewego rogu mapy, zmieniłem to aby samochod się mogł poruszać
                    // do faktycznego pkt klikniecia myszki
                    - carImageView.getBoundsInLocal().getWidth() / 2;

            double y = event.getY() - carImageView.getLayoutY()
                    - carImageView.getBoundsInLocal().getHeight() / 2;

            Pozycja cel = new Pozycja(x, y);

            samochod.jedzDo(cel);
        });
    }
    // usuwanie i dodawanie samochodow:
    @FXML
    private void onRemoveCarButton() {

        if (samochody.size() <= 1) {
            pokazBlad("Nie można usunąć ostatniego samochodu!");
            return;
        }

        samochod.interrupt(); // aby zakonczyc watek uusnietego auta, aby nie dzialal w tle

        samochody.remove(samochod);

        carComboBox.getSelectionModel().selectFirst();

        ustawAktywny(carComboBox.getSelectionModel().getSelectedItem());
    }


    @FXML
    private void onAddCarButton() throws IOException {

        FXMLLoader loader = new FXMLLoader(
                getClass().getResource("/agh/po/symulatorgui/dodaj-samochod-view.fxml"));

        Stage stage = new Stage();
        stage.setScene(new Scene(loader.load()));
        stage.setTitle("Dodaj nowy samochód");

        DodajSamochodController ctrl = loader.getController();
        ctrl.setMainController(this);

        stage.show();
    }

    public void dodajSamochod(Samochod nowy) {
        samochody.add(nowy);

        carComboBox.getSelectionModel().select(nowy);

        ustawAktywny(nowy);
    }

    public boolean czyNumerIstnieje(String nrRejest) { //dodatkowa metoda sprawdza czy rejestracja jest juz zajeta
        for (Samochod s : samochody) {
            if (s.getNrRejest().equalsIgnoreCase(nrRejest)) {
                return true;
            }
        }

        return false;
    }
    private void ustawAktywny(Samochod nowy) {

        if (samochod != null) {
            samochod.removeListener(this);
        }

        samochod = nowy;

        if (samochod != null) {
            samochod.addListener(this);
            refresh();
        }
    }

    @Override
    public void update() {
        Platform.runLater(() -> {
            if (samochod != null) {
                refresh();
            }
        });
    }
}