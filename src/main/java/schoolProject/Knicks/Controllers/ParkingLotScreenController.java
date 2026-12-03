package schoolProject.Knicks.Controllers;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.RowConstraints;
import javafx.scene.layout.VBox;
import javafx.stage.Window;
import javafx.util.StringConverter;
import schoolProject.Knicks.JavaFX;
import schoolProject.Knicks.UiDialogs;
import schoolProject.Knicks.Models.PriceFormat;
import schoolProject.Knicks.Models.Car;
import schoolProject.Knicks.Models.CarRepo;
import schoolProject.Knicks.Models.CurrentUser;
import schoolProject.Knicks.Models.Customer;
import schoolProject.Knicks.Models.ParkingFloor;
import schoolProject.Knicks.Models.ParkingFloorRepo;
import schoolProject.Knicks.Models.ParkingSpot;
import schoolProject.Knicks.Models.ParkingSpotRepo;
import schoolProject.Knicks.Models.Reservation;
import schoolProject.Knicks.Models.ReservationManager;
import schoolProject.Knicks.Models.ReservationRepo;

public class ParkingLotScreenController {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("MMM d");

    @FXML private Label floorTitle;
    @FXML private Label floorSubtitle;
    @FXML private Label floorStats;
    @FXML private Label priceNote;
    @FXML private HBox floorTabs;
    @FXML private GridPane floorMap;

    private final ToggleGroup floorGroup = new ToggleGroup();
    private final Map<Long, ToggleButton> floorButtons = new HashMap<>();
    private final Map<Long, Reservation> activeBySpot = new HashMap<>();
    private List<ParkingFloor> floors;
    private ParkingFloor selectedFloor;

    @FXML
    public void initialize() {
        floors = JavaFX.getBean(ParkingFloorRepo.class).findAllByOrderByLevelAsc();
        buildFloorTabs();
        if (!floors.isEmpty()) {
            selectFloor(floors.get(0));
        }
    }

    private void buildFloorTabs() {
        for (ParkingFloor floor : floors) {
            ToggleButton tab = new ToggleButton();
            tab.getStyleClass().add("floor-tab");
            tab.getStyleClass().add(levelStyle(floor));
            tab.setToggleGroup(floorGroup);
            tab.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(tab, Priority.ALWAYS);
            tab.setOnAction(event -> selectFloor(floor));
            floorTabs.getChildren().add(tab);
            floorButtons.put(floor.getId(), tab);
        }
    }

    private String levelStyle(ParkingFloor floor) {
        return switch (floor.getLevel()) {
            case -1 -> "level-basement";
            case 0 -> "level-ground";
            case 1 -> "level-one";
            default -> "level-rooftop";
        };
    }

    private void selectFloor(ParkingFloor floor) {
        selectedFloor = floor;
        ToggleButton tab = floorButtons.get(floor.getId());
        if (tab != null) {
            tab.setSelected(true);
        }
        refreshAvailability();
        renderFloor();
    }

    private void refreshAvailability() {
        List<Reservation> active = JavaFX.getBean(ReservationRepo.class)
                .findActiveAt(LocalDateTime.now());
        activeBySpot.clear();
        for (Reservation reservation : active) {
            if (reservation.getSpot() != null) {
                activeBySpot.put(reservation.getSpot().getId(), reservation);
            }
        }
        updateFloorTabs();
    }

    private void updateFloorTabs() {
        ParkingSpotRepo spotRepo = JavaFX.getBean(ParkingSpotRepo.class);
        for (ParkingFloor floor : floors) {
            List<ParkingSpot> spots = spotRepo.findByFloorIdOrderByCodeAsc(floor.getId());
            ToggleButton tab = floorButtons.get(floor.getId());
            if (tab != null) {
                tab.setText(floor.getName() + "  \u00b7  " + countFree(spots) + " free");
            }
        }
    }

    private long countFree(List<ParkingSpot> spots) {
        return spots.stream()
                .filter(ParkingSpot::isAvailable)
                .filter(spot -> !activeBySpot.containsKey(spot.getId()))
                .count();
    }

