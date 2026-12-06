package schoolProject.Knicks.Controllers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TimeZone;
import java.util.function.Consumer;

import javafx.event.ActionEvent;
import javafx.geometry.Pos;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Dialog;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.ToggleButton;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.stage.Window;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedConstruction;
import org.mockito.MockedStatic;
import schoolProject.Knicks.JavaFX;
import schoolProject.Knicks.UiDialogs;
import schoolProject.Knicks.Models.Car;
import schoolProject.Knicks.Models.Customer;
import schoolProject.Knicks.Models.ParkingFloor;
import schoolProject.Knicks.Models.ParkingSpot;
import schoolProject.Knicks.Models.ParkingSpotRepo;
import schoolProject.Knicks.Models.Reservation;
import schoolProject.Knicks.Models.ReservationRepo;
import schoolProject.Knicks.support.AbstractParkifyTest;
import schoolProject.Knicks.support.FxTestSupport;
import schoolProject.Knicks.support.JavaFxTestSupport;

class ParkingLotScreenControllerTest extends AbstractParkifyTest {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

    private FxTestSupport.Loaded<ParkingLotScreenController> loaded;
    private Stage stage;
    private final List<DialogRecord> dialogs = new ArrayList<>();

    @BeforeEach
    void seedAndLoadScreen() throws Exception {
        seedApplicationData();
        loaded = FxTestSupport.load("ParkingLotScreen");
    }

    @AfterEach
    void removeScene() {
        FxTestSupport.close(stage);
        FxTestSupport.clearScene();
    }

    @Test
    void initializesFloorsAndRendersTheFirstFloor() {
        JavaFxTestSupport.run(() -> {
            assertEquals(4, floorTabs().getChildren().size());
            assertEquals("Basement", title().getText());
            assertEquals("Compact and standard parking", subtitle().getText());
            assertTrue(stats().getText().startsWith("9 of 10 free"));
            assertTrue(priceNote().getText().startsWith("From \u20ac2.50"));
            assertEquals(11, floorMap().getChildren().size());
        });
    }

    @Test
    void selectingAFloorRendersTakenAndFreeTiles() {
        JavaFxTestSupport.run(() -> {
            selectFloor("Ground");
            assertEquals("Ground", title().getText());
            assertTrue(stats().getText().contains("free now"));

            Button taken = tile("G-01");
            assertEquals("G-01, Accessible, in use", taken.getAccessibleText());
            assertTrue(taken.getStyleClass().contains("spot-taken"));

            Button closed = tile("G-16");
            assertEquals("G-16, Standard, closed", closed.getAccessibleText());
            assertTrue(closed.getStyleClass().contains("spot-closed"));

            Button free = tile("G-02");
            assertTrue(free.getAccessibleText().endsWith(", free"));
            assertTrue(free.getStyleClass().contains("spot-free"));
        });
    }

    @Test
    void closedSpotsExplainTheirState() {
        JavaFxTestSupport.run(() -> {
            try (MockedStatic<UiDialogs> ui = mockStatic(UiDialogs.class)) {
                selectFloor("Basement");
                tile("B-05").fire();
                ui.verify(() -> UiDialogs.info(any(), eq("Spot B-05"),
                        eq("This spot is closed for maintenance.")));
            }
        });
    }

    @Test
    void inUseSpotsOpenTheBookingDialogAndCanBeReservedLater() {
        long before = reservationRepo.count();

        clickTile("G-01", controls -> {
            assertEquals(1, dialogs.size());
            assertTrue(isBookingPane(controls.pane()));

            LocalDate tomorrow = LocalDate.now().plusDays(1);
            controls.startDate().setValue(tomorrow);
            controls.startTime().setValue("10:00");
            controls.endDate().setValue(tomorrow);
            controls.endTime().setValue("12:00");
            controls.reserve().fire();
        }, ui -> ui.verify(() -> UiDialogs.info(any(), eq("Spot G-01 reserved"),
                contains("Estimated total:"))));

        assertEquals(before + 1, reservationRepo.count());
    }

