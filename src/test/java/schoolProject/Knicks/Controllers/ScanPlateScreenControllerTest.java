package schoolProject.Knicks.Controllers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.lang.reflect.Field;
import java.util.List;
import java.util.function.Supplier;

import javafx.event.ActionEvent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.layout.VBox;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import schoolProject.Knicks.JavaFX;
import schoolProject.Knicks.Models.Car;
import schoolProject.Knicks.Models.CarRepo;
import schoolProject.Knicks.Models.Customer;
import schoolProject.Knicks.PlateScanner;
import schoolProject.Knicks.support.AbstractParkifyTest;
import schoolProject.Knicks.support.FxTestSupport;
import schoolProject.Knicks.support.JavaFxTestSupport;

class ScanPlateScreenControllerTest extends AbstractParkifyTest {

    private static final String DEFAULT_FAILURE =
            "The plate scanner could not read a plate. Check the camera and try again.";

    private Scene scene;
    private FxTestSupport.Loaded<ScanPlateScreenController> loaded;

    private Label status;
    private VBox resultCard;
    private Label resultPlate;
    private Label resultConfidence;
    private Label resultOwner;
    private Label resultVehicle;
    private Button openCustomerButton;
    private Button scanAgainButton;
    private ProgressIndicator scanProgress;

    @BeforeEach
    void loadScreen() throws Exception {
        seedApplicationData();
        scene = FxTestSupport.installScene();
        loaded = FxTestSupport.load("ScanPlateScreen");
        bindFields();
    }

    @AfterEach
    void removeScene() {
        FxTestSupport.clearScene();
    }

    @Test
    void startsInAnEmptyResultState() {
        assertFalse(resultCard.isVisible());
        assertEquals("\u2014", resultPlate.getText());
        assertEquals("", resultConfidence.getText());
        assertEquals("", resultOwner.getText());
        assertEquals("", resultVehicle.getText());
        assertFalse(openCustomerButton.isVisible());
        assertFalse(scanAgainButton.isVisible());
    }

    @Test
    void showsTheMatchingCustomerAndVehicleAndOpensTheirRecord() {
        JavaFxTestSupport.run(() -> loaded.controller()
                .showResult(new PlateScanner.Result("1abc123", "1-ABC-123", 0.987)));

        assertTrue(resultCard.isVisible());
        assertTrue(resultCard.isManaged());
        assertEquals("1-ABC-123", resultPlate.getText());
        assertEquals("Confidence 99%", resultConfidence.getText());
        assertTrue(resultOwner.getText().startsWith("Lajos"));
        assertTrue(resultVehicle.getText().contains("Volkswagen"));
        assertTrue(resultVehicle.getText().contains("Golf"));
        assertTrue(openCustomerButton.isVisible());
        assertTrue(scanAgainButton.isVisible());
        assertFalse(scanProgress.isVisible());
        assertEquals("Plate recognized. Customer record found.", status.getText());

        JavaFxTestSupport.run(() -> {
            try {
                loaded.controller().openCustomerRecord(new ActionEvent());
            } catch (IOException exception) {
                throw new RuntimeException(exception);
            }
        });

        assertTrue(scene.getRoot().getStyleClass().contains("screen"));
        FxTestSupport.flush();
    }

    @Test
    void fallsBackToTheNormalizedPlateWhenTheReadTextIsMissingOrBlank() {
        JavaFxTestSupport.run(() -> loaded.controller()
                .showResult(new PlateScanner.Result("1ABC123", "   ", 0.75)));
        assertEquals("1ABC123", resultPlate.getText());
        assertTrue(resultOwner.getText().startsWith("Lajos"));

        JavaFxTestSupport.run(() -> loaded.controller()
                .showResult(new PlateScanner.Result("1ABC123", null, 0.5)));
        assertEquals("1ABC123", resultPlate.getText());
        assertEquals("Confidence 50%", resultConfidence.getText());
    }

    @Test
    void reportsAPlateWithoutARegisteredVehicle() {
        JavaFxTestSupport.run(() -> loaded.controller()
                .showResult(new PlateScanner.Result("ZZ99999", "ZZ-99-999", 0.81)));

        assertTrue(resultCard.isVisible());
        assertEquals("ZZ-99-999", resultPlate.getText());
        assertEquals("Confidence 81%", resultConfidence.getText());
        assertEquals("No registered vehicle matches this plate.", resultOwner.getText());
        assertTrue(resultVehicle.getText().contains("try again"));
        assertFalse(openCustomerButton.isVisible());
        assertEquals("Plate recognized, but no matching vehicle was found.", status.getText());

        JavaFxTestSupport.run(() -> loaded.controller()
                .showResult(new PlateScanner.Result(" - ", " - ", 0.2)));
        assertEquals("No registered vehicle matches this plate.", resultOwner.getText());
    }

