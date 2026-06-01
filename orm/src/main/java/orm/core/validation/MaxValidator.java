package orm.core.validation;

import orm.annotation.validation.Max;

public class MaxValidator implements ConstraintValidator<Max, Number> {
    @Override
    public boolean isValid(Number value, Max annotation) {
        return value == null || value.doubleValue() <= annotation.value();
    }
}
