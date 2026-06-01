package orm.repository;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import orm.core.OrmException;

public final class DBConfig {

    private static final String URL = "jdbc:h2:mem:testdb;DB_CLOSE_DELAY=-1";

    private DBConfig() {
    }

    public static Connection getConnection() {
        try {
            return DriverManager.getConnection(URL);
        } catch (SQLException e) {
            throw new OrmException("Cannot open connection", e);
        }
    }
}