    @Test
    void describesVehiclesThatHaveOnlyAPlate() {
        Car car = carRepo.findAll().stream()
                .filter(candidate -> candidate.getCustomer() != null)
                .findFirst()
                .orElseThrow();
        car.setManufacturer(null);
        car.setModel("");
        car.setColor(null);
        car.setYear(0);
        carRepo.save(car);

        JavaFxTestSupport.run(() -> loaded.controller()
                .showResult(new PlateScanner.Result("1ABC123", "1-ABC-123", 0.9)));

        assertEquals("", resultVehicle.getText());
        assertTrue(openCustomerButton.isVisible());
    }

    @Test
    void handlesOwnersWithMissingOrCompleteContactDetails() {
        CarRepo repo = mock(CarRepo.class);
        Car carWithoutOwner = Car.builder().licensePlate("NONE1").build();
        Car carWithoutName = Car.builder()
                .licensePlate("NONE2")
                .customer(Customer.builder().id(7).build())
                .build();
        Car carWithEmail = Car.builder()
                .licensePlate("NONE3")
                .customer(Customer.builder().id(8).name("Jane Doe").email("jane@example.com").build())
                .build();
        Car carWithBlankEmail = Car.builder()
                .licensePlate("NONE4")
                .customer(Customer.builder().id(9).name("Blank Email").email("   ").build())
                .build();
        Car carWithBlankName = Car.builder()
                .licensePlate("NONE5")
                .customer(Customer.builder().id(10).name("   ").build())
                .build();
        when(repo.findAll()).thenReturn(
                List.of(carWithoutOwner),
                List.of(carWithoutName),
                List.of(carWithEmail),
                List.of(carWithBlankEmail),
                List.of(carWithBlankName));

        JavaFxTestSupport.run(() -> {
            try (MockedStatic<JavaFX> javafx = mockStatic(JavaFX.class)) {
                javafx.when(() -> JavaFX.getBean(CarRepo.class)).thenReturn(repo);

                loaded.controller().showResult(new PlateScanner.Result("NONE1", "NONE-1", 0.5));
                assertEquals("Unknown owner", resultOwner.getText());
                assertTrue(openCustomerButton.isVisible());

                loaded.controller().showResult(new PlateScanner.Result("NONE2", "NONE-2", 0.5));
                assertEquals("Customer #7", resultOwner.getText());

                loaded.controller().showResult(new PlateScanner.Result("NONE3", "NONE-3", 0.5));
                assertEquals("Jane Doe \u00b7 jane@example.com", resultOwner.getText());

                loaded.controller().showResult(new PlateScanner.Result("NONE4", "NONE-4", 0.5));
                assertEquals("Blank Email", resultOwner.getText());

                loaded.controller().showResult(new PlateScanner.Result("NONE5", "NONE-5", 0.5));
                assertEquals("Customer #10", resultOwner.getText());
            }
        });
    }

    @Test
    void reportsFailuresAndStoppedScansAndCanCancelWithoutAJob() {
        JavaFxTestSupport.run(() -> {
            loaded.controller().showFailure("Camera unavailable.");
            loaded.controller().cancelScan();
        });

        assertEquals("Camera unavailable.", status.getText());
        assertFalse(resultCard.isVisible());
        assertTrue(scanAgainButton.isVisible());
        assertFalse(openCustomerButton.isVisible());

        JavaFxTestSupport.run(() -> loaded.controller().showStopped());
        assertEquals("Scan stopped.", status.getText());
    }

    @Test
    void openingACustomerRecordWithoutAMatchDoesNothing() {
        Object originalRoot = scene.getRoot();

        JavaFxTestSupport.run(() -> {
            try {
                loaded.controller().openCustomerRecord(new ActionEvent());
            } catch (IOException exception) {
                throw new RuntimeException(exception);
            }
        });

        assertSame(originalRoot, scene.getRoot());
    }

    @Test
    void followsASuccessfulAutoStartedScan() throws Exception {
        loadWithTask(new StubScanTask(
                () -> new PlateScanner.Result("1abc123", "1-ABC-123", 0.99), null, 50));

        awaitStatus("Plate recognized. Customer record found.");
        assertTrue(resultCard.isVisible());
        assertEquals("1-ABC-123", resultPlate.getText());
        assertTrue(resultOwner.getText().startsWith("Lajos"));
        assertFalse(scanProgress.isVisible());
    }

    @Test
    void theScanAgainActionStartsANewScan() throws Exception {
        loadWithTask(new StubScanTask(
                () -> new PlateScanner.Result("ZZ99999", "ZZ-99-999", 0.8), null, 20));
        awaitStatus("Plate recognized, but no matching vehicle was found.");

        JavaFxTestSupport.run(() -> {
            StubScanTask second = new StubScanTask(
                    () -> new PlateScanner.Result("1abc123", "1-ABC-123", 0.9), null, 20);
            try (MockedStatic<PlateScanner> scanner = mockStatic(PlateScanner.class)) {
                scanner.when(PlateScanner::createTask).thenReturn(second);
                loaded.controller().startScan(new ActionEvent());
            }
        });

        awaitStatus("Plate recognized. Customer record found.");
        assertEquals("1-ABC-123", resultPlate.getText());
    }

