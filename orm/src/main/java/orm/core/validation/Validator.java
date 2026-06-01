package orm.core.validation;

import java.lang.annotation.Annotation;
import java.lang.reflect.Method;
import java.lang.reflect.ParameterizedType;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import orm.annotation.validation.Constraint;
import orm.core.OrmException;

public final class Validator {

    private static final Map<Class<?>, ConstraintValidator<?, ?>> VALIDATORS = new ConcurrentHashMap<>();
    private static final Map<Class<?>, Class<?>> WRAPPERS = Map.of(
            int.class, Integer.class,
            long.class, Long.class,
            double.class, Double.class,
            boolean.class, Boolean.class
    );

    public List<Violation> validate(Object entity) {
        var violations = new ArrayList<Violation>();
        for (var field : entity.getClass().getDeclaredFields()) {
            field.setAccessible(true);
            for (var annotation : field.getAnnotations()) {
                var constraint = annotation.annotationType().getAnnotation(Constraint.class);
                if (constraint == null) {
                    continue;
                }
                var validator = resolve(constraint.validatedBy());
                ensureApplicable(field.getType(), validator.getClass(), annotation, field.getName());
                var value = read(field, entity);
                if (!invoke(validator, value, annotation)) {
                    violations.add(new Violation(field.getName(), value, messageOf(annotation), annotation.annotationType()));
                }
            }
        }
        return violations;
    }

    private static ConstraintValidator<?, ?> resolve(Class<? extends ConstraintValidator<?, ?>> type) {
        return VALIDATORS.computeIfAbsent(type, t -> {
            try {
                return (ConstraintValidator<?, ?>) t.getDeclaredConstructor().newInstance();
            } catch (ReflectiveOperationException e) {
                throw new OrmException("Cannot instantiate validator: " + t.getName(), e);
            }
        });
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static boolean invoke(ConstraintValidator<?, ?> validator, Object value, Annotation annotation) {
        return ((ConstraintValidator) validator).isValid(value, annotation);
    }

    private static void ensureApplicable(Class<?> fieldType, Class<?> validatorType, Annotation annotation, String fieldName) {
        var supported = supportedType(validatorType);
        var boxed = WRAPPERS.getOrDefault(fieldType, fieldType);
        if (!supported.isAssignableFrom(boxed)) {
            throw new OrmException("@" + annotation.annotationType().getSimpleName()
                    + " is not applicable to field '" + fieldName + "' of type " + fieldType.getName());
        }
    }

    private static Class<?> supportedType(Class<?> validatorType) {
        for (var generic : validatorType.getGenericInterfaces()) {
            if (generic instanceof ParameterizedType pt && pt.getRawType() == ConstraintValidator.class) {
                return (Class<?>) pt.getActualTypeArguments()[1];
            }
        }
        return Object.class;
    }

    private static Object read(java.lang.reflect.Field field, Object entity) {
        try {
            return field.get(entity);
        } catch (IllegalAccessException e) {
            throw new OrmException("Cannot read field: " + field.getName(), e);
        }
    }

    private static String messageOf(Annotation annotation) {
        try {
            Method message = annotation.annotationType().getDeclaredMethod("message");
            return (String) message.invoke(annotation);
        } catch (ReflectiveOperationException e) {
            return "invalid value";
        }
    }
}
