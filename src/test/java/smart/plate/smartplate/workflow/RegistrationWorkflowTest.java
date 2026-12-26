package smart.plate.smartplate.workflow;

import static smart.plate.smartplate.enums.ActorRole.*;
import static smart.plate.smartplate.enums.RegistrationEvent.*;
import static smart.plate.smartplate.enums.RegistrationStatus.*;
import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import smart.plate.smartplate.enums.ActorRole;
import smart.plate.smartplate.enums.RegistrationEvent;
import smart.plate.smartplate.exception.InvalidTransitionException;

class RegistrationWorkflowTest {

    @Test
    void parcoursNominalJusquAIApprobation() {
        var s = DRAFT;
        s = RegistrationWorkflow.next(s, SUBMIT, OWNER);
        s = RegistrationWorkflow.next(s, START_AI_ANALYSIS, SYSTEM);
        s = RegistrationWorkflow.next(s, AI_COMPLETE, SYSTEM);
        s = RegistrationWorkflow.next(s, APPROVE, ADMIN_AGENT);
        assertEquals(APPROVED, s);
        assertTrue(s.isTerminal());
    }

    @Test
    void dossierIncompletRetourneAuProprietaire() {
        var s = RegistrationWorkflow.next(AI_PROCESSING, AI_INCOMPLETE, SYSTEM);
        assertEquals(PENDING_OWNER_ACTION, s);
        assertEquals(SUBMITTED, RegistrationWorkflow.next(s, SUBMIT, OWNER));
    }

    @Test
    void lIANePeutPasApprouver() {
        assertThrows(InvalidTransitionException.class,
                () -> RegistrationWorkflow.next(PENDING_ADMIN_REVIEW, APPROVE, SYSTEM));
    }

    @Test
    void leProprietaireNePeutPasApprouverSonDossier() {
        assertThrows(InvalidTransitionException.class,
                () -> RegistrationWorkflow.next(PENDING_ADMIN_REVIEW, APPROVE, OWNER));
    }

    @Test
    void unStatutTerminalNeBougePlus() {
        for (var event : RegistrationEvent.values()) {
            for (var actor : ActorRole.values()) {
                assertThrows(InvalidTransitionException.class,
                        () -> RegistrationWorkflow.next(APPROVED, event, actor));
            }
        }
    }

    @Test
    void unAgentPeutSoumettreAuNomDuProprietaireAuGuichet() {
        assertEquals(SUBMITTED, RegistrationWorkflow.next(DRAFT, SUBMIT, ADMIN_AGENT));
        assertThrows(InvalidTransitionException.class,
                () -> RegistrationWorkflow.next(DRAFT, SUBMIT, SYSTEM));
    }
}