    @Test
    void bookingRequiresASignedInCustomerAndACar() {
        JavaFxTestSupport.run(() -> {
            try (MockedStatic<UiDialogs> ui = mockStatic(UiDialogs.class)) {
                h2db.getCurrentUser().setCustomer(null);
                selectFloor("Basement");
                tile("B-01").fire();
                ui.verify(() -> UiDialogs.info(any(), eq("No customer"),
                        eq("No signed-in customer is available.")));

                Customer customer = customerRepo.save(Customer.builder().name("No Cars").build());
                h2db.getCurrentUser().setCustomer(customer);
                tile("B-01").fire();
                ui.verify(() -> UiDialogs.info(any(), eq("No car yet"),
                        eq("Add a car in My Cars before reserving a spot.")));
            }
        });
    }

    @Test
    void booksASpotAndExercisesEveryDialogValidationPath() {
        clickTile("B-01", controls -> {
            DialogPane pane = controls.pane();
            assertEquals(3, pane.getButtonTypes().size());
            assertFalse(pane.getStyleClass().isEmpty());

            assertEquals(2, controls.carPicker().getItems().size());
            Car demoCar = controls.carPicker().getItems().stream()
                    .filter(car -> "1-ABC-123".equals(car.getLicensePlate()))
                    .findFirst()
                    .orElseThrow();
            assertEquals("1-ABC-123 \u00b7 Volkswagen Golf",
                    controls.carPicker().getConverter().toString(demoCar));
            assertEquals("P-1", controls.carPicker().getConverter().toString(
                    Car.builder().licensePlate("P-1").build()));
            assertNull(controls.carPicker().getConverter().fromString("anything"));
            assertEquals("", controls.carPicker().getConverter().toString(null));

            assertNotNull(controls.startDate().getValue());
            assertNotNull(controls.startTime().getValue());
            assertFalse(controls.total().getText().equals("\u2014"));

            controls.startDate().setValue(null);
            assertEquals("\u2014", controls.total().getText());
            controls.startDate().setValue(LocalDate.now().plusDays(1));

            controls.startTime().setValue(null);
            assertEquals("\u2014", controls.total().getText());
            controls.startTime().setValue("10:00");

            controls.endDate().setValue(null);
            assertEquals("\u2014", controls.total().getText());
            controls.endDate().setValue(LocalDate.now().plusDays(1));

            controls.endTime().setValue(null);
            assertEquals("\u2014", controls.total().getText());
            controls.endTime().setValue("12:00");

            controls.carPicker().setValue(null);
            controls.reserve().fire();
            controls.carPicker().getSelectionModel().selectFirst();

            controls.startDate().setValue(null);
            controls.reserve().fire();
            controls.startDate().setValue(LocalDate.now().plusDays(1));

            controls.endDate().setValue(controls.startDate().getValue());
            controls.endTime().setValue(controls.startTime().getValue());
            controls.reserve().fire();
            controls.endDate().setValue(LocalDate.now().plusDays(1));
            controls.endTime().setValue("12:00");

            controls.startDate().setValue(LocalDate.now().minusDays(1));
            controls.startTime().setValue("06:00");
            controls.reserve().fire();
            controls.startDate().setValue(LocalDate.now().plusDays(1));
            controls.startTime().setValue("10:00");

            Customer customer = h2db.getCurrentUser().getCustomer();
            Car car = carRepo.findByCustomerId(customer.getId()).get(0);
            LocalDate tomorrow = LocalDate.now().plusDays(1);
            reservationRepo.save(Reservation.builder()
                    .customer(customer)
                    .car(car)
                    .spot(spotRepo.findByCode("B-01").orElseThrow())
                    .arrivalTime(tomorrow.atTime(10, 0))
                    .departureTime(tomorrow.atTime(12, 0))
                    .cost(new BigDecimal("5.00"))
                    .build());
            controls.startDate().setValue(tomorrow);
            controls.startTime().setValue("11:00");
            controls.endDate().setValue(tomorrow);
            controls.endTime().setValue("13:00");
            controls.reserve().fire();

            reservationRepo.deleteAllInBatch();
            controls.startTime().setValue("14:00");
            controls.endTime().setValue("16:00");
            controls.reserve().fire();

            controls.reservations().fire();
        }, ui -> {
            ui.verify(() -> UiDialogs.info(any(), eq("Pick a car"),
                    eq("Choose which car you are parking.")));
            ui.verify(() -> UiDialogs.info(any(), eq("Pick a time"),
                    eq("Choose a start and end date and time.")));
            ui.verify(() -> UiDialogs.info(any(), eq("Check the times"),
                    eq("The end date and time must be after the start.")));
            ui.verify(() -> UiDialogs.info(any(), eq("Time already passed"),
                    eq("Choose a start time in the future.")));
            ui.verify(() -> UiDialogs.info(any(), eq("Cannot reserve this spot"),
                    eq("That spot is already reserved for part of that time.")));
            ui.verify(() -> UiDialogs.info(any(), eq("Spot B-01 reserved"),
                    contains("Estimated total: \u20ac5.00")));
        });

        assertEquals(1, reservationRepo.count());
        assertEquals(2, dialogs.size());
        DialogRecord reservations = dialogs.stream()
                .filter(record -> !isBookingPane(record.pane()))
                .findFirst()
                .orElseThrow();
        assertTrue(reservations.dialog().getDialogPane().getButtonTypes().contains(ButtonType.CLOSE));
        VBox content = (VBox) reservations.pane().getContent();
        TableView<?> table = (TableView<?>) content.getChildren().get(1);
        assertEquals(3, table.getColumns().size());
        assertEquals(1, table.getItems().size());
    }

