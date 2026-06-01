package orm.core.validation;

import orm.annotation.validation.Min;

public class MinValidator implements ConstraintValidator<Min, Number> {
    @Override
    public boolean isValid(Number value, Min annotation) {
        return value == null || value.doubleValue() >= annotation.value();
    }
}
