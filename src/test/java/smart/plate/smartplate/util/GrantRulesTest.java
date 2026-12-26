package smart.plate.smartplate.util;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class GrantRulesTest {

    private final Instant from = Instant.parse("2026-11-28T10:00:00Z");
    private final Instant until = Instant.parse("2026-11-28T12:00:00Z");

    @Test
    void activeDansLaFenetre() {
        assertTrue(GrantRules.isActive(from, until, null, Instant.parse("2026-11-28T11:00:00Z")));
        assertTrue(GrantRules.isActive(from, until, null, from));
    }

    @Test
    void inactiveAvantApresOuRevoquee() {
        assertFalse(GrantRules.isActive(from, until, null, Instant.parse("2026-11-28T09:59:59Z")));
        assertFalse(GrantRules.isActive(from, until, null, until));
        assertFalse(GrantRules.isActive(from, until, Instant.parse("2026-11-28T10:30:00Z"), Instant.parse("2026-11-28T11:00:00Z")));
    }

    @Test
    void laDureeEstBornee() {
        assertEquals(15, GrantRules.clampMinutes(1, 72));
        assertEquals(120, GrantRules.clampMinutes(120, 72));
        assertEquals(72 * 60, GrantRules.clampMinutes(100_000, 72));
    }
}