    @Test
    void bookingRequiresAnEndDateTime() {
        clickTile("B-01", controls -> {
            controls.startDate().setValue(LocalDate.now().plusDays(1));
            controls.startTime().setValue("10:00");
            controls.endDate().setValue(null);
            controls.reserve().fire();
        }, ui -> ui.verify(() -> UiDialogs.info(any(), eq("Pick a time"),
                eq("Choose a start and end date and time."))));
    }

    @Test
    void defaultBookingWindowMovesToSixAmWhenTheSuggestionIsBeforeOpening() {
        TimeZone original = TimeZone.getDefault();
        try {
            int offset = 5 - (LocalTime.now(ZoneOffset.UTC).getHour() + 1);
            while (offset > 18) {
                offset -= 24;
            }
            while (offset < -18) {
                offset += 24;
            }
            TimeZone.setDefault(TimeZone.getTimeZone(ZoneOffset.ofHours(offset)));

            clickTile("B-01", controls -> {
                assertEquals(LocalDate.now().plusDays(1), controls.startDate().getValue());
                assertEquals("06:00", controls.startTime().getValue());
                assertEquals(LocalDate.now().plusDays(1), controls.endDate().getValue());
                assertEquals("08:00", controls.endTime().getValue());
            }, null);
        } finally {
            TimeZone.setDefault(original);
        }
    }

    @Test
    void defaultBookingWindowKeepsAnInsideHoursSuggestion() {
        TimeZone original = TimeZone.getDefault();
        try {
            int offset = 10 - LocalTime.now(ZoneOffset.UTC).getHour();
            while (offset > 18) {
                offset -= 24;
            }
            while (offset < -18) {
                offset += 24;
            }
            TimeZone.setDefault(TimeZone.getTimeZone(ZoneOffset.ofHours(offset)));

            LocalDate today = LocalDate.now();
            clickTile("B-01", controls -> {
                assertEquals(today, controls.startDate().getValue());
                assertEquals("11:00", controls.startTime().getValue());
                assertEquals(today, controls.endDate().getValue());
                assertEquals("13:00", controls.endTime().getValue());
            }, null);
        } finally {
            TimeZone.setDefault(original);
        }
    }

