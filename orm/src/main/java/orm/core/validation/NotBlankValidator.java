package orm.core.validation;

import orm.annotation.validation.NotBlank;

public class NotBlankValidator implements ConstraintValidator<NotBlank, String> {
    @Override
    public boolean isValid(String value, NotBlank annotation) {
        return value == null || !value.isBlank();
    }
}
