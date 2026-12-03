package schoolProject.Knicks.Models;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

class PriceFormatTest {

    @Test
    void formatsNullAsZero() {
        assertEquals("\u20ac0.00", PriceFormat.euro(null));
    }

    @Test
    void formatsWholeAmountsWithTwoDecimals() {
        assertEquals("\u20ac4.00", PriceFormat.euro(new BigDecimal("4")));
    }

    @Test
    void roundsHalfUp() {
        assertEquals("\u20ac2.35", PriceFormat.euro(new BigDecimal("2.345")));
        assertEquals("\u20ac2.34", PriceFormat.euro(new BigDecimal("2.344")));
    }
}
