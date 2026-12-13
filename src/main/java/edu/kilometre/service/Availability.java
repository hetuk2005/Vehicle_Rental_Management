package edu.kilometre.service;

import edu.kilometre.model.*;
import java.time.LocalDate;
import java.util.List;

public final class Availability {
    private Availability() {
    }

    public static boolean canReserve(Vehicle vehicle, List<Rental> rentals, LocalDate start, LocalDate due,
            LocalDate today) {
        if (vehicle.inServiceBay())
            return false;
        for (Rental rental : rentals) {
            if (rental.vehicleId() != vehicle.id())
                continue;
            if (rental.status() == RentalStatus.ACTIVE && !rental.due().isAfter(today))
                return false;
            if (rental.status() != RentalStatus.RESERVED && rental.status() != RentalStatus.ACTIVE)
                continue;
            // Half-open periods allow a handover on the previous customer's due date.
            if (rental.start().isBefore(due) && start.isBefore(rental.due()))
                return false;
        }
        return true;
    }

    public static String today(Vehicle vehicle, List<Rental> rentals, LocalDate today) {
        if (vehicle.inServiceBay())
            return "In service";
        boolean reserved = false;
        for (Rental rental : rentals) {
            if (rental.vehicleId() != vehicle.id())
                continue;
            if (rental.status() == RentalStatus.ACTIVE)
                return "On hire";
            if (rental.status() == RentalStatus.RESERVED && !today.isBefore(rental.start())
                    && today.isBefore(rental.due()))
                reserved = true;
        }
        return reserved ? "Reserved today" : "Ready";
    }
}

