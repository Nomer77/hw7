package orm.core;

import java.time.LocalDate;

public final class TypeMapper {
    private TypeMapper() {
    }

    public static String sqlType(Class<?> type) {
        return switch (type.getName()) {
            case "long", "java.lang.Long" -> "BIGINT";
            case "int", "java.lang.Integer" -> "INT";
            case "double", "java.lang.Double" -> "DOUBLE";
            case "boolean", "java.lang.Boolean" -> "BOOLEAN";
            case "java.lang.String" -> "VARCHAR(255)";
            default -> type == LocalDate.class
                    ? "DATE"
                    : throwUnsupported(type);
        };
    }

    private static String throwUnsupported(Class<?> type) {
        throw new OrmException("Unsupported field type: " + type.getName());
    }
}
