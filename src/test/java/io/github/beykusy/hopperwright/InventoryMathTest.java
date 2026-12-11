package io.github.beykusy.hopperwright;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class InventoryMathTest {
    @Test void exactFit() { assertTrue(InventoryMath.fits(62, 2, 64, true)); }
    @Test void rejectsPartialFit() { assertFalse(InventoryMath.fits(63, 2, 64, true)); }
    @Test void rejectsDifferentComponents() { assertFalse(InventoryMath.fits(1, 2, 64, false)); }
    @Test void rejectsInvalidCounts() {
        assertFalse(InventoryMath.fits(0, 0, 64, true));
        assertFalse(InventoryMath.fits(-1, 1, 64, true));
        assertFalse(InventoryMath.fits(65, 1, 64, true));
    }
    @Test void overflowSafe() { assertFalse(InventoryMath.fits(1, Integer.MAX_VALUE, Integer.MAX_VALUE, true)); }
}
