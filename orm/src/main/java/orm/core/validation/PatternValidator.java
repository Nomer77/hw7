package orm.core.validation;

import orm.annotation.validation.Pattern;

public class PatternValidator implements ConstraintValidator<Pattern, String> {
    @Override
    public boolean isValid(String value, Pattern annotation) {
        return value == null || value.matches(annotation.regex());
    }
}
