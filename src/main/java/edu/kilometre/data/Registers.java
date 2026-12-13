package edu.kilometre.data;

import edu.kilometre.model.*;
import java.sql.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** SQL-to-object mapping shared by the register view and the transactional service. */
public final class Registers {
    private Registers() {
    }

    private static Vehicle vehicle(ResultSet row) throws SQLException {
        return Vehicle.from(row.getString("category"), row.getLong("id"), row.getString("plate"),
                row.getString("model"), row.getBigDecimal("daily_rate"), row.getBoolean("in_service_bay"));
    }

    public static List<Vehicle> vehicles(Connection connection) throws SQLException {
        List<Vehicle> result = new ArrayList<>();
        try (PreparedStatement sql = connection.prepareStatement("SELECT * FROM vehicles ORDER BY id");
                ResultSet rows = sql.executeQuery()) {
            while (rows.next())
                result.add(vehicle(rows));
        }
        return result;
    }

    public static Vehicle lockVehicle(Connection connection, long id) throws SQLException {
        try (PreparedStatement sql = connection.prepareStatement("SELECT * FROM vehicles WHERE id=? FOR UPDATE")) {
            sql.setLong(1, id);
            try (ResultSet row = sql.executeQuery()) {
                return row.next() ? vehicle(row) : null;
            }
        }
    }

    private static Customer customer(ResultSet row) throws SQLException {
        return new Customer(row.getLong("id"), row.getString("full_name"), row.getString("phone"),
                row.getString("licence"));
    }

    public static Customer customer(Connection connection, long id) throws SQLException {
        try (PreparedStatement sql = connection.prepareStatement("SELECT * FROM customers WHERE id=?")) {
            sql.setLong(1, id);
            try (ResultSet row = sql.executeQuery()) {
                return row.next() ? customer(row) : null;
            }
        }
    }

    public static List<Customer> customers(Connection connection) throws SQLException {
        List<Customer> result = new ArrayList<>();
        try (PreparedStatement sql = connection.prepareStatement("SELECT * FROM customers ORDER BY full_name, id");
                ResultSet rows = sql.executeQuery()) {
            while (rows.next())
                result.add(customer(rows));
        }
        return result;
    }

    private static final String RENTAL_SELECT = """
            SELECT r.*, v.model, v.plate FROM rentals r
            JOIN vehicles v ON v.id = r.vehicle_id
            """;

    private static Rental rental(ResultSet row) throws SQLException {
        return new Rental(row.getLong("id"), row.getLong("vehicle_id"), row.getLong("customer_id"),
                row.getString("model"), row.getString("plate"), row.getString("customer_name"),
                row.getObject("start_date", LocalDate.class), row.getObject("due_date", LocalDate.class),
                row.getObject("picked_up", LocalDate.class), row.getObject("returned_on", LocalDate.class),
                RentalStatus.valueOf(row.getString("rental_state")), row.getBigDecimal("booked_rate"),
                row.getBigDecimal("late_premium"));
    }

    private static List<Rental> rentalRows(PreparedStatement sql) throws SQLException {
        List<Rental> result = new ArrayList<>();
        try (ResultSet rows = sql.executeQuery()) {
            while (rows.next())
                result.add(rental(rows));
        }
        return result;
    }

    public static List<Rental> rentals(Connection connection) throws SQLException {
        try (PreparedStatement sql = connection.prepareStatement(RENTAL_SELECT + " ORDER BY r.id DESC")) {
            return rentalRows(sql);
        }
    }

    public static List<Rental> openRentals(Connection connection, long vehicleId) throws SQLException {
        try (PreparedStatement sql = connection.prepareStatement(
                RENTAL_SELECT + " WHERE r.vehicle_id=? AND r.rental_state IN ('RESERVED','ACTIVE')")) {
            sql.setLong(1, vehicleId);
            return rentalRows(sql);
        }
    }

    public static Rental rental(Connection connection, long id) throws SQLException {
        try (PreparedStatement sql = connection.prepareStatement(RENTAL_SELECT + " WHERE r.id=?")) {
            sql.setLong(1, id);
            try (ResultSet row = sql.executeQuery()) {
                return row.next() ? rental(row) : null;
            }
        }
    }

    public static long generatedId(PreparedStatement sql) throws SQLException {
        sql.executeUpdate();
        try (ResultSet keys = sql.getGeneratedKeys()) {
            if (!keys.next())
                throw new SQLException("Database did not return an identifier.");
            return keys.getLong(1);
        }
    }
}

