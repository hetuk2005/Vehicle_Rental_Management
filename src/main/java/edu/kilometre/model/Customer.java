package edu.kilometre.model;

public record Customer(long id, String name, String phone, String licence) {
    @Override
    public String toString() {
        return name + "  /  " + licence;
    }
}

