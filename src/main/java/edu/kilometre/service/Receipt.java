package edu.kilometre.service;

import edu.kilometre.model.*;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.text.NumberFormat;
import java.util.Locale;

public final class Receipt {
    private Receipt() {
    }

    public static String money(BigDecimal value) {
        NumberFormat format = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("en-IN"));
        format.setMinimumFractionDigits(0);
        format.setMaximumFractionDigits(2);
        return format.format(value);
    }

    public static String text(Rental rental) throws RentalException {
        if (rental.status() != RentalStatus.RETURNED)
            throw new RentalException("Return the vehicle before issuing its final invoice.");
        Charge bill = Pricing.invoice(rental, rental.returnedOn());
        return """
                Kilometre
                Vehicle rental invoice   %s

                Customer       %s
                Vehicle        %s
                Registration   %s

                Booked from    %s
                Due back       %s
                Picked up      %s
                Returned       %s

                Booked hire    %d day(s) × %s = %s
                Late hire      %d day(s) × %s = %s
                Late premium   %d day(s) × %s = %s

                Total due      %s
                """.formatted(rental.reference(), rental.customerName(), rental.model(), rental.plate(),
                rental.start(), rental.due(), rental.pickedUp(), rental.returnedOn(), bill.bookedDays(),
                money(rental.bookedRate()), money(bill.hire()), bill.lateDays(), money(rental.bookedRate()),
                money(bill.lateHire()), bill.lateDays(), money(rental.latePremium()), money(bill.premium()),
                money(bill.total()));
    }

    public static void save(Path target, String text) throws IOException {
        Path path = target.toAbsolutePath().normalize();
        Path temp = Files.createTempFile(path.getParent(), "invoice-", ".tmp");
        try {
            Files.writeString(temp, text, StandardCharsets.UTF_8);
            try {
                Files.move(temp, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException ex) {
                Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temp);
        }
    }
}

