package edu.kilometre.model;

import java.math.BigDecimal;

public final class Bike extends Vehicle {
    public Bike(long id, String plate, String model, BigDecimal rate, boolean inServiceBay) {
        super(id, plate, model, rate, inServiceBay);
    }

    @Override
    public String category() {
        return "Bike";
    }

    @Override
    public BigDecimal latePremium() {
        return BigDecimal.valueOf(150);
    }
}