    @Test
    void defaultBookingWindowMovesToSixAmWhenTheSuggestionIsAfterHours() {
        TimeZone original = TimeZone.getDefault();
        try {
            int offset = 21 - LocalTime.now(ZoneOffset.UTC).getHour();
            while (offset > 18) {
                offset -= 24;
            }
            while (offset < -18) {
                offset += 24;
            }
            TimeZone.setDefault(TimeZone.getTimeZone(ZoneOffset.ofHours(offset)));

            clickTile("B-01", controls -> {
                assertEquals(LocalDate.now().plusDays(1), controls.startDate().getValue());
                assertEquals("06:00", controls.startTime().getValue());
                assertEquals(LocalDate.now().plusDays(1), controls.endDate().getValue());
                assertEquals("08:00", controls.endTime().getValue());
            }, null);
        } finally {
            TimeZone.setDefault(original);
        }
    }

    @Test
    void bookingDialogTakesTheWindowAsOwnerWhenTheScreenIsShown() {
        stage = FxTestSupport.show(loaded.root());

        clickTile("B-01", controls -> {
        }, null);

        assertEquals(1, dialogs.size());
        verify(dialogs.get(0).dialog()).initOwner(stage);
    }

    @Test
    void emptyFloorsAreHandledAndFloorTabsSwitchTheView() {
        floorRepo.save(ParkingFloor.builder()
                .level(-2)
                .name("Overflow")
                .description("No spots at all")
                .build());
        loaded = FxTestSupport.load("ParkingLotScreen");

        JavaFxTestSupport.run(() -> {
            assertEquals("Overflow", title().getText());
            assertEquals("No spots at all", subtitle().getText());
            assertEquals("0 of 0 free now", stats().getText());
            assertEquals("From \u20ac0.00/hour", priceNote().getText());
            assertTrue(floorMap().getChildren().isEmpty());

            selectFloor("Basement");
            assertEquals(11, floorMap().getChildren().size());

            setField("selectedFloor", null);
            invoke("renderFloor", new Class[]{});
            assertEquals(11, floorMap().getChildren().size());
        });
    }

    @Test
    void anEmptyLotSkipsFloorSelection() {
        transactionRepo.deleteAllInBatch();
        reservationRepo.deleteAllInBatch();
        spotRepo.deleteAllInBatch();
        floorRepo.deleteAllInBatch();
        loaded = FxTestSupport.load("ParkingLotScreen");

        JavaFxTestSupport.run(() -> {
            assertTrue(floorTabs().getChildren().isEmpty());
            assertEquals("Parking lot", title().getText());
            assertTrue(floorMap().getChildren().isEmpty());
        });
    }

    @Test
    void selectingAFloorWithoutATabStillRendersIt() {
        JavaFxTestSupport.run(() -> {
            ParkingFloor extra = ParkingFloor.builder()
                    .level(9)
                    .name("Extra")
                    .description("No tab for this one")
                    .build();

            invoke("selectFloor", new Class[]{ParkingFloor.class}, extra);

            assertEquals("Extra", title().getText());
            assertEquals("No tab for this one", subtitle().getText());
        });
    }

    @Test
    void floorsWithoutTabsAreSkippedWhenUpdatingLabels() {
        JavaFxTestSupport.run(() -> {
            Map<Long, ToggleButton> buttons = floorButtons();
            buttons.clear();

            invoke("updateFloorTabs", new Class[]{});

            assertTrue(buttons.isEmpty());
        });
    }

    @Test
    void activeReservationsWithoutASpotAreIgnored() {
        JavaFxTestSupport.run(() -> {
            try (MockedStatic<JavaFX> fx = mockStatic(JavaFX.class)) {
                ReservationRepo reservations = mock(ReservationRepo.class);
                ParkingSpotRepo spots = mock(ParkingSpotRepo.class);
                when(reservations.findActiveAt(any())).thenReturn(List.of(
                        Reservation.builder().spot(null).build()));
                when(spots.findByFloorIdOrderByCodeAsc(org.mockito.ArgumentMatchers.anyLong()))
                        .thenReturn(List.of());

                fx.when(() -> JavaFX.getBean(ReservationRepo.class)).thenReturn(reservations);
                fx.when(() -> JavaFX.getBean(ParkingSpotRepo.class)).thenReturn(spots);

                invoke("refreshAvailability", new Class[]{});

                assertTrue(activeBySpot().isEmpty());
            }
        });
    }