    private void renderFloor() {
        if (selectedFloor == null) {
            return;
        }

        ParkingSpotRepo spotRepo = JavaFX.getBean(ParkingSpotRepo.class);
        List<ParkingSpot> spots = spotRepo.findByFloorIdOrderByCodeAsc(selectedFloor.getId());

        floorTitle.setText(selectedFloor.getName());
        floorSubtitle.setText(selectedFloor.getDescription());
        floorStats.setText(countFree(spots) + " of " + spots.size() + " free now");

        BigDecimal lowestRate = spots.stream()
                .map(ParkingSpot::getHourlyRate)
                .min(BigDecimal::compareTo)
                .orElse(BigDecimal.ZERO);
        priceNote.setText("From " + PriceFormat.euro(lowestRate) + "/hour");

        floorMap.getChildren().clear();
        floorMap.getColumnConstraints().clear();
        floorMap.getRowConstraints().clear();

        int leftCount = (spots.size() + 1) / 2;
        int rightCount = spots.size() - leftCount;
        int rows = (Math.max(leftCount, rightCount) + 1) / 2;
        if (rows == 0) {
            return;
        }

        for (int column = 0; column < 5; column++) {
            ColumnConstraints constraints = new ColumnConstraints();
            constraints.setPercentWidth(column == 2 ? 12 : 21);
            constraints.setHgrow(Priority.ALWAYS);
            floorMap.getColumnConstraints().add(constraints);
        }
        for (int row = 0; row < rows; row++) {
            RowConstraints constraints = new RowConstraints();
            constraints.setMinHeight(72);
            constraints.setVgrow(Priority.ALWAYS);
            floorMap.getRowConstraints().add(constraints);
        }

        for (int index = 0; index < spots.size(); index++) {
            boolean left = index < leftCount;
            int sideIndex = left ? index : index - leftCount;
            int row = sideIndex / 2;
            int column = left ? sideIndex % 2 : sideIndex % 2 + 3;
            floorMap.add(createSpotTile(spots.get(index)), column, row);
        }

        VBox aisle = new VBox();
        aisle.getStyleClass().add("drive-aisle");
        aisle.setAlignment(Pos.CENTER);
        Label aisleLabel = new Label("AISLE");
        aisleLabel.getStyleClass().add("drive-aisle-label");
        aisleLabel.setRotate(-90);
        aisle.getChildren().add(aisleLabel);
        floorMap.add(aisle, 2, 0, 1, rows);
    }

    private Button createSpotTile(ParkingSpot spot) {
        boolean inUse = activeBySpot.containsKey(spot.getId());
        boolean closed = !spot.isAvailable();

        Label code = new Label(spot.getCode());
        code.getStyleClass().add("spot-code");

        Label detail = new Label(spot.getType().getLabel() + " \u00b7 "
                + PriceFormat.euro(spot.getHourlyRate()) + "/h");
        detail.getStyleClass().add("spot-type");

        Label status = new Label(closed ? "CLOSED" : inUse ? "IN USE" : "FREE");
        status.getStyleClass().add("spot-status");
        status.getStyleClass().add(closed ? "status-closed" : inUse ? "status-taken" : "status-free");
        status.setMinWidth(Region.USE_PREF_SIZE);

        Region metaSpacer = new Region();
        HBox.setHgrow(metaSpacer, Priority.ALWAYS);
        HBox meta = new HBox(4, detail, metaSpacer, status);
        meta.setAlignment(Pos.CENTER_LEFT);
        meta.setFillHeight(true);

        VBox content = new VBox(2, code, meta);
        content.setAlignment(Pos.CENTER_LEFT);
        content.setFillWidth(true);

        Button tile = new Button();
        tile.setGraphic(content);
        tile.setAlignment(Pos.CENTER_LEFT);
        tile.setMaxWidth(Double.MAX_VALUE);
        tile.setMaxHeight(Double.MAX_VALUE);
        tile.getStyleClass().add("spot-tile");
        tile.getStyleClass().add(closed ? "spot-closed" : inUse ? "spot-taken" : "spot-free");
        tile.setAccessibleText(spot.getCode() + ", " + spot.getType().getLabel() + ", "
                + (closed ? "closed" : inUse ? "in use" : "free"));
        tile.setOnAction(event -> handleSpotClick(spot, inUse));
        return tile;
    }

