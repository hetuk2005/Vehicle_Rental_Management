package edu.kilometre.model;

import java.math.BigDecimal;

public record Charge(long bookedDays, long lateDays, BigDecimal hire, BigDecimal lateHire, BigDecimal premium) {
    public BigDecimal total() {
        return hire.add(lateHire).add(premium);
    }
}

