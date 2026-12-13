package edu.kilometre.model;

import java.math.BigDecimal;

/** Shared identity and tariff of a rental vehicle. The category supplies its late premium. */
public abstract class Vehicle {
    private final long id;
    private final String plate;
    private final String model;
    private final BigDecimal dailyRate;
    private final boolean inServiceBay;

    protected Vehicle(long id, String plate, String model, BigDecimal dailyRate, boolean inServiceBay) {
        this.id = id;
        this.plate = plate;
        this.model = model;
        this.dailyRate = dailyRate;
        this.inServiceBay = inServiceBay;
    }

    public abstract String category();

    public abstract BigDecimal latePremium();

    public final long id() {
        return id;
    }

    public final String plate() {
        return plate;
    }

    public final String model() {
        return model;
    }

    public final BigDecimal dailyRate() {
        return dailyRate;
    }

    public final boolean inServiceBay() {
        return inServiceBay;
    }

    public static Vehicle from(String type, long id, String plate, String model, BigDecimal rate,
            boolean inServiceBay) {
        return switch (type) {
        case "Car" -> new Car(id, plate, model, rate, inServiceBay);
        case "Bike" -> new Bike(id, plate, model, rate, inServiceBay);
        case "Van" -> new Van(id, plate, model, rate, inServiceBay);
        default -> throw new IllegalArgumentException("Unknown vehicle category: " + type);
        };
    }
}

