package edu.kilometre.model;

import java.math.BigDecimal;

public final class Car extends Vehicle {
    public Car(long id, String plate, String model, BigDecimal rate, boolean inServiceBay) {
        super(id, plate, model, rate, inServiceBay);
    }

    @Override
    public String category() {
        return "Car";
    }

    @Override
    public BigDecimal latePremium() {
        return BigDecimal.valueOf(500);
    }
}

