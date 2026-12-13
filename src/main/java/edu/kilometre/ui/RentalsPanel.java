package edu.kilometre.ui;

import edu.kilometre.model.*;
import edu.kilometre.service.*;
import java.time.LocalDate;
import java.math.BigDecimal;
import java.util.List;
import static edu.kilometre.ui.Style.*;

final class RentalsPanel extends RegisterPanel<Rental> {
    RentalsPanel(DeskFrame desk) {
        super(desk, "Rental register", "Find a vehicle", () -> desk.navigate(DeskFrame.Page.FLEET),
                new String[] { "All states", "Reserved", "On hire", "Returned", "Cancelled" },
                new Column("Rental", String.class, 69), new Column("Customer", String.class, 110),
                new Column("Vehicle", String.class, 116), new Column("Due back", LocalDate.class, 111),
                new Column("State", String.class, 79));
    }

    List<Rental> records(DeskSnapshot data) {
        return data.rentals();
    }

    long id(Rental r) {
        return r.id();
    }

    Object[] values(Rental r, DeskSnapshot data) {
        return new Object[] { r.reference(), r.customerName(), r.model(), r.due(), r.status().toString() };
    }

    String searchText(Rental r) {
        return r.plate();
    }

    String filterValue(Rental r) {
        return r.status().toString();
    }

    String summary(DeskSnapshot data) {
        long active = data.rentals().stream().filter(r -> r.status() == RentalStatus.ACTIVE).count();
        long pending = data.rentals().stream().filter(r -> r.status() == RentalStatus.RESERVED).count();
        return pending + " reserved  /  " + active + " on hire";
    }

    void detail(Rental r, DeskSnapshot data) {
        slip.title("Rental " + r.reference(), r.customerName());
        slip.field("Vehicle", r.model() + "  /  " + r.plate());
        slip.field("Booked dates", DATE.format(r.start()) + " – " + DATE.format(r.due()));
        if (r.pickedUp() != null)
            slip.field("Picked up", DATE.format(r.pickedUp()));
        if (r.returnedOn() != null)
            slip.field("Returned", DATE.format(r.returnedOn()));
        if (r.status() == RentalStatus.CANCELLED) {
            slip.field("State", "Cancelled");
            return;
        }
        long days = java.time.temporal.ChronoUnit.DAYS.between(r.start(), r.due());
        BigDecimal total = r.bookedRate().multiply(BigDecimal.valueOf(days));
        String label = "Booked hire";
        if (r.pickedUp() != null) {
            try {
                total = Pricing.invoice(r, r.returnedOn() == null ? data.today() : r.returnedOn()).total();
                label = r.returnedOn() == null ? "If returned today" : "Final invoice";
            } catch (RentalException ex) {
                label = "Booked hire";
            }
        }
        slip.amount(label, Receipt.money(total));
        switch (r.status()) {
        case RESERVED -> {
            var pick = slip.action("Record pickup", true, () -> Forms.transition(desk, r, RentalStatus.ACTIVE));
            boolean inWindow = !data.today().isBefore(r.start()) && data.today().isBefore(r.due());
            pick.setEnabled(inWindow);
            if (!inWindow)
                pick.setToolTipText("Pickup must be within the booked dates.");
            slip.action("Cancel reservation", false, () -> Forms.transition(desk, r, RentalStatus.CANCELLED));
        }
        case ACTIVE -> slip.action("Record return", true, () -> Forms.transition(desk, r, RentalStatus.RETURNED));
        case RETURNED -> slip.action("Open invoice", true, () -> Forms.invoice(desk, r));
        case CANCELLED -> {
        }
        }
    }
}

