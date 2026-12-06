package schoolProject.Knicks.Models;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class SpotTypeTest {

    @Test
    void exposesHumanReadableLabels() {
        assertEquals("Standard", SpotType.STANDARD.getLabel());
        assertEquals("Compact", SpotType.COMPACT.getLabel());
        assertEquals("EV", SpotType.EV.getLabel());
        assertEquals("Accessible", SpotType.ACCESSIBLE.getLabel());
    }
}
