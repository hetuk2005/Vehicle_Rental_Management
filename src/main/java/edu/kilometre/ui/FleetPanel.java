package edu.kilometre.ui;

import edu.kilometre.model.*;
import edu.kilometre.service.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import javax.swing.JButton;
import static edu.kilometre.ui.Style.*;

final class FleetPanel extends RegisterPanel<Vehicle> {
    private LocalDate from, due;
    private final JButton dates;
    private final JButton clear;

    FleetPanel(DeskFrame desk) {
        super(desk, "Fleet board", "Add vehicle", () -> Forms.vehicle(desk, null),
                new String[] { "All types", "Car", "Bike", "Van" }, new Column("Vehicle", String.class, 145),
                new Column("Registration", String.class, 120), new Column("Type", String.class, 52),
                new Column("Today", String.class, 104), new Column("Daily rate", BigDecimal.class, 83));
        dates = button("Find dates", Kind.SECONDARY, () -> Forms.availability(desk, this, from, due));
        clear = button("Clear dates", Kind.SECONDARY, () -> range(null, null));
        clear.setVisible(false);
        tools.add(dates);
        tools.add(clear);
    }

    void range(LocalDate start, LocalDate end) {
        from = start;
        due = end;
        clear.setVisible(start != null);
        dates.setText(start == null ? "Find dates" : "Edit dates");
        render();
    }

    @Override
    void clearFilters() {
        super.clearFilters();
        range(null, null);
    }

    List<Vehicle> records(DeskSnapshot data) {
        return data.vehicles();
    }

    long id(Vehicle v) {
        return v.id();
    }

    Object[] values(Vehicle v, DeskSnapshot data) {
        return new Object[] { v.model(), v.plate(), v.category(),
                Availability.today(v, data.rentals(), data.today()), v.dailyRate() };
    }

    String filterValue(Vehicle v) {
        return v.category();
    }

    boolean include(Vehicle v, DeskSnapshot data) {
        return from == null || Availability.canReserve(v, data.rentals(), from, due, data.today());
    }

    String summary(DeskSnapshot data) {
        if (from != null)
            return "Available from " + DATE.format(from) + " to " + DATE.format(due);
        long ready = data.vehicles().stream()
                .filter(v -> Availability.today(v, data.rentals(), data.today()).equals("Ready")).count();
        return ready + " ready today out of " + data.vehicles().size() + " vehicles";
    }

    void detail(Vehicle v, DeskSnapshot data) {
        slip.title("Vehicle slip", v.model());
        slip.field("Registration", v.plate());
        slip.field("At the counter", Availability.today(v, data.rentals(), data.today()));
        slip.amount("Daily hire", Receipt.money(v.dailyRate()));
        slip.field("Late premium per extra day", Receipt.money(v.latePremium()));
        JButton book = slip.action("Reserve vehicle", true, () -> Forms.reservation(desk, v, from, due));
        book.setEnabled(!v.inServiceBay() && !data.customers().isEmpty());
        if (!book.isEnabled())
            book.setToolTipText(
                    v.inServiceBay() ? "Release this vehicle from service first." : "Register a customer first.");
        slip.action("Manage vehicle", false, () -> Forms.vehicle(desk, v));
    }
}

