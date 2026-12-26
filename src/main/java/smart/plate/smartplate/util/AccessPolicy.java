package smart.plate.smartplate.util;

import java.util.Collection;
import smart.plate.smartplate.enums.RoleName;

/** Qui peut consulter la géolocalisation des véhicules sans autorisation préalable. */
public final class AccessPolicy {

    private AccessPolicy() {}

    /**
     * Le personnel administratif (ADMIN, ADMIN_AGENT) consulte directement, chaque consultation étant journalisée.
     * L'agent de contrôle (CONTROL_AGENT) doit demander une autorisation, accordée par un ADMIN.
     */
    public static boolean hasDirectTrackingAccess(Collection<RoleName> roles) {
        return roles.contains(RoleName.ADMIN) || roles.contains(RoleName.ADMIN_AGENT);
    }
}
