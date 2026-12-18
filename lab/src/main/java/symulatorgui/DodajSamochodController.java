package symulatorgui;

import agh.po.symulator.*;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.stage.Stage;

public class DodajSamochodController {

    @FXML private TextField modelTextField;
    @FXML private TextField registrationTextField;
    @FXML private ComboBox<RodzajSilnika> engineComboBox;
    @FXML private Button confirmButton;
    @FXML private Button cancelButton;

    @FXML
    public void initialize() {
        engineComboBox.getItems().addAll(RodzajSilnika.values());
        engineComboBox.getSelectionModel().selectFirst();
    }

    @FXML
    private void onCancelButton() {
        Stage stage = (Stage) cancelButton.getScene().getWindow();
        stage.close();
    }
    private SamochodController mainController; // nowe pole

    public void setMainController(SamochodController mainController) { //metoda - dostep do glownego kontrolera  dost
        this.mainController = mainController;
    }
    @FXML
    private void onConfirmButton() {

        String model = modelTextField.getText().trim();
        String nrRejest = registrationTextField.getText().trim(); // potrzeba do sprawdzenia czy sie nie powtorzy

        if (model.isEmpty() || nrRejest.isEmpty()) {
            pokazBlad("Uzupełnij wszystkie pola!");
            return;
        }

        if (mainController.czyNumerIstnieje(nrRejest)) { // sprawdzenie
            pokazBlad("Taki numer rejestracyjny już istnieje!");
            return;
        }

        Silnik silnik = engineComboBox.getValue().utworz();

        Sprzeglo sprzeglo = new Sprzeglo("Tarczowe", 10, 300);

        Skrzynia_biegow skrzynia =
                new Skrzynia_biegow("Manual", 50, 2000, 5, sprzeglo);

        Pozycja pozycja = new Pozycja(0, 0);

        Samochod nowy = new Samochod(
                nrRejest, model, 180, silnik, skrzynia, pozycja);

        mainController.dodajSamochod(nowy);

        Stage stage = (Stage) confirmButton.getScene().getWindow();
        stage.close();
    }
    private void pokazBlad(String wiadomosc) { // ta sama metoda do sprawdzenia bledu co w glownym kontolerze

        Alert alert = new Alert(Alert.AlertType.ERROR);

        alert.setTitle("Błąd");
        alert.setHeaderText(null);
        alert.setContentText(wiadomosc);
        alert.showAndWait();
    }
}