package timeeval.model;

/** The attendance or daily information given to the engine is invalid. */
public class InputException extends RuntimeException {
    public InputException(String message) {
        super(message);
    }
}
