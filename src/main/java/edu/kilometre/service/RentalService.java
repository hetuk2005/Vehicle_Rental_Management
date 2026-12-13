package edu.kilometre.service;

import edu.kilometre.data.*;
import edu.kilometre.model.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.*;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;

/** The only write entry point for the GUI. Business rules apply even if the view is stale. */
public final class RentalService {
    private final Database db;
    private final Clock clock;

    public RentalService(Database db, Clock clock) {
        this.db = db;
        this.clock = clock;
    }

    public LocalDate today() {
        return LocalDate.now(clock);
    }

    public DeskSnapshot snapshot() throws RentalException {
        return db.read(c -> new DeskSnapshot(Registers.vehicles(c), Registers.customers(c), Registers.rentals(c),
                today()));
    }

    public long addVehicle(String plate, String model, String category, BigDecimal rate) throws RentalException {
        String number = code(plate);
        String name = name(model, "vehicle model");
        if (!number.matches("[A-Z0-9]{6,16}"))
            throw new RentalException("Enter a registration with 6–16 letters or digits.");
        if (category == null || !List.of("Car", "Bike", "Van").contains(category))
            throw new RentalException("Choose a vehicle category.");
        BigDecimal amount = rate(rate);
        return db.write(c -> {
            try (PreparedStatement s = c.prepareStatement(
                    "INSERT INTO vehicles (plate, model, category, daily_rate) VALUES (?,?,?,?)",
                    Statement.RETURN_GENERATED_KEYS)) {
                s.setString(1, number);
                s.setString(2, name);
                s.setString(3, category);
                s.setBigDecimal(4, amount);
                return Registers.generatedId(s);
            }
        });
    }

    public void updateVehicle(long id, BigDecimal newRate, boolean inServiceBay) throws RentalException {
        BigDecimal amount = rate(newRate);
        db.write(c -> {
            Vehicle vehicle = lock(c, id);
            if (inServiceBay && !vehicle.inServiceBay() && !Registers.openRentals(c, id).isEmpty()) {
                throw new BookingConflictException(
                        "Finish or cancel every open rental before moving this vehicle into service.");
            }
            try (PreparedStatement s = c
                    .prepareStatement("UPDATE vehicles SET daily_rate=?, in_service_bay=? WHERE id=?")) {
                s.setBigDecimal(1, amount);
                s.setBoolean(2, inServiceBay);
                s.setLong(3, id);
                s.executeUpdate();
            }
            return null;
        });
    }

    public long addCustomer(String fullName, String phone, String licence) throws RentalException {
        return saveCustomer(null, fullName, phone, licence);
    }

    public void updateCustomer(long id, String fullName, String phone, String licence) throws RentalException {
        saveCustomer(id, fullName, phone, licence);
    }

    private long saveCustomer(Long id, String fullName, String phone, String licence) throws RentalException {
        String holder = name(fullName, "customer name");
        String mobile = phone == null ? "" : phone.strip();
        String number = code(licence);
        if (!mobile.matches("[0-9]{10}"))
            throw new RentalException("Enter a 10-digit phone number.");
        if (!number.matches("[A-Z0-9]{6,20}"))
            throw new RentalException("Enter a licence with 6–20 letters or digits.");
        return db.write(c -> {
            String query = id == null ? "INSERT INTO customers (full_name,phone,licence) VALUES (?,?,?)"
                    : "UPDATE customers SET full_name=?,phone=?,licence=? WHERE id=?";
            try (PreparedStatement s = c.prepareStatement(query, Statement.RETURN_GENERATED_KEYS)) {
                s.setString(1, holder);
                s.setString(2, mobile);
                s.setString(3, number);
                if (id == null)
                    return Registers.generatedId(s);
                s.setLong(4, id);
                if (s.executeUpdate() == 0)
                    throw new RentalException("This customer is no longer on file.");
                return id;
            }
        });
    }

    public long reserve(long vehicleId, long customerId, LocalDate start, LocalDate due) throws RentalException {
        return reserve(vehicleId, customerId, start, due, null);
    }