    @Test
    void formRowsAcceptNodesThatAreNotRegions() {
        JavaFxTestSupport.run(() -> {
            GridPane form = new GridPane();

            invoke("addFormRow", new Class[]{GridPane.class, int.class, String.class, Node.class},
                    form, 0, "Extra", new Group());

            assertEquals(2, form.getChildren().size());
        });
    }

    @Test
    void reservationsDialogShowsUpcomingAndActiveRows() {
        Customer customer = h2db.getCurrentUser().getCustomer();
        Car car = carRepo.findByCustomerId(customer.getId()).get(0);
        ParkingSpot spot = spotRepo.findByCode("B-01").orElseThrow();
        LocalDateTime now = LocalDateTime.now();
        Reservation active = reservationRepo.save(Reservation.builder()
                .customer(customer)
                .car(car)
                .spot(spot)
                .arrivalTime(now.minusHours(1))
                .departureTime(now.plusHours(1))
                .cost(new BigDecimal("5.00"))
                .build());
        Reservation upcoming = reservationRepo.save(Reservation.builder()
                .customer(customer)
                .car(car)
                .spot(spot)
                .arrivalTime(now.plusHours(2))
                .departureTime(now.plusHours(3))
                .cost(new BigDecimal("2.50"))
                .build());

        JavaFxTestSupport.run(() -> {
            dialogs.clear();
            try (MockedConstruction<Dialog> construction = mockConstruction(Dialog.class,
                    (dialog, context) -> {
                        DialogPane pane = new DialogPane();
                        dialogs.add(new DialogRecord(dialog, pane));
                        when(dialog.getDialogPane()).thenReturn(pane);
                    })) {
                Window owner = mock(Window.class);
                Dialog<Void> dialog = (Dialog<Void>) invoke("createSpotReservationsDialog",
                        new Class[]{ParkingSpot.class, Window.class}, spot, owner);

                verify(dialog).initOwner(owner);
                assertEquals(1, construction.constructed().size());
                assertEquals(1, dialogs.size());

                DialogPane pane = dialogs.get(0).pane();
                VBox content = (VBox) pane.getContent();
                TableView<Reservation> table = (TableView<Reservation>) content.getChildren().get(1);
                assertEquals(2, table.getItems().size());

                TableColumn<Reservation, String> status =
                        (TableColumn<Reservation, String>) table.getColumns().get(2);
                assertEquals("In use", statusValue(status, active));
                assertEquals("Upcoming", statusValue(status, upcoming));

                TableColumn<Reservation, LocalDateTime> arrival =
                        (TableColumn<Reservation, LocalDateTime>) table.getColumns().get(0);
                assertEquals(active.getArrivalTime(), arrival.getCellValueFactory()
                        .call(new TableColumn.CellDataFeatures<>(null, arrival, active)).getValue());
                TableCell<Reservation, LocalDateTime> cell = arrival.getCellFactory().call(arrival);
                setItem(cell, LocalDateTime.of(2026, 12, 3, 14, 5), false);
                assertEquals("Dec 3, 14:05", cell.getText());
                setItem(cell, null, true);
                assertNull(cell.getText());
                setItem(cell, null, false);
                assertNull(cell.getText());
                setItem(cell, LocalDateTime.of(2026, 12, 3, 14, 5), true);
                assertNull(cell.getText());

                TableColumn<Reservation, LocalDateTime> departure =
                        (TableColumn<Reservation, LocalDateTime>) table.getColumns().get(1);
                assertEquals(upcoming.getDepartureTime(), departure.getCellValueFactory()
                        .call(new TableColumn.CellDataFeatures<>(null, departure, upcoming))
                        .getValue());
                TableCell<Reservation, LocalDateTime> departureCell =
                        departure.getCellFactory().call(departure);
                setItem(departureCell, LocalDateTime.of(2026, 12, 3, 16, 30), false);
                assertEquals("Dec 3, 16:30", departureCell.getText());
            }
        });
    }

