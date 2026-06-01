package orm.repository;

import java.lang.reflect.Field;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import orm.core.ColumnInfo;
import orm.core.EntityMetadata;
import orm.core.OrmException;
import orm.core.TypeMapper;
import orm.core.ValidationException;
import orm.core.validation.Validator;

public class EntityManager {

    private static final Map<Class<?>, Class<?>> WRAPPERS = Map.of(
            int.class, Integer.class,
            long.class, Long.class,
            double.class, Double.class,
            boolean.class, Boolean.class
    );

    private final Connection connection;
    private final Validator validator = new Validator();

    public EntityManager(Connection connection) {
        this.connection = connection;
    }

    public void createTable(Class<?> clazz) {
        var meta = EntityMetadata.of(clazz);
        var definitions = new ArrayList<String>();
        definitions.add(meta.id().columnName() + " BIGINT AUTO_INCREMENT PRIMARY KEY");
        for (var column : meta.columns()) {
            var def = column.columnName() + " " + TypeMapper.sqlType(column.type());
            definitions.add(column.nullable() ? def : def + " NOT NULL");
        }
        var sql = "CREATE TABLE IF NOT EXISTS " + meta.tableName()
                + " (" + String.join(", ", definitions) + ")";
        try (var statement = connection.createStatement()) {
            statement.execute(sql);
        } catch (SQLException e) {
            throw new OrmException("Cannot create table for " + clazz.getName(), e);
        }
    }

    public Long save(Object entity) {
        var meta = EntityMetadata.of(entity.getClass());
        validate(entity);
        requireNonNullColumns(meta, entity);
        var columns = meta.columns();
        var sql = "INSERT INTO " + meta.tableName() + " ("
                + columns.stream().map(ColumnInfo::columnName).collect(Collectors.joining(", "))
                + ") VALUES (" + placeholders(columns.size()) + ")";
        try (var ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            bindColumns(ps, columns, entity, 1);
            ps.executeUpdate();
            var id = fetchGeneratedId(ps);
            setValue(meta.id().field(), entity, id);
            return id;
        } catch (SQLException e) {
            throw new OrmException("Cannot save entity", e);
        }
    }

