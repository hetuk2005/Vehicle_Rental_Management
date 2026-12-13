package edu.kilometre.service;

import edu.kilometre.model.*;
import java.time.LocalDate;
import java.util.List;

public record DeskSnapshot(List<Vehicle> vehicles, List<Customer> customers, List<Rental> rentals,
        LocalDate today) {
    public DeskSnapshot {
        vehicles = List.copyOf(vehicles);
        customers = List.copyOf(customers);
        rentals = List.copyOf(rentals);
    }
}