    private void handleSpotClick(ParkingSpot spot, boolean inUse) {
        if (!spot.isAvailable()) {
            showInfo("Spot " + spot.getCode(), "This spot is closed for maintenance.");
            return;
        }
        if (inUse) {
            Reservation reservation = activeBySpot.get(spot.getId());
            String until = "";
            if (reservation != null) {
                LocalDateTime departure = reservation.getDepartureTime();
                String when = departure.toLocalDate().equals(LocalDate.now())
                        ? TIME.format(departure)
                        : DATE.format(departure) + " " + TIME.format(departure);
                until = " until " + when;
            }
            showInfo("Spot " + spot.getCode(), "This spot is in use" + until + ".");
            return;
        }
        openBookingDialog(spot);
    }

    private void openBookingDialog(ParkingSpot spot) {
        Customer customer = JavaFX.getBean(CurrentUser.class).getCustomer();
        if (customer == null) {
            showInfo("No customer", "No signed-in customer is available.");
            return;
        }

        List<Car> cars = JavaFX.getBean(CarRepo.class).findByCustomerId(customer.getId());
        if (cars.isEmpty()) {
            showInfo("No car yet", "Add a car in My Cars before reserving a spot.");
            return;
        }

        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Reserve spot");
        dialog.setHeaderText("Reserve spot " + spot.getCode());
        if (floorMap.getScene() != null) {
            dialog.initOwner(floorMap.getScene().getWindow());
        }
        UiDialogs.style(dialog.getDialogPane());
        dialog.getDialogPane().getStyleClass().add("booking-dialog");
        dialog.getDialogPane().setPrefWidth(480);

        ButtonType reservationsType = new ButtonType("Reservations",
                ButtonBar.ButtonData.LEFT);
        ButtonType reserveType = new ButtonType("Reserve", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes()
                .addAll(reservationsType, reserveType, ButtonType.CANCEL);

        ComboBox<Car> carPicker = new ComboBox<>(FXCollections.observableArrayList(cars));
        carPicker.getSelectionModel().selectFirst();
        carPicker.setMaxWidth(Double.MAX_VALUE);
        carPicker.setConverter(new StringConverter<>() {
            @Override
            public String toString(Car car) {
                if (car == null) {
                    return "";
                }
                String details = ((car.getManufacturer() == null ? "" : car.getManufacturer())
                        + " " + (car.getModel() == null ? "" : car.getModel())).trim();
                return car.getLicensePlate() + (details.isEmpty() ? "" : " \u00b7 " + details);
            }

            @Override
            public Car fromString(String text) {
                return null;
            }
        });

        DatePicker startDate = new DatePicker();
        startDate.setMaxWidth(Double.MAX_VALUE);
        startDate.setAccessibleText("Start date");

        ComboBox<String> startTime = new ComboBox<>(FXCollections.observableArrayList(timeSlots()));
        startTime.setMaxWidth(Double.MAX_VALUE);
        startTime.setAccessibleText("Start time");

        DatePicker endDate = new DatePicker();
        endDate.setMaxWidth(Double.MAX_VALUE);
        endDate.setAccessibleText("End date");

        ComboBox<String> endTime = new ComboBox<>(FXCollections.observableArrayList(timeSlots()));
        endTime.setMaxWidth(Double.MAX_VALUE);
        endTime.setAccessibleText("End time");

        // Default to a two-hour window inside the lot's opening hours.
        LocalDateTime suggestion = LocalDateTime.now().plusHours(1)
                .withMinute(0).withSecond(0).withNano(0);
        if (suggestion.toLocalTime().isBefore(LocalTime.of(6, 0))
                || suggestion.toLocalTime().isAfter(LocalTime.of(20, 0))) {
            suggestion = suggestion.toLocalDate().plusDays(1).atTime(6, 0);
        }
        LocalDateTime suggestedEnd = suggestion.plusHours(2);
        startDate.setValue(suggestion.toLocalDate());
        startTime.setValue(String.format("%02d:00", suggestion.getHour()));
        endDate.setValue(suggestedEnd.toLocalDate());
        endTime.setValue(String.format("%02d:00", suggestedEnd.getHour()));

        Label spotValue = new Label(spot.getCode() + " \u00b7 " + spot.getFloor().getName()
                + " \u00b7 " + spot.getType().getLabel());
        spotValue.getStyleClass().add("booking-value");
        Label rateValue = new Label(PriceFormat.euro(spot.getHourlyRate()) + " / hour");
        rateValue.getStyleClass().add("booking-value");
        Label total = new Label();
        total.getStyleClass().add("total");
        Runnable updateTotal = () -> {
            BigDecimal estimate = estimateTotal(spot, startDate.getValue(), startTime.getValue(),
                    endDate.getValue(), endTime.getValue());
            total.setText(estimate == null ? "\u2014" : PriceFormat.euro(estimate));
        };
        updateTotal.run();
        startDate.valueProperty().addListener((observable, oldValue, newValue) -> updateTotal.run());
        startTime.valueProperty().addListener((observable, oldValue, newValue) -> updateTotal.run());
        endDate.valueProperty().addListener((observable, oldValue, newValue) -> updateTotal.run());
        endTime.valueProperty().addListener((observable, oldValue, newValue) -> updateTotal.run());

        GridPane form = new GridPane();
        form.getStyleClass().add("booking-form");
        form.setHgap(14);
        form.setVgap(10);
        form.setPadding(new Insets(4, 0, 4, 0));
        ColumnConstraints labelColumn = new ColumnConstraints();
        labelColumn.setMinWidth(92);
        ColumnConstraints controlColumn = new ColumnConstraints();
        controlColumn.setHgrow(Priority.ALWAYS);
        form.getColumnConstraints().addAll(labelColumn, controlColumn);

        addFormRow(form, 0, "Spot", spotValue);
        addFormRow(form, 1, "Rate", rateValue);
        addFormRow(form, 2, "Car", carPicker);
        addFormRow(form, 3, "Start", dateTimeRow(startDate, startTime));
        addFormRow(form, 4, "End", dateTimeRow(endDate, endTime));
        addFormRow(form, 5, "Estimated total", total);

        Label note = new Label("The actual rate will be calculated based on the actual time "
                + "the car spends in the lot.");
        note.getStyleClass().add("dialog-hint");
        note.setWrapText(true);

        dialog.getDialogPane().setContent(new VBox(8, form, note));

        AtomicReference<Reservation> created = new AtomicReference<>();
        Button reserveButton = (Button) dialog.getDialogPane().lookupButton(reserveType);
        reserveButton.addEventFilter(ActionEvent.ACTION, event -> {
            Car car = carPicker.getValue();
            if (car == null) {
                showInfo("Pick a car", "Choose which car you are parking.");
                event.consume();
                return;
            }
            LocalDateTime arrival = selectedDateTime(startDate.getValue(), startTime.getValue());
            LocalDateTime departure = selectedDateTime(endDate.getValue(), endTime.getValue());
            if (arrival == null || departure == null) {
                showInfo("Pick a time", "Choose a start and end date and time.");
                event.consume();
                return;
            }
            if (!departure.isAfter(arrival)) {
                showInfo("Check the times", "The end date and time must be after the start.");
                event.consume();
                return;
            }
            if (arrival.isBefore(LocalDateTime.now())) {
                showInfo("Time already passed", "Choose a start time in the future.");
                event.consume();
                return;
            }

            try {
                created.set(JavaFX.getBean(ReservationManager.class)
                        .createReservation(customer, car, spot, arrival, departure));
            } catch (IllegalArgumentException exception) {
                showInfo("Cannot reserve this spot", exception.getMessage());
                event.consume();
            }
        });

        Button reservationsButton = (Button) dialog.getDialogPane().lookupButton(reservationsType);
        reservationsButton.setTooltip(new Tooltip(
                "Current and upcoming reservations for this spot"));
        reservationsButton.addEventFilter(ActionEvent.ACTION, event -> {
            event.consume();
            Window owner = dialog.getDialogPane().getScene() == null ? null
                    : dialog.getDialogPane().getScene().getWindow();
            showSpotReservations(spot, owner);
        });

        dialog.showAndWait();
        refreshAvailability();
        renderFloor();

        if (created.get() != null) {
            Reservation reservation = created.get();
            showInfo("Spot " + spot.getCode() + " reserved",
                    DATE.format(reservation.getArrivalTime()) + ", "
                            + TIME.format(reservation.getArrivalTime()) + " \u2013 "
                            + TIME.format(reservation.getDepartureTime())
                            + "\nEstimated total: " + PriceFormat.euro(reservation.getCost()));
        }
    }

    private void showSpotReservations(ParkingSpot spot, Window owner) {
        createSpotReservationsDialog(spot, owner).showAndWait();
    }

    private Dialog<Void> createSpotReservationsDialog(ParkingSpot spot, Window owner) {
        LocalDateTime now = LocalDateTime.now();
        List<Reservation> reservations = JavaFX.getBean(ReservationRepo.class)
                .findCurrentForSpot(spot.getId(), now);

        Dialog<Void> dialog = new Dialog<>();
        dialog.setTitle("Spot reservations");
        dialog.setHeaderText("Spot " + spot.getCode() + " \u00b7 " + spot.getFloor().getName());
        if (owner != null) {
            dialog.initOwner(owner);
        }
        UiDialogs.style(dialog.getDialogPane());
        dialog.getDialogPane().getStyleClass().add("reservations-dialog");
        dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);

        TableColumn<Reservation, LocalDateTime> arrival = new TableColumn<>("ARRIVAL");
        arrival.setCellValueFactory(cell ->
                new ReadOnlyObjectWrapper<>(cell.getValue().getArrivalTime()));
        arrival.setCellFactory(column -> dateTimeCell());

        TableColumn<Reservation, LocalDateTime> departure = new TableColumn<>("DEPARTURE");
        departure.setCellValueFactory(cell ->
                new ReadOnlyObjectWrapper<>(cell.getValue().getDepartureTime()));
        departure.setCellFactory(column -> dateTimeCell());

        TableColumn<Reservation, String> status = new TableColumn<>("STATUS");
        status.setCellValueFactory(cell -> new ReadOnlyStringWrapper(
                cell.getValue().getArrivalTime().isAfter(now) ? "Upcoming" : "In use"));
        status.setPrefWidth(120);

        TableView<Reservation> table = new TableView<>();
        table.getStyleClass().add("data-table");
        table.getColumns().addAll(arrival, departure, status);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        table.setFixedCellSize(46);
        table.setPrefHeight(300);
        table.setItems(FXCollections.observableArrayList(reservations));

        Label empty = new Label("No current or upcoming reservations for this spot.");
        empty.getStyleClass().add("empty-state");
        empty.setWrapText(true);
        table.setPlaceholder(empty);

        Label caption = new Label(
                "Current and upcoming bookings for this spot. Times are local.");
        caption.getStyleClass().add("dialog-hint");
        caption.setWrapText(true);

        dialog.getDialogPane().setContent(new VBox(10, caption, table));
        return dialog;
    }

