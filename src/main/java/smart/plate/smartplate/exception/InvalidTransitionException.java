package smart.plate.smartplate.exception;

import smart.plate.smartplate.enums.ActorRole;
import smart.plate.smartplate.enums.RegistrationEvent;
import smart.plate.smartplate.enums.RegistrationStatus;

public class InvalidTransitionException extends RuntimeException {

    public InvalidTransitionException(RegistrationStatus from, RegistrationEvent event, ActorRole actor) {
        super("Transition interdite : " + event + " depuis " + from + " par " + actor);
    }
}