    @Test
    void estimateTotalRejectsAMissingRate() {
        JavaFxTestSupport.run(() -> {
            ParkingSpot noRate = ParkingSpot.builder().hourlyRate(null).build();
            LocalDate day = LocalDate.now().plusDays(1);

            assertNull(invoke("estimateTotal",
                    new Class[]{ParkingSpot.class, LocalDate.class, String.class,
                            LocalDate.class, String.class},
                    noRate, day, "10:00", day, "12:00"));

            ParkingSpot spot = spotRepo.findByCode("B-01").orElseThrow();
            assertEquals(new BigDecimal("5.00"), invoke("estimateTotal",
                    new Class[]{ParkingSpot.class, LocalDate.class, String.class,
                            LocalDate.class, String.class},
                    spot, day, "10:00", day, "12:00"));
        });
    }

    @Test
    void reservationsButtonUsesItsWindowAndOpensTheSpotList() {
        clickTile("B-01", controls -> {
            new Scene(controls.pane());
            controls.reservations().fire();
        }, null);

        assertEquals(2, dialogs.size());
        DialogRecord reservations = dialogs.stream()
                .filter(record -> !isBookingPane(record.pane()))
                .findFirst()
                .orElseThrow();
        assertTrue(reservations.pane().getButtonTypes().contains(ButtonType.CLOSE));
    }

    @Test
    void infoAlertsUseTheWindowWhenTheScreenIsShown() {
        stage = FxTestSupport.show(loaded.root());

        JavaFxTestSupport.run(() -> {
            try (MockedStatic<UiDialogs> ui = mockStatic(UiDialogs.class)) {
                selectFloor("Basement");
                tile("B-05").fire();

                ui.verify(() -> UiDialogs.info(eq(stage), eq("Spot B-05"),
                        eq("This spot is closed for maintenance.")));
            }
        });
    }

