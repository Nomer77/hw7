package orm.core;

import java.lang.reflect.Field;

public record ColumnInfo(Field field, String columnName, boolean nullable) {
    public String fieldName() {
        return field.getName();
    }

    public Class<?> type() {
        return field.getType();
    }
}
