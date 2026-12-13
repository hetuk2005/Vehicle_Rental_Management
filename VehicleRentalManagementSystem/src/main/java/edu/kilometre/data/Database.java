package edu.kilometre.data;

import edu.kilometre.service.RentalException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.*;
import java.time.LocalDate;

/** One embedded database per desk. Each operation gets its own JDBC connection. */
public final class Database implements AutoCloseable {
    @FunctionalInterface
    public interface Work<T> {
        T run(Connection connection) throws SQLException, RentalException;
    }

    private final String url;
    private final Connection anchor;

    public Database(Path directory, LocalDate seedDate) throws IOException, SQLException {
        Files.createDirectories(directory);
        Path file = directory.toAbsolutePath().normalize().resolve("kilometre");
        url = "jdbc:h2:file:" + file.toString().replace('\\', '/') + ";LOCK_TIMEOUT=8000";
        anchor = connect();
        try {
            initialize(seedDate);
        } catch (IOException | SQLException | RuntimeException ex) {
            anchor.close();
            throw ex;
        }
    }

    private Connection connect() throws SQLException {
        return DriverManager.getConnection(url, "sa", "");
    }

    private void initialize(LocalDate today) throws IOException, SQLException {
        String schema;
        try (InputStream stream = Database.class.getResourceAsStream("/schema.sql")) {
            if (stream == null)
                throw new IOException("The application is missing schema.sql.");
            schema = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }
        try (Statement statement = anchor.createStatement()) {
            for (String sql : schema.split(";")) {
                if (!sql.isBlank())
                    statement.execute(sql);
            }
        }
        anchor.setAutoCommit(false);
        try (PreparedStatement marker = anchor
                .prepareStatement("SELECT setting_value FROM app_meta WHERE setting_key='seed'")) {
            boolean seeded;
            try (ResultSet row = marker.executeQuery()) {
                seeded = row.next();
            }
            if (!seeded)
                DemoData.insert(anchor, today);
            anchor.commit();
        } catch (SQLException | RuntimeException ex) {
            anchor.rollback();
            throw ex;
        } finally {
            anchor.setAutoCommit(true);
        }
    }

    public <T> T read(Work<T> work) throws RentalException {
        return transaction(Connection.TRANSACTION_REPEATABLE_READ, work);
    }

    public <T> T write(Work<T> work) throws RentalException {
        return transaction(Connection.TRANSACTION_READ_COMMITTED, work);
    }

    private <T> T transaction(int isolation, Work<T> work) throws RentalException {
        try (Connection connection = connect()) {
            connection.setTransactionIsolation(isolation);
            connection.setAutoCommit(false);
            try {
                T result = work.run(connection);
                connection.commit();
                return result;
            } catch (SQLException | RentalException | RuntimeException ex) {
                try {
                    connection.rollback();
                } catch (SQLException rollback) {
                    ex.addSuppressed(rollback);
                }
                throw ex;
            }
        } catch (SQLException ex) {
            if ("23505".equals(ex.getSQLState())) {
                throw new RentalException("This registration or driving licence is already on file.", ex);
            }
            throw new RentalException("The desk could not complete the database operation. Refresh and try again.",
                    ex);
        }
    }

    @Override
    public void close() throws SQLException {
        anchor.close();
    }
}

