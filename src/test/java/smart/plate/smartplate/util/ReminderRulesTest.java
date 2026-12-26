package smart.plate.smartplate.util;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class ReminderRulesTest {

    @Test
    void seuilsAvantEcheance() {
        assertNull(ReminderRules.thresholdFor(31));
        assertEquals(30, ReminderRules.thresholdFor(30));
        assertEquals(30, ReminderRules.thresholdFor(16));
        assertEquals(15, ReminderRules.thresholdFor(15));
        assertEquals(15, ReminderRules.thresholdFor(8));
        assertEquals(7, ReminderRules.thresholdFor(7));
        assertEquals(7, ReminderRules.thresholdFor(2));
        assertEquals(1, ReminderRules.thresholdFor(1));
        assertEquals(1, ReminderRules.thresholdFor(0));
    }

    @Test
    void documentExpire() {
        assertEquals(ReminderRules.EXPIRED, ReminderRules.thresholdFor(-1));
        assertEquals(ReminderRules.EXPIRED, ReminderRules.thresholdFor(-30));
        assertNull(ReminderRules.thresholdFor(-31));   // expiré depuis trop longtemps : pas de notification
    }
}