    public <T> Optional<T> findById(Class<T> clazz, Long id) {
        var meta = EntityMetadata.of(clazz);
        var sql = "SELECT " + selectColumns(meta) + " FROM " + meta.tableName()
                + " WHERE " + meta.id().columnName() + " = ?";
        try (var ps = connection.prepareStatement(sql)) {
            ps.setObject(1, id);
            try (var rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(clazz, meta, rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new OrmException("Cannot find by id", e);
        }
    }

    public <T> List<T> findAll(Class<T> clazz) {
        var meta = EntityMetadata.of(clazz);
        var sql = "SELECT " + selectColumns(meta) + " FROM " + meta.tableName();
        try (var ps = connection.prepareStatement(sql); var rs = ps.executeQuery()) {
            return readAll(clazz, meta, rs);
        } catch (SQLException e) {
            throw new OrmException("Cannot find all", e);
        }
    }

    public int update(Object entity) {
        var meta = EntityMetadata.of(entity.getClass());
        validate(entity);
        requireNonNullColumns(meta, entity);
        var columns = meta.columns();
        var sql = "UPDATE " + meta.tableName() + " SET "
                + columns.stream().map(c -> c.columnName() + " = ?").collect(Collectors.joining(", "))
                + " WHERE " + meta.id().columnName() + " = ?";
        try (var ps = connection.prepareStatement(sql)) {
            var next = bindColumns(ps, columns, entity, 1);
            bindValue(ps, next, valueOf(meta.id(), entity));
            return ps.executeUpdate();
        } catch (SQLException e) {
            throw new OrmException("Cannot update entity", e);
        }
    }

    public int delete(Object entity) {
        var meta = EntityMetadata.of(entity.getClass());
        return deleteById(entity.getClass(), (Long) valueOf(meta.id(), entity));
    }

    public int deleteById(Class<?> clazz, Long id) {
        var meta = EntityMetadata.of(clazz);
        var sql = "DELETE FROM " + meta.tableName() + " WHERE " + meta.id().columnName() + " = ?";
        try (var ps = connection.prepareStatement(sql)) {
            ps.setObject(1, id);
            return ps.executeUpdate();
        } catch (SQLException e) {
            throw new OrmException("Cannot delete entity", e);
        }
    }

    public void saveAll(List<?> entities) {
        if (entities.isEmpty()) {
            return;
        }
        var clazz = requireUniformClass(entities);
        var meta = EntityMetadata.of(clazz);
        for (var entity : entities) {
            validate(entity);
            requireNonNullColumns(meta, entity);
        }
        var columns = meta.columns();
        var sql = "INSERT INTO " + meta.tableName() + " ("
                + columns.stream().map(ColumnInfo::columnName).collect(Collectors.joining(", "))
                + ") VALUES (" + placeholders(columns.size()) + ")";
        var autoCommit = true;
        try {
            autoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);
            try (var ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                for (var entity : entities) {
                    bindColumns(ps, columns, entity, 1);
                    ps.addBatch();
                }
                ps.executeBatch();
                assignGeneratedIds(ps, meta, entities);
                connection.commit();
            }
        } catch (SQLException e) {
            rollback();
            throw new OrmException("Cannot save batch", e);
        } finally {
            restoreAutoCommit(autoCommit);
        }
    }

    public <T> List<T> findAllWhere(Class<T> clazz, String fieldName, Object value) {
        var meta = EntityMetadata.of(clazz);
        var column = resolveField(meta, fieldName);
        ensureTypeCompatible(column, value);
        var sql = "SELECT " + selectColumns(meta) + " FROM " + meta.tableName()
                + " WHERE " + column.columnName() + " = ?";
        try (var ps = connection.prepareStatement(sql)) {
            bindValue(ps, 1, value);
            try (var rs = ps.executeQuery()) {
                return readAll(clazz, meta, rs);
            }
        } catch (SQLException e) {
            throw new OrmException("Cannot find by field " + fieldName, e);
        }
    }

    public <T> Optional<T> findOneWhere(Class<T> clazz, String fieldName, Object value) {
        var results = findAllWhere(clazz, fieldName, value);
        if (results.size() > 1) {
            throw new OrmException("Expected at most one result for " + fieldName + " = " + value);
        }
        return results.isEmpty() ? Optional.empty() : Optional.of(results.getFirst());
    }

    public long count(Class<?> clazz) {
        var meta = EntityMetadata.of(clazz);
        var sql = "SELECT COUNT(*) FROM " + meta.tableName();
        try (var ps = connection.prepareStatement(sql); var rs = ps.executeQuery()) {
            rs.next();
            return rs.getLong(1);
        } catch (SQLException e) {
            throw new OrmException("Cannot count rows", e);
        }
    }

    public boolean existsById(Class<?> clazz, Long id) {
        var meta = EntityMetadata.of(clazz);
        var sql = "SELECT 1 FROM " + meta.tableName() + " WHERE " + meta.id().columnName() + " = ? LIMIT 1";
        try (var ps = connection.prepareStatement(sql)) {
            ps.setObject(1, id);
            try (var rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            throw new OrmException("Cannot check existence", e);
        }
    }

    private void validate(Object entity) {
        var violations = validator.validate(entity);
        if (!violations.isEmpty()) {
            throw new ValidationException(violations);
        }
    }

    private void requireNonNullColumns(EntityMetadata meta, Object entity) {
        for (var column : meta.columns()) {
            if (!column.nullable() && valueOf(column, entity) == null) {
                throw new OrmException("Column '" + column.columnName() + "' must not be null");
            }
        }
    }

    private static Class<?> requireUniformClass(List<?> entities) {
        Class<?> clazz = null;
        for (var entity : entities) {
            if (entity == null) {
                throw new OrmException("Batch must not contain null elements");
            }
            if (clazz == null) {
                clazz = entity.getClass();
            } else if (clazz != entity.getClass()) {
                throw new OrmException("Batch must contain entities of a single class");
            }
        }
        return clazz;
    }

    private ColumnInfo resolveField(EntityMetadata meta, String fieldName) {
        return meta.byFieldName(fieldName)
                .orElseThrow(() -> new OrmException("Unknown field '" + fieldName + "' for " + meta.tableName()));
    }

    private void ensureTypeCompatible(ColumnInfo column, Object value) {
        if (value == null) {
            return;
        }
        var expected = WRAPPERS.getOrDefault(column.type(), column.type());
        if (!expected.isInstance(value)) {
            throw new OrmException("Value of type " + value.getClass().getName()
                    + " is not compatible with field '" + column.fieldName() + "'");
        }
    }

    private int bindColumns(PreparedStatement ps, List<ColumnInfo> columns, Object entity, int start) throws SQLException {
        var index = start;
        for (var column : columns) {
            bindValue(ps, index++, valueOf(column, entity));
        }
        return index;
    }

    private void bindValue(PreparedStatement ps, int index, Object value) throws SQLException {
        if (value instanceof LocalDate date) {
            ps.setObject(index, java.sql.Date.valueOf(date));
        } else {
            ps.setObject(index, value);
        }
    }

    private <T> List<T> readAll(Class<T> clazz, EntityMetadata meta, ResultSet rs) throws SQLException {
        var result = new ArrayList<T>();
        while (rs.next()) {
            result.add(mapRow(clazz, meta, rs));
        }
        return result;
    }

    private <T> T mapRow(Class<T> clazz, EntityMetadata meta, ResultSet rs) throws SQLException {
        try {
            var constructor = clazz.getDeclaredConstructor();
            constructor.setAccessible(true);
            var instance = constructor.newInstance();
            for (var column : meta.all()) {
                setValue(column.field(), instance, readColumn(rs, column));
            }
            return instance;
        } catch (ReflectiveOperationException e) {
            throw new OrmException("Cannot instantiate " + clazz.getName(), e);
        }
    }

    private Object readColumn(ResultSet rs, ColumnInfo column) throws SQLException {
        if (column.type() == LocalDate.class) {
            return rs.getObject(column.columnName(), LocalDate.class);
        }
        return rs.getObject(column.columnName());
    }

    private Long fetchGeneratedId(PreparedStatement ps) throws SQLException {
        try (var keys = ps.getGeneratedKeys()) {
            return keys.next() ? keys.getLong(1) : null;
        }
    }

    private void assignGeneratedIds(PreparedStatement ps, EntityMetadata meta, List<?> entities) throws SQLException {
        try (var keys = ps.getGeneratedKeys()) {
            for (var entity : entities) {
                if (keys.next()) {
                    setValue(meta.id().field(), entity, keys.getLong(1));
                }
            }
        }
    }

    private Object valueOf(ColumnInfo column, Object entity) {
        try {
            return column.field().get(entity);
        } catch (IllegalAccessException e) {
            throw new OrmException("Cannot read field " + column.fieldName(), e);
        }
    }

    private void setValue(Field field, Object target, Object value) {
        try {
            field.set(target, value);
        } catch (IllegalAccessException e) {
            throw new OrmException("Cannot set field " + field.getName(), e);
        }
    }

    private void rollback() {
        try {
            connection.rollback();
        } catch (SQLException e) {
            throw new OrmException("Cannot rollback batch", e);
        }
    }

    private void restoreAutoCommit(boolean autoCommit) {
        try {
            connection.setAutoCommit(autoCommit);
        } catch (SQLException e) {
            throw new OrmException("Cannot restore auto-commit", e);
        }
    }

    private static String placeholders(int count) {
        return String.join(", ", java.util.Collections.nCopies(count, "?"));
    }

    private static String selectColumns(EntityMetadata meta) {
        return meta.all().stream().map(ColumnInfo::columnName).collect(Collectors.joining(", "));
    }
}
