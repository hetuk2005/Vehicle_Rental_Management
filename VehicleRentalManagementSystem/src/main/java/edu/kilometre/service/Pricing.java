package edu.kilometre.service;

import edu.kilometre.model.Charge;
import edu.kilometre.model.Rental;
import edu.kilometre.model.Vehicle;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

public final class Pricing {
    private Pricing() {
    }

    /** The two-argument overload quotes a one-day hire. */
    public static Charge quote(Vehicle vehicle, LocalDate start) throws RentalException {
        if (start == null)
            throw new RentalException("Choose a pickup date.");
        return quote(vehicle, start, start.plusDays(1));
    }

    public static Charge quote(Vehicle vehicle, LocalDate start, LocalDate due) throws RentalException {
        checkDates(start, due);
        return calculate(vehicle.dailyRate(), vehicle.latePremium(), start, due, due);
    }

    public static Charge invoice(Rental rental, LocalDate actualReturn) throws RentalException {
        if (actualReturn == null || rental.pickedUp() == null || actualReturn.isBefore(rental.pickedUp())) {
            throw new RentalException("The return date must be on or after pickup.");
        }
        return calculate(rental.bookedRate(), rental.latePremium(), rental.start(), rental.due(), actualReturn);
    }

    public static void checkDates(LocalDate start, LocalDate due) throws RentalException {
        if (start == null || due == null || !due.isAfter(start)) {
            throw new RentalException("Choose a due date at least one day after the pickup date.");
        }
    }

    private static Charge calculate(BigDecimal rate, BigDecimal premium, LocalDate start, LocalDate due,
            LocalDate end) {
        long days = ChronoUnit.DAYS.between(start, due);
        long late = Math.max(0, ChronoUnit.DAYS.between(due, end));
        BigDecimal extraDays = BigDecimal.valueOf(late);
        return new Charge(days, late, rate.multiply(BigDecimal.valueOf(days)), rate.multiply(extraDays),
                premium.multiply(extraDays));
    }
}

