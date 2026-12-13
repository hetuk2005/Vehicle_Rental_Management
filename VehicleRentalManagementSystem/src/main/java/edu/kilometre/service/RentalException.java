package edu.kilometre.service;

/** A recoverable problem the counter operator can act on. */
public class RentalException extends Exception {
    public RentalException(String message) {
        super(message);
    }

    public RentalException(String message, Throwable cause) {
        super(message, cause);
    }
}

