package smart.plate.smartplate.workflow;

import static smart.plate.smartplate.enums.ActorRole.*;
import static smart.plate.smartplate.enums.RegistrationEvent.*;
import static smart.plate.smartplate.enums.RegistrationStatus.*;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import smart.plate.smartplate.enums.ActorRole;
import smart.plate.smartplate.enums.RegistrationEvent;
import smart.plate.smartplate.enums.RegistrationStatus;
import smart.plate.smartplate.exception.InvalidTransitionException;

/**
 * Table de transitions du cycle de vie d'un dossier.
 * Règle unique et centralisée : (statut actuel, événement, acteur) -> nouveau statut.
 */
public final class RegistrationWorkflow {

    private record Key(RegistrationStatus from, RegistrationEvent event) {}

    private record Rule(RegistrationStatus to, Set<ActorRole> actors) {}

    private static final Map<Key, Rule> RULES = new HashMap<>();

    static {
        // Propriétaire, ou agent administratif agissant à sa place (guichet)
        rule(DRAFT, SUBMIT, SUBMITTED, OWNER, ADMIN_AGENT);
        rule(DRAFT, CANCEL, CANCELLED, OWNER, ADMIN_AGENT);
        rule(PENDING_OWNER_ACTION, SUBMIT, SUBMITTED, OWNER, ADMIN_AGENT);
        rule(PENDING_OWNER_ACTION, CANCEL, CANCELLED, OWNER, ADMIN_AGENT);

        // Système / IA
        rule(SUBMITTED, START_AI_ANALYSIS, AI_PROCESSING, SYSTEM);
        rule(AI_PROCESSING, AI_COMPLETE, PENDING_ADMIN_REVIEW, SYSTEM);
        rule(AI_PROCESSING, AI_REVIEW_REQUIRED, PENDING_ADMIN_REVIEW, SYSTEM);
        rule(AI_PROCESSING, AI_INCOMPLETE, PENDING_OWNER_ACTION, SYSTEM);
        rule(AI_PROCESSING, AI_ERROR_RETRY, SUBMITTED, SYSTEM);
        rule(AI_PROCESSING, AI_ERROR_ESCALATE, PENDING_ADMIN_REVIEW, SYSTEM);

        // Agent administratif
        rule(PENDING_ADMIN_REVIEW, REQUEST_CORRECTION, PENDING_OWNER_ACTION, ADMIN_AGENT);
        rule(PENDING_ADMIN_REVIEW, APPROVE, APPROVED, ADMIN_AGENT);
        rule(PENDING_ADMIN_REVIEW, REJECT, REJECTED, ADMIN_AGENT);
    }

    private RegistrationWorkflow() {}

    private static void rule(RegistrationStatus from, RegistrationEvent event,
                             RegistrationStatus to, ActorRole... actors) {
        RULES.put(new Key(from, event), new Rule(to, EnumSet.copyOf(Arrays.asList(actors))));
    }

    /** Retourne le nouveau statut ou lève InvalidTransitionException. */
    public static RegistrationStatus next(RegistrationStatus from, RegistrationEvent event, ActorRole actor) {
        Rule rule = RULES.get(new Key(from, event));
        if (rule == null || !rule.actors().contains(actor)) {
            throw new InvalidTransitionException(from, event, actor);
        }
        return rule.to();
    }

    /** Événements qu'un acteur peut déclencher depuis un statut (utile pour l'interface). */
    public static Set<RegistrationEvent> allowedEvents(RegistrationStatus from, ActorRole actor) {
        return RULES.entrySet().stream()
                .filter(e -> e.getKey().from() == from && e.getValue().actors().contains(actor))
                .map(e -> e.getKey().event())
                .collect(Collectors.toCollection(() -> EnumSet.noneOf(RegistrationEvent.class)));
    }
}