    @Test
    void backLinkReturnsToTheHomeScreen() {
        Scene scene = FxTestSupport.installScene();

        JavaFxTestSupport.run(() -> {
            try {
                loaded.controller().switchToHomeScreen(new ActionEvent());
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
            assertTrue(scene.getRoot().getStyleClass().contains("screen"));
        });
    }

    private void clickTile(String code, Consumer<BookingControls> scenario,
                           Consumer<MockedStatic<UiDialogs>> verifier) {
        JavaFxTestSupport.run(() -> {
            selectSpotFloor(code);
            dialogs.clear();
            try (MockedStatic<UiDialogs> ui = mockStatic(UiDialogs.class);
                 MockedConstruction<Dialog> construction = mockConstruction(Dialog.class,
                         (dialog, context) -> {
                             DialogPane pane = new DialogPane();
                             dialogs.add(new DialogRecord(dialog, pane));
                             when(dialog.getDialogPane()).thenReturn(pane);
                             doAnswer(invocation -> {
                                 if (scenario != null && isBookingPane(pane)) {
                                     scenario.accept(controls(pane));
                                 }
                                 return null;
                             }).when(dialog).showAndWait();
                         })) {
                tile(code).fire();
                if (verifier != null) {
                    verifier.accept(ui);
                }
            }
        });
    }

    private BookingControls controls(DialogPane pane) {
        VBox content = (VBox) pane.getContent();
        GridPane form = (GridPane) content.getChildren().get(0);

        @SuppressWarnings("unchecked")
        ComboBox<Car> carPicker = (ComboBox<Car>) nodeAt(form, 2, 1);
        HBox startRow = (HBox) nodeAt(form, 3, 1);
        HBox endRow = (HBox) nodeAt(form, 4, 1);

        @SuppressWarnings("unchecked")
        ComboBox<String> startTime = (ComboBox<String>) startRow.getChildren().get(1);
        @SuppressWarnings("unchecked")
        ComboBox<String> endTime = (ComboBox<String>) endRow.getChildren().get(1);

        return new BookingControls(
                pane,
                carPicker,
                (DatePicker) startRow.getChildren().get(0),
                startTime,
                (DatePicker) endRow.getChildren().get(0),
                endTime,
                (Label) nodeAt(form, 5, 1),
                button(pane, "Reserve"),
                button(pane, "Reservations"));
    }

    private static Node nodeAt(GridPane grid, int row, int column) {
        for (Node node : grid.getChildren()) {
            int nodeRow = gridRow(node);
            int nodeColumn = gridColumn(node);
            if (nodeRow == row && nodeColumn == column) {
                return node;
            }
        }
        throw new IllegalArgumentException("No node at " + row + "," + column);
    }

    private static int gridRow(Node node) {
        Integer value = GridPane.getRowIndex(node);
        return value == null ? 0 : value;
    }

    private static int gridColumn(Node node) {
        Integer value = GridPane.getColumnIndex(node);
        return value == null ? 0 : value;
    }

    private static Button button(DialogPane pane, String text) {
        for (ButtonType type : pane.getButtonTypes()) {
            if (text.equals(type.getText())) {
                return (Button) pane.lookupButton(type);
            }
        }
        throw new IllegalArgumentException("No button " + text);
    }

    private static boolean isBookingPane(DialogPane pane) {
        return pane.getButtonTypes().stream()
                .anyMatch(type -> "Reserve".equals(type.getText()));
    }

    private static String statusValue(TableColumn<Reservation, String> column,
                                      Reservation reservation) {
        return column.getCellValueFactory()
                .call(new TableColumn.CellDataFeatures<>(null, column, reservation))
                .getValue();
    }

    private static void setItem(TableCell<Reservation, LocalDateTime> cell,
                                LocalDateTime value, boolean empty) {
        try {
            Method method = cell.getClass().getDeclaredMethod(
                    "updateItem", LocalDateTime.class, boolean.class);
            method.setAccessible(true);
            method.invoke(cell, value, empty);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private void selectSpotFloor(String code) {
        ParkingSpot spot = spotRepo.findByCode(code).orElseThrow();
        selectFloor(spot.getFloor().getName());
    }

    private void selectFloor(String name) {
        for (Node node : floorTabs().getChildren()) {
            if (node instanceof ToggleButton tab && tab.getText().startsWith(name)) {
                tab.fire();
                return;
            }
        }
        throw new IllegalArgumentException("No floor tab " + name);
    }

    private Button tile(String code) {
        for (Node node : floorMap().getChildren()) {
            if (node instanceof Button button && button.getAccessibleText() != null
                    && button.getAccessibleText().startsWith(code + ",")) {
                return button;
            }
        }
        throw new IllegalArgumentException("No tile " + code);
    }

    private HBox floorTabs() {
        return (HBox) loaded.root().lookup("#floorTabs");
    }

    private GridPane floorMap() {
        return (GridPane) loaded.root().lookup("#floorMap");
    }

    private Label title() {
        return (Label) loaded.root().lookup("#floorTitle");
    }

    private Label subtitle() {
        return (Label) loaded.root().lookup("#floorSubtitle");
    }

    private Label stats() {
        return (Label) loaded.root().lookup("#floorStats");
    }

    private Label priceNote() {
        return (Label) loaded.root().lookup("#priceNote");
    }

    @SuppressWarnings("unchecked")
    private Map<Long, ToggleButton> floorButtons() {
        return (Map<Long, ToggleButton>) field("floorButtons");
    }

    @SuppressWarnings("unchecked")
    private Map<Long, Reservation> activeBySpot() {
        return (Map<Long, Reservation>) field("activeBySpot");
    }

    private Object field(String name) {
        try {
            Field field = ParkingLotScreenController.class.getDeclaredField(name);
            field.setAccessible(true);
            return field.get(loaded.controller());
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private void setField(String name, Object value) {
        try {
            Field field = ParkingLotScreenController.class.getDeclaredField(name);
            field.setAccessible(true);
            field.set(loaded.controller(), value);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private Object invoke(String name, Class<?>[] parameterTypes, Object... arguments) {
        try {
            Method method = ParkingLotScreenController.class.getDeclaredMethod(name, parameterTypes);
            method.setAccessible(true);
            return method.invoke(loaded.controller(), arguments);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private record DialogRecord(Dialog<?> dialog, DialogPane pane) {
    }

    private record BookingControls(DialogPane pane, ComboBox<Car> carPicker,
                                   DatePicker startDate, ComboBox<String> startTime,
                                   DatePicker endDate, ComboBox<String> endTime,
                                   Label total, Button reserve, Button reservations) {
    }
}