    /** If the caller displayed a quote, confirm the displayed rate under the same vehicle lock. */
    public long reserve(long vehicleId, long customerId, LocalDate start, LocalDate due, BigDecimal quotedRate)
            throws RentalException {
        Pricing.checkDates(start, due);
        return db.write(c -> {
            Vehicle vehicle = lock(c, vehicleId);
            if (quotedRate != null && quotedRate.compareTo(vehicle.dailyRate()) != 0) {
                throw new BookingConflictException(
                        "The daily rate has changed. Close this form, refresh the fleet and review the new quote.");
            }
            LocalDate today = today();
            if (start.isBefore(today))
                throw new RentalException("Choose today or a later pickup date.");
            Customer customer = Registers.customer(c, customerId);
            if (customer == null)
                throw new RentalException("Choose a registered customer.");
            if (!Availability.canReserve(vehicle, Registers.openRentals(c, vehicleId), start, due, today)) {
                throw new BookingConflictException(
                        "This vehicle is unavailable for those dates. Choose another vehicle or date range.");
            }
            try (PreparedStatement s = c.prepareStatement("""
                    INSERT INTO rentals (vehicle_id, customer_id, customer_name, start_date, due_date,
                                         rental_state, booked_rate, late_premium) VALUES (?,?,?,?,?,'RESERVED',?,?)
                    """, Statement.RETURN_GENERATED_KEYS)) {
                s.setLong(1, vehicleId);
                s.setLong(2, customerId);
                s.setString(3, customer.name());
                s.setObject(4, start);
                s.setObject(5, due);
                s.setBigDecimal(6, vehicle.dailyRate());
                s.setBigDecimal(7, vehicle.latePremium());
                return Registers.generatedId(s);
            }
        });
    }

    public void pickUp(long id) throws RentalException {
        change(id, RentalStatus.ACTIVE);
    }

    public void cancel(long id) throws RentalException {
        change(id, RentalStatus.CANCELLED);
    }

    public void returnVehicle(long id) throws RentalException {
        change(id, RentalStatus.RETURNED);
    }

    private void change(long rentalId, RentalStatus next) throws RentalException {
        db.write(c -> {
            Rental existing = Registers.rental(c, rentalId);
            if (existing == null)
                throw new RentalException("This rental could not be found.");
            lock(c, existing.vehicleId());
            // A second operator may have acted while we were waiting for the vehicle lock.
            Rental rental = Registers.rental(c, rentalId);
            LocalDate today = today();
            RentalStatus required = next == RentalStatus.RETURNED ? RentalStatus.ACTIVE : RentalStatus.RESERVED;
            if (rental.status() != required)
                throw new RentalException("This action requires a rental marked " + required + ".");
            LocalDate picked = rental.pickedUp();
            LocalDate returned = null;
            if (next == RentalStatus.ACTIVE) {
                if (today.isBefore(rental.start()) || !today.isBefore(rental.due())) {
                    throw new RentalException(
                            "Pickup is available from the start date until the day before the due date.");
                }
                if (Registers.openRentals(c, rental.vehicleId()).stream()
                        .anyMatch(r -> r.status() == RentalStatus.ACTIVE)) {
                    throw new BookingConflictException(
                            "Record the previous driver's return before handing over this vehicle.");
                }
                picked = today;
            } else if (next == RentalStatus.RETURNED) {
                Pricing.invoice(rental, today);
                returned = today;
            }
            try (PreparedStatement s = c
                    .prepareStatement("UPDATE rentals SET rental_state=?, picked_up=?, returned_on=? WHERE id=?")) {
                s.setString(1, next.name());
                s.setObject(2, picked);
                s.setObject(3, returned);
                s.setLong(4, rentalId);
                s.executeUpdate();
            }
            return null;
        });
    }

    private static Vehicle lock(Connection c, long id) throws SQLException, RentalException {
        Vehicle vehicle = Registers.lockVehicle(c, id);
        if (vehicle == null)
            throw new RentalException("This vehicle could not be found.");
        return vehicle;
    }

    private static String name(String value, String field) throws RentalException {
        String text = value == null ? "" : value.strip();
        if (text.length() < 2 || text.length() > 60 || text.chars().anyMatch(Character::isISOControl)) {
            throw new RentalException("Enter a " + field + " of 2–60 characters.");
        }
        return text;
    }

    private static String code(String value) {
        return value == null ? "" : value.strip().toUpperCase(Locale.ROOT).replaceAll("[\\s-]", "");
    }

    private static BigDecimal rate(BigDecimal value) throws RentalException {
        if (value == null || value.signum() <= 0 || value.compareTo(new BigDecimal("99999999.99")) > 0) {
            throw new RentalException("Enter a daily rate between ₹0.01 and ₹99,999,999.99.");
        }
        try {
            return value.setScale(2, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException ex) {
            throw new RentalException("Use at most two decimal places for the daily rate.", ex);
        }
    }
}

