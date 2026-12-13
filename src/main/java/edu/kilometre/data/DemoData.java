package edu.kilometre.data;

import edu.kilometre.model.RentalStatus;
import java.math.BigDecimal;
import java.sql.*;
import java.time.LocalDate;

/** Fictional first-run fixtures, inserted in the same transaction as the seed marker. */
final class DemoData {
    private DemoData() {
    }

    static void insert(Connection c, LocalDate today) throws SQLException {
        addVehicle(c, "MH02KM4101", "Maruti Swift", "Car", 1800, false);
        long bike = addVehicle(c, "MH03KM4102", "Honda Activa", "Bike", 550, false);
        long city = addVehicle(c, "MH01KM4103", "Honda City", "Car", 2400, false);
        addVehicle(c, "MH04KM4104", "Maruti Eeco", "Van", 2200, false);
        addVehicle(c, "MH02KM4105", "Royal Enfield Hunter", "Bike", 950, false);
        addVehicle(c, "MH03KM4106", "Tata Winger", "Van", 3400, true);
        long nexon = addVehicle(c, "MH01KM4107", "Tata Nexon", "Car", 2650, false);
        long asha = addCustomer(c, "Asha Demo", "9000000001", "DEMOASHA01");
        long kabir = addCustomer(c, "Kabir Demo", "9000000002", "DEMOKABIR02");
        addCustomer(c, "Meera Demo", "9000000003", "DEMOMEERA03");
        addRental(c, city, asha, "Asha Demo", today, today.plusDays(2), null, null, RentalStatus.RESERVED, 2400,
                500);
        addRental(c, bike, kabir, "Kabir Demo", today.minusDays(1), today.plusDays(1), today.minusDays(1), null,
                RentalStatus.ACTIVE, 550, 150);
        addRental(c, nexon, asha, "Asha Demo", today.minusDays(5), today.minusDays(3), today.minusDays(5),
                today.minusDays(2), RentalStatus.RETURNED, 2650, 500);
        try (Statement s = c.createStatement()) {
            s.executeUpdate("INSERT INTO app_meta VALUES ('seed','1')");
        }
    }

    private static long addVehicle(Connection c, String plate, String model, String category, int rate, boolean bay)
            throws SQLException {
        try (PreparedStatement s = c.prepareStatement(
                "INSERT INTO vehicles (plate,model,category,daily_rate,in_service_bay) VALUES (?,?,?,?,?)",
                Statement.RETURN_GENERATED_KEYS)) {
            s.setString(1, plate);
            s.setString(2, model);
            s.setString(3, category);
            s.setBigDecimal(4, BigDecimal.valueOf(rate));
            s.setBoolean(5, bay);
            return Registers.generatedId(s);
        }
    }

    private static long addCustomer(Connection c, String name, String phone, String licence) throws SQLException {
        try (PreparedStatement s = c.prepareStatement(
                "INSERT INTO customers (full_name,phone,licence) VALUES (?,?,?)",
                Statement.RETURN_GENERATED_KEYS)) {
            s.setString(1, name);
            s.setString(2, phone);
            s.setString(3, licence);
            return Registers.generatedId(s);
        }
    }

    private static void addRental(Connection c, long vehicle, long customer, String name, LocalDate start,
            LocalDate due, LocalDate pickup, LocalDate returned, RentalStatus state, int rate, int premium)
            throws SQLException {
        try (PreparedStatement s = c.prepareStatement(
                """
                        INSERT INTO rentals (vehicle_id, customer_id, customer_name, start_date, due_date, picked_up,
                                              returned_on, rental_state, booked_rate, late_premium) VALUES (?,?,?,?,?,?,?,?,?,?)
                        """)) {
            s.setLong(1, vehicle);
            s.setLong(2, customer);
            s.setString(3, name);
            s.setObject(4, start);
            s.setObject(5, due);
            s.setObject(6, pickup);
            s.setObject(7, returned);
            s.setString(8, state.name());
            s.setInt(9, rate);
            s.setInt(10, premium);
            s.executeUpdate();
        }
    }
}

