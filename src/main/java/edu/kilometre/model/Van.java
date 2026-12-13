package edu.kilometre.model;

import java.math.BigDecimal;

public final class Van extends Vehicle {
    public Van(long id, String plate, String model, BigDecimal rate, boolean inServiceBay) {
        super(id, plate, model, rate, inServiceBay);
    }

    @Override
    public String category() {
        return "Van";
    }

    @Override
    public BigDecimal latePremium() {
        return BigDecimal.valueOf(750);
    }
}

