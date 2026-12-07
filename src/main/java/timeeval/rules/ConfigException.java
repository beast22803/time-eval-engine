package timeeval.rules;

/** The rule configuration is invalid. */
public class ConfigException extends RuntimeException {
    public ConfigException(String message) {
        super(message);
    }
}
