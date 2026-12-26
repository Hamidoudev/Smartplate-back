package smart.plate.smartplate.util;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;
import smart.plate.smartplate.enums.RoleName;

class AccessPolicyTest {

    @Test
    void lePersonnelAdministratifAccedeDirectement() {
        assertTrue(AccessPolicy.hasDirectTrackingAccess(List.of(RoleName.ADMIN)));
        assertTrue(AccessPolicy.hasDirectTrackingAccess(List.of(RoleName.ADMIN_AGENT)));
        assertTrue(AccessPolicy.hasDirectTrackingAccess(List.of(RoleName.ADMIN, RoleName.ADMIN_AGENT)));
    }

    @Test
    void lAgentDeControleEtLeProprietaireDoiventPasserParUneAutorisation() {
        assertFalse(AccessPolicy.hasDirectTrackingAccess(List.of(RoleName.CONTROL_AGENT)));
        assertFalse(AccessPolicy.hasDirectTrackingAccess(List.of(RoleName.OWNER)));
        assertFalse(AccessPolicy.hasDirectTrackingAccess(List.of()));
    }
}
