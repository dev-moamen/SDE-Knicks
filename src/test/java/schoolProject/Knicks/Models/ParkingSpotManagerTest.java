package schoolProject.Knicks.Models;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;
import schoolProject.Knicks.support.AbstractParkifyTest;

class ParkingSpotManagerTest extends AbstractParkifyTest {

    @Test
    void seedsFourFloorsAndFiftySpotsWithRatesAndTypes() {
        ParkingSpotManager manager = h2db.getParkingSpotManager();

        manager.seedParkingLot();

        List<ParkingFloor> floors = floorRepo.findAllByOrderByLevelAsc();
        assertEquals(4, floors.size());
        assertEquals(-1, floors.get(0).getLevel());
        assertEquals("Basement", floors.get(0).getName());
        assertEquals(0, floors.get(1).getLevel());
        assertEquals(1, floors.get(2).getLevel());
        assertEquals(2, floors.get(3).getLevel());
        assertEquals(50, spotRepo.count());

        assertEquals(10, spotRepo.countByFloorId(floors.get(0).getId()));
        assertEquals(16, spotRepo.countByFloorId(floors.get(1).getId()));
        assertEquals(16, spotRepo.countByFloorId(floors.get(2).getId()));
        assertEquals(8, spotRepo.countByFloorId(floors.get(3).getId()));

        List<ParkingSpot> basement = spotRepo.findByFloorIdOrderByCodeAsc(floors.get(0).getId());
        assertEquals("B-01", basement.get(0).getCode());
        assertEquals("B-10", basement.get(9).getCode());
        assertEquals(SpotType.COMPACT, basement.get(0).getType());
        assertEquals(new BigDecimal("2.50"), basement.get(0).getHourlyRate());
        assertEquals(SpotType.STANDARD, basement.get(5).getType());
        assertEquals(new BigDecimal("3.00"), basement.get(5).getHourlyRate());

        List<ParkingSpot> ground = spotRepo.findByFloorIdOrderByCodeAsc(floors.get(1).getId());
        assertEquals(SpotType.ACCESSIBLE, ground.get(0).getType());
        assertEquals(new BigDecimal("3.00"), ground.get(0).getHourlyRate());
        assertEquals(SpotType.EV, ground.get(3).getType());
        assertEquals(new BigDecimal("5.50"), ground.get(3).getHourlyRate());
        assertEquals(SpotType.STANDARD, ground.get(8).getType());
        assertEquals(new BigDecimal("4.00"), ground.get(8).getHourlyRate());

        List<ParkingSpot> rooftop = spotRepo.findByFloorIdOrderByCodeAsc(floors.get(3).getId());
        assertEquals(SpotType.STANDARD, rooftop.get(0).getType());
        assertEquals(new BigDecimal("2.50"), rooftop.get(0).getHourlyRate());

        assertFalse(manager.findByCode("B-05").orElseThrow().isAvailable());
        assertFalse(manager.findByCode("G-16").orElseThrow().isAvailable());
        assertTrue(manager.findByCode("G-01").orElseThrow().isAvailable());
        assertTrue(manager.findByCode("missing").isEmpty());
    }

    @Test
    void seedIsIdempotent() {
        ParkingSpotManager manager = h2db.getParkingSpotManager();
        manager.seedParkingLot();
        manager.seedParkingLot();

        assertEquals(4, floorRepo.count());
        assertEquals(50, spotRepo.count());
    }
}
