package edu.kilometre.ui;

import edu.kilometre.model.Customer;
import edu.kilometre.service.DeskSnapshot;
import java.util.List;

final class CustomersPanel extends RegisterPanel<Customer> {
    CustomersPanel(DeskFrame desk) {
        super(desk, "Customer register", "Register customer", () -> Forms.customer(desk, null),
                new String[] { "All customers" }, new Column("Customer", String.class, 170),
                new Column("Phone", String.class, 110), new Column("Driving licence", String.class, 160));
        filter.setVisible(false);
    }

    List<Customer> records(DeskSnapshot data) {
        return data.customers();
    }

    long id(Customer c) {
        return c.id();
    }

    Object[] values(Customer c, DeskSnapshot data) {
        return new Object[] { c.name(), c.phone(), c.licence() };
    }

    String filterValue(Customer c) {
        return "";
    }

    String summary(DeskSnapshot data) {
        return data.customers().size() + " registered drivers";
    }

    void detail(Customer c, DeskSnapshot data) {
        slip.title("Driver record", c.name());
        slip.field("Driving licence", c.licence());
        slip.field("Phone", c.phone());
        long total = data.rentals().stream().filter(r -> r.customerId() == c.id()).count();
        slip.field("Rental records", Long.toString(total));
        slip.action("Edit customer", true, () -> Forms.customer(desk, c));
    }
}

