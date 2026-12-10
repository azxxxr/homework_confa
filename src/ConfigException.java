package confa;

/** Reports invalid input with a one-based source line and column. */
final class ConfigException extends RuntimeException {
    ConfigException(int line, int column, String message) {
        super(line + ":" + column + ": " + message);
    }
}
