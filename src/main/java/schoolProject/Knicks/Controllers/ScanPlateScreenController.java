package schoolProject.Knicks.Controllers;

import java.io.IOException;
import java.util.Locale;

import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.layout.VBox;
import schoolProject.Knicks.JavaFX;
import schoolProject.Knicks.Models.Car;
import schoolProject.Knicks.Models.CarRepo;
import schoolProject.Knicks.Models.Customer;
import schoolProject.Knicks.PlateScanSession;
import schoolProject.Knicks.PlateScanner;

/**
 * Live license-plate scanning screen. The camera is opened by the local
 * fast-alpr process in {@code src/main/plate-recog-py}; this controller starts
 * it automatically and turns its first read into a customer lookup.
 */
public class ScanPlateScreenController {

    @FXML private Label scanStatus;
    @FXML private ProgressIndicator scanProgress;
    @FXML private Button cancelScanButton;
    @FXML private Button scanAgainButton;
    @FXML private VBox resultCard;
    @FXML private Label resultPlate;
    @FXML private Label resultConfidence;
    @FXML private Label resultOwner;
    @FXML private Label resultVehicle;
    @FXML private Button openCustomerButton;

    private PlateScanner.ScanTask scanTask;
    private Car matchedCar;

    @FXML
    public void initialize() {
        resetResult();
        if (autoStartEnabled()) {
            startScan();
        }
    }

    static boolean autoStartEnabled() {
        return !"false".equalsIgnoreCase(System.getProperty("plate.recog.autostart", "true"));
    }

    @FXML
    void startScan(ActionEvent event) {
        startScan();
    }

    void startScan() {
        if (scanTask != null && scanTask.isRunning()) {
            return;
        }

        resetResult();
        showScanningUi();

        scanTask = PlateScanner.createTask();
        scanStatus.textProperty().bind(scanTask.messageProperty());

        scanTask.setOnSucceeded(event -> showResult(scanTask.getValue()));
        scanTask.setOnFailed(event -> {
            String message = scanTask.getException().getMessage();
            if (message == null || message.isBlank()) {
                message = "The plate scanner could not read a plate. Check the camera and try again.";
            }
            showFailure(message);
        });
        scanTask.setOnCancelled(event -> showStopped());

        Thread worker = new Thread(scanTask, "plate-scanner");
        worker.setDaemon(true);
        worker.start();
    }

    @FXML
    void cancelScan(ActionEvent event) {
        cancelScan();
    }

    void cancelScan() {
        if (scanTask != null) {
            scanTask.cancel();
        }
    }

    @FXML
    void openCustomerRecord(ActionEvent event) throws IOException {
        if (matchedCar == null) {
            return;
        }
        PlateScanSession.remember(matchedCar);
        JavaFX.setRoot("/javafxml/AdminScreen");
    }

    @FXML
    void switchToAdminScreen(ActionEvent event) throws IOException {
        cancelScan();
        JavaFX.setRoot("/javafxml/AdminScreen");
    }

    private void showScanningUi() {
        scanProgress.setVisible(true);
        scanProgress.setManaged(true);
        cancelScanButton.setVisible(true);
        cancelScanButton.setManaged(true);
        cancelScanButton.setDisable(false);
        scanAgainButton.setVisible(false);
        scanAgainButton.setManaged(false);
        resultCard.setVisible(false);
        resultCard.setManaged(false);
        openCustomerButton.setVisible(false);
        openCustomerButton.setManaged(false);
        setStatus("Starting the camera...");
    }

    void showResult(PlateScanner.Result result) {
        unbindStatus();
        showScanningFinishedUi();

        matchedCar = findCar(result.plate());
        String plateText = result.text() == null || result.text().isBlank()
                ? result.plate()
                : result.text();
        resultPlate.setText(plateText);
        resultConfidence.setText(String.format(Locale.ROOT, "Confidence %.0f%%",
                result.confidence() * 100));

        if (matchedCar == null) {
            resultOwner.setText("No registered vehicle matches this plate.");
            resultVehicle.setText("Check the plate and try again, or search the customer manually.");
            openCustomerButton.setVisible(false);
            openCustomerButton.setManaged(false);
            setStatus("Plate recognized, but no matching vehicle was found.");
        } else {
            Customer owner = matchedCar.getCustomer();
            resultOwner.setText(owner == null ? "Unknown owner" : ownerLine(owner));
            resultVehicle.setText(vehicleLine(matchedCar));
            openCustomerButton.setVisible(true);
            openCustomerButton.setManaged(true);
            setStatus("Plate recognized. Customer record found.");
        }

        resultCard.setVisible(true);
        resultCard.setManaged(true);
    }

    void showFailure(String message) {
        unbindStatus();
        showScanningFinishedUi();
        matchedCar = null;
        setStatus(message);
    }

    void showStopped() {
        unbindStatus();
        showScanningFinishedUi();
        matchedCar = null;
        setStatus("Scan stopped.");
    }

    private void showScanningFinishedUi() {
        scanProgress.setVisible(false);
        scanProgress.setManaged(false);
        cancelScanButton.setVisible(false);
        cancelScanButton.setManaged(false);
        scanAgainButton.setVisible(true);
        scanAgainButton.setManaged(true);
    }

    private void resetResult() {
        matchedCar = null;
        resultCard.setVisible(false);
        resultCard.setManaged(false);
        openCustomerButton.setVisible(false);
        openCustomerButton.setManaged(false);
        resultPlate.setText("\u2014");
        resultConfidence.setText("");
        resultOwner.setText("");
        resultVehicle.setText("");
    }

    private Car findCar(String plate) {
        String expected = PlateScanner.normalizePlate(plate);
        if (expected.isEmpty()) {
            return null;
        }
        return JavaFX.getBean(CarRepo.class).findAll().stream()
                .filter(car -> expected.equals(PlateScanner.normalizePlate(car.getLicensePlate())))
                .findFirst()
                .orElse(null);
    }

    private String ownerLine(Customer customer) {
        String name = customer.getName() == null || customer.getName().isBlank()
                ? "Customer #" + customer.getId()
                : customer.getName();
        if (customer.getEmail() == null || customer.getEmail().isBlank()) {
            return name;
        }
        return name + " \u00b7 " + customer.getEmail();
    }

    private String vehicleLine(Car car) {
        StringBuilder line = new StringBuilder();
        appendPart(line, car.getManufacturer());
        appendPart(line, car.getModel());
        appendPart(line, car.getColor());
        if (car.getYear() > 0) {
            appendPart(line, String.valueOf(car.getYear()));
        }
        return line.toString();
    }

    private void appendPart(StringBuilder line, String value) {
        if (value == null || value.isBlank()) {
            return;
        }
        if (line.length() > 0) {
            line.append(" \u00b7 ");
        }
        line.append(value);
    }

    private void setStatus(String message) {
        scanStatus.setText(message);
    }

    private void unbindStatus() {
        if (scanStatus.textProperty().isBound()) {
            scanStatus.textProperty().unbind();
        }
    }
}