    private TableCell<Reservation, LocalDateTime> dateTimeCell() {
        return new TableCell<>() {
            @Override
            protected void updateItem(LocalDateTime value, boolean empty) {
                super.updateItem(value, empty);
                setText(empty || value == null ? null
                        : DATE.format(value) + ", " + TIME.format(value));
            }
        };
    }

    private BigDecimal estimateTotal(ParkingSpot spot, LocalDate startDate, String startTime,
                                     LocalDate endDate, String endTime) {
        LocalDateTime arrival = selectedDateTime(startDate, startTime);
        LocalDateTime departure = selectedDateTime(endDate, endTime);
        if (arrival == null || departure == null || !departure.isAfter(arrival)) {
            return null;
        }
        try {
            return JavaFX.getBean(ReservationManager.class)
                    .calculateCost(spot.getHourlyRate(), arrival, departure);
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }

    private LocalDateTime selectedDateTime(LocalDate date, String time) {
        if (date == null || time == null) {
            return null;
        }
        return LocalDateTime.of(date, LocalTime.parse(time));
    }

    private HBox dateTimeRow(DatePicker date, ComboBox<String> time) {
        date.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(date, Priority.ALWAYS);
        time.setPrefWidth(110);
        HBox row = new HBox(8, date, time);
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    private List<String> timeSlots() {
        List<String> slots = new ArrayList<>();
        for (int hour = 6; hour <= 22; hour++) {
            slots.add(String.format("%02d:00", hour));
        }
        return slots;
    }

    private void addFormRow(GridPane form, int row, String text, Node control) {
        Label label = new Label(text);
        label.getStyleClass().add("field-label");
        label.setLabelFor(control);
        form.add(label, 0, row);
        form.add(control, 1, row);
        GridPane.setHgrow(control, Priority.ALWAYS);
        if (control instanceof Region region) {
            region.setMaxWidth(Double.MAX_VALUE);
        }
    }

    private void showInfo(String header, String message) {
        UiDialogs.info(floorMap.getScene() == null ? null : floorMap.getScene().getWindow(),
                header, message);
    }

    @FXML
    void switchToHomeScreen(ActionEvent event) throws IOException {
        JavaFX.setRoot("/javafxml/HomeScreen");
    }
}
