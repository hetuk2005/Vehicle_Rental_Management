package edu.kilometre.model;

import java.math.BigDecimal;
import java.time.LocalDate;

public record Rental(long id, long vehicleId, long customerId, String model, String plate, String customerName,
        LocalDate start, LocalDate due, LocalDate pickedUp, LocalDate returnedOn, RentalStatus status,
        BigDecimal bookedRate, BigDecimal latePremium) {
    public String reference() {
        return "R-" + String.format(java.util.Locale.ROOT, "%04d", id);
    }
}

