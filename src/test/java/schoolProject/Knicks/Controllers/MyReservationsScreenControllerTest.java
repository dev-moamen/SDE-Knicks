package schoolProject.Knicks.Controllers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import javafx.event.ActionEvent;
import javafx.scene.Scene;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import schoolProject.Knicks.Models.Reservation;
import schoolProject.Knicks.support.AbstractParkifyTest;
import schoolProject.Knicks.support.FxTestSupport;
import schoolProject.Knicks.support.JavaFxTestSupport;

class MyReservationsScreenControllerTest extends AbstractParkifyTest {

    private static final DateTimeFormatter FORMAT = DateTimeFormatter.ofPattern("MMM d, HH:mm");

    private FxTestSupport.Loaded<MyReservationsScreenController> loaded;

    @BeforeEach
    void seedAndLoadScreen() throws Exception {
        seedApplicationData();
        loaded = FxTestSupport.load("MyReservationsScreen");
    }

    @AfterEach
    void removeScene() {
        FxTestSupport.clearScene();
    }

    @Test
    void initializeLoadsTheCustomersReservations() {
        JavaFxTestSupport.run(() -> {
            TableView<Reservation> table = table();
            assertEquals(1, table.getItems().size());
            assertNotNull(table.getPlaceholder());
            assertNotNull(table.getColumnResizePolicy());
            Reservation reservation = table.getItems().get(0);
            assertNotNull(reservation.getSpot());
            assertNotNull(reservation.getCar());
            assertEquals(reservation.getArrivalTime(),
                    rawValue(column("arrivalTimeEntry"), reservation));
            assertEquals(reservation.getDepartureTime(),
                    rawValue(column("departureTimeEntry"), reservation));
            assertEquals(reservation.getCost(), rawValue(column("costEntry"), reservation));
        });
    }

    @Test
    void dateCellsFormatValuesAndClearThemselvesForEmptyRows() {
        JavaFxTestSupport.run(() -> {
            LocalDateTime when = LocalDateTime.of(2026, 12, 3, 14, 5);
            TableColumn<Reservation, LocalDateTime> column = column("arrivalTimeEntry");
            TableCell<Reservation, LocalDateTime> cell = column.getCellFactory().call(column);

            setItem(cell, LocalDateTime.class, when, false);
            assertEquals(FORMAT.format(when), cell.getText());

            setItem(cell, LocalDateTime.class, null, true);
            assertEquals(null, cell.getText());

            setItem(cell, LocalDateTime.class, null, false);
            assertEquals(null, cell.getText());

            setItem(cell, LocalDateTime.class, when, true);
            assertEquals(null, cell.getText());
        });
    }

    @Test
    void costCellsFormatEurosAndAlignRight() {
        JavaFxTestSupport.run(() -> {
            TableColumn<Reservation, LocalDateTime> departureColumn =
                    column("departureTimeEntry");
            assertNotNull(departureColumn.getCellFactory().call(departureColumn));

            TableColumn<Reservation, BigDecimal> column = column("costEntry");
            TableCell<Reservation, BigDecimal> cell = column.getCellFactory().call(column);

            setItem(cell, BigDecimal.class, new BigDecimal("8.5"), false);
            assertEquals("\u20ac8.50", cell.getText());
            assertTrue(cell.getStyleClass().contains("numeric-cell"));
            assertEquals(javafx.geometry.Pos.CENTER_RIGHT, cell.getAlignment());

            setItem(cell, BigDecimal.class, null, true);
            assertEquals(null, cell.getText());

            setItem(cell, BigDecimal.class, null, false);
            assertEquals(null, cell.getText());

            setItem(cell, BigDecimal.class, new BigDecimal("2.5"), true);
            assertEquals(null, cell.getText());
        });
    }

    @Test
    void spotAndCarColumnsTolerateMissingRelationships() {
        JavaFxTestSupport.run(() -> {
            TableColumn<Reservation, String> spotColumn = column("spotEntry");
            TableColumn<Reservation, String> plateColumn = column("licensePlateEntry");

            Reservation empty = new Reservation();
            assertEquals("", valueOf(spotColumn, empty));
            assertEquals("", valueOf(plateColumn, empty));

            Reservation seeded = table().getItems().get(0);
            assertEquals(seeded.getSpot().getCode(), valueOf(spotColumn, seeded));
            assertEquals(seeded.getCar().getLicensePlate(), valueOf(plateColumn, seeded));
        });
    }

    @Test
    void withNoSignedInCustomerTheTableStaysEmpty() {
        h2db.getCurrentUser().setCustomer(null);
        loaded = FxTestSupport.load("MyReservationsScreen");

        JavaFxTestSupport.run(() -> assertEquals(0, table().getItems().size()));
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

    @SuppressWarnings("unchecked")
    private TableView<Reservation> table() {
        return (TableView<Reservation>) loaded.root().lookup("#reservationsTable");
    }

    @SuppressWarnings("unchecked")
    private <T> TableColumn<Reservation, T> column(String id) {
        for (TableColumn<Reservation, ?> column : table().getColumns()) {
            if (id.equals(column.getId())) {
                return (TableColumn<Reservation, T>) column;
            }
        }
        throw new IllegalArgumentException("No column " + id);
    }

    private static <T> String valueOf(TableColumn<Reservation, T> column, Reservation reservation) {
        return (String) rawValue(column, reservation);
    }

    private static <T> Object rawValue(TableColumn<Reservation, T> column,
                                       Reservation reservation) {
        return column.getCellValueFactory()
                .call(new TableColumn.CellDataFeatures<>(null, column, reservation))
                .getValue();
    }

    @SuppressWarnings("unchecked")
    private static <T> void setItem(TableCell<Reservation, T> cell, Class<T> type,
                                    T value, boolean empty) {
        try {
            Method method = cell.getClass().getDeclaredMethod("updateItem", type, boolean.class);
            method.setAccessible(true);
            method.invoke(cell, value, empty);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
