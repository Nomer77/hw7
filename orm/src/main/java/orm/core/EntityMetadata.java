package orm.core;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import orm.annotation.Column;
import orm.annotation.Id;
import orm.annotation.Table;

public record EntityMetadata(String tableName, ColumnInfo id, List<ColumnInfo> columns) {

    private static final Map<Class<?>, EntityMetadata> CACHE = new ConcurrentHashMap<>();

    public static EntityMetadata of(Class<?> clazz) {
        return CACHE.computeIfAbsent(clazz, EntityMetadata::parse);
    }

    private static EntityMetadata parse(Class<?> clazz) {
        var table = clazz.getAnnotation(Table.class);
        if (table == null) {
            throw new OrmException("Class is not an entity (missing @Table): " + clazz.getName());
        }
        var tableName = table.name().isBlank() ? clazz.getSimpleName().toLowerCase() : table.name();

        ColumnInfo id = null;
        var columns = new ArrayList<ColumnInfo>();
        for (var field : clazz.getDeclaredFields()) {
            field.setAccessible(true);
            if (field.isAnnotationPresent(Id.class)) {
                id = buildId(field);
            } else if (field.isAnnotationPresent(Column.class)) {
                columns.add(buildColumn(field, field.getAnnotation(Column.class)));
            }
        }
        if (id == null) {
            throw new OrmException("Entity has no @Id field: " + clazz.getName());
        }
        return new EntityMetadata(tableName, id, List.copyOf(columns));
    }

    private static ColumnInfo buildId(Field field) {
        var type = field.getType();
        if (type != Long.class && type != long.class) {
            throw new OrmException("@Id field must be Long or long: " + field.getName());
        }
        var column = field.getAnnotation(Column.class);
        var name = column != null && !column.name().isBlank() ? column.name() : field.getName();
        return new ColumnInfo(field, name, true);
    }

    private static ColumnInfo buildColumn(Field field, Column column) {
        var name = column.name().isBlank() ? field.getName() : column.name();
        return new ColumnInfo(field, name, column.nullable());
    }

    public List<ColumnInfo> all() {
        var result = new ArrayList<ColumnInfo>(columns.size() + 1);
        result.add(id);
        result.addAll(columns);
        return result;
    }

    public Optional<ColumnInfo> byFieldName(String fieldName) {
        return all().stream().filter(c -> c.fieldName().equals(fieldName)).findFirst();
    }
}