    @Test
    void ignoresStartRequestsWhileAScanIsRunning() throws Exception {
        JavaFxTestSupport.run(() -> {
            PlateScanner.ScanTask running = mock(PlateScanner.ScanTask.class);
            when(running.isRunning()).thenReturn(true);
            setScanTask(running);

            try (MockedStatic<PlateScanner> scanner = mockStatic(PlateScanner.class)) {
                loaded.controller().startScan();
                scanner.verify(PlateScanner::createTask, never());
            }

            setScanTask(null);
        });
    }

    @Test
    void mapsScannerFailuresToReadableMessages() throws Exception {
        loadWithTask(new StubScanTask(null, new RuntimeException("Lens blocked."), 20));
        awaitStatus("Lens blocked.");
        assertTrue(scanAgainButton.isVisible());

        loadWithTask(new StubScanTask(null, new RuntimeException((String) null), 20));
        awaitStatus(DEFAULT_FAILURE);

        loadWithTask(new StubScanTask(null, new RuntimeException("   "), 20));
        awaitStatus(DEFAULT_FAILURE);
    }

    @Test
    void cancelsARunningAutoStartedScan() throws Exception {
        loadWithTask(new StubScanTask(null, null, 10_000));

        JavaFxTestSupport.run(() -> loaded.controller().cancelScan(new ActionEvent()));

        awaitStatus("Scan stopped.");
        assertTrue(scanAgainButton.isVisible());
    }

    @Test
    void readsTheAutoStartSetting() {
        String previous = System.getProperty("plate.recog.autostart");
        try {
            System.setProperty("plate.recog.autostart", "false");
            assertFalse(ScanPlateScreenController.autoStartEnabled());
            System.setProperty("plate.recog.autostart", "FALSE");
            assertFalse(ScanPlateScreenController.autoStartEnabled());
            System.setProperty("plate.recog.autostart", "true");
            assertTrue(ScanPlateScreenController.autoStartEnabled());
            System.clearProperty("plate.recog.autostart");
            assertTrue(ScanPlateScreenController.autoStartEnabled());
        } finally {
            if (previous == null) {
                System.clearProperty("plate.recog.autostart");
            } else {
                System.setProperty("plate.recog.autostart", previous);
            }
        }
    }

    private void loadWithTask(PlateScanner.ScanTask task) {
        String previous = System.getProperty("plate.recog.autostart");
        loaded = JavaFxTestSupport.call(() -> {
            try (MockedStatic<PlateScanner> scanner = mockStatic(PlateScanner.class)) {
                scanner.when(PlateScanner::createTask).thenReturn(task);
                System.setProperty("plate.recog.autostart", "true");
                return FxTestSupport.load("ScanPlateScreen");
            } finally {
                restoreAutoStart(previous);
            }
        });
        bindFields();
    }

    private void awaitStatus(String expected) throws Exception {
        long deadline = System.nanoTime() + 5_000_000_000L;
        while (System.nanoTime() < deadline) {
            if (expected.equals(JavaFxTestSupport.call(status::getText))) {
                return;
            }
            Thread.sleep(25);
        }
        assertEquals(expected, JavaFxTestSupport.call(status::getText));
    }

    private void setScanTask(PlateScanner.ScanTask task) {
        try {
            Field field = ScanPlateScreenController.class.getDeclaredField("scanTask");
            field.setAccessible(true);
            field.set(loaded.controller(), task);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private void bindFields() {
        status = label("#scanStatus");
        resultCard = (VBox) loaded.root().lookup("#resultCard");
        resultPlate = label("#resultPlate");
        resultConfidence = label("#resultConfidence");
        resultOwner = label("#resultOwner");
        resultVehicle = label("#resultVehicle");
        openCustomerButton = (Button) loaded.root().lookup("#openCustomerButton");
        scanAgainButton = (Button) loaded.root().lookup("#scanAgainButton");
        scanProgress = (ProgressIndicator) loaded.root().lookup("#scanProgress");
    }

    private Label label(String selector) {
        return (Label) loaded.root().lookup(selector);
    }

    private static void restoreAutoStart(String previous) {
        if (previous == null) {
            System.clearProperty("plate.recog.autostart");
        } else {
            System.setProperty("plate.recog.autostart", previous);
        }
    }

    private static final class StubScanTask extends PlateScanner.ScanTask {

        private final Supplier<PlateScanner.Result> result;
        private final RuntimeException failure;
        private final long delayMillis;

        private StubScanTask(Supplier<PlateScanner.Result> result,
                             RuntimeException failure,
                             long delayMillis) {
            this.result = result;
            this.failure = failure;
            this.delayMillis = delayMillis;
        }

        @Override
        protected PlateScanner.Result call() throws Exception {
            if (delayMillis > 0) {
                Thread.sleep(delayMillis);
            }
            if (failure != null) {
                throw failure;
            }
            return result.get();
        }
    }
}
