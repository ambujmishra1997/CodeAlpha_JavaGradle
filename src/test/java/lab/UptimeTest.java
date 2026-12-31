package lab;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class UptimeTest {
    private Uptime.Budget budget(String used) {
        return Uptime.calculate(30, new BigDecimal("99.9"), new BigDecimal(used));
    }

    @Test void monthlyAllowance() {
        assertEquals("43.2", Uptime.number(budget("0").allowed()));
    }
    @Test void subtractsActualDowntime() {
        assertEquals("31.2", Uptime.number(budget("12").balance()));
    }
    @Test void exactBoundary() {
        assertEquals(0, budget("43.2").balance().signum());
    }
    @Test void excessDowntime() {
        assertEquals("-6.8", Uptime.number(budget("50").balance()));
    }
    @Test void perfectTarget() {
        assertEquals(0, Uptime.calculate(1, new BigDecimal("100"), BigDecimal.ZERO).allowed().signum());
    }
    @Test void rejectsImpossibleValues() {
        assertThrows(IllegalArgumentException.class, () -> budget("-1"));
        assertThrows(IllegalArgumentException.class, () -> budget("43201"));
        assertThrows(IllegalArgumentException.class, () -> Uptime.calculate(0, BigDecimal.ONE, BigDecimal.ZERO));
        assertThrows(IllegalArgumentException.class, () -> Uptime.calculate(1, new BigDecimal("101"), BigDecimal.ZERO));
        assertThrows(IllegalArgumentException.class, () -> Uptime.decimal("NaN"));
    }
}
