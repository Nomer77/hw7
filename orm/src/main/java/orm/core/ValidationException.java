package orm.core;

import java.util.List;
import orm.core.validation.Violation;

public class ValidationException extends OrmException {

    private final transient List<Violation> violations;

    public ValidationException(List<Violation> violations) {
        super(buildMessage(violations));
        this.violations = List.copyOf(violations);
    }

    public List<Violation> violations() {
        return violations;
    }

    private static String buildMessage(List<Violation> violations) {
        return violations.stream()
                .map(v -> v.field() + " " + v.message() + " (was: " + v.invalidValue() + ")")
                .reduce((a, b) -> a + "; " + b)
                .map(s -> "Validation failed: " + s)
                .orElse("Validation failed");
    }
}
