package edu.kilometre.model;

public enum RentalStatus {
    RESERVED("Reserved"), ACTIVE("On hire"), RETURNED("Returned"), CANCELLED("Cancelled");

    private final String label;

    RentalStatus(String label) {
        this.label = label;
    }

    @Override
    public String toString() {
        return label;
    }
}

