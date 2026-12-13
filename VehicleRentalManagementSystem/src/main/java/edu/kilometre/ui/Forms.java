package edu.kilometre.ui;

import edu.kilometre.model.*;
import edu.kilometre.service.*;
import javax.swing.*;
import javax.swing.event.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.*;
import java.awt.print.PrinterException;
import java.io.File;
import java.math.BigDecimal;
import java.nio.file.*;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.concurrent.ExecutionException;
import static edu.kilometre.ui.Style.*;

final class Forms {
    private Forms() {
    }

    private static LocalDate date(JTextField field) throws RentalException {
        try {
            return LocalDate.parse(field.getText().strip());
        } catch (DateTimeParseException ex) {
            throw new RentalException("Enter dates as YYYY-MM-DD, for example 2027-03-08.");
        }
    }

    private static BigDecimal rate(JTextField field) throws RentalException {
        try {
            return new BigDecimal(field.getText().strip());
        } catch (NumberFormatException ex) {
            throw new RentalException("Enter a numeric daily rate, for example 1800.00.");
        }
    }

    static void vehicle(DeskFrame desk, Vehicle current) {
        boolean add = current == null;
        FormDialog dialog = new FormDialog(desk, add ? "Add vehicle" : "Manage vehicle",
                add ? "Add vehicle" : "Save changes");
        JTextField model = new JTextField(18), plate = new JTextField(18),
                amount = new JTextField(add ? "" : current.dailyRate().toPlainString());
        JComboBox<String> type = new JComboBox<>(new String[] { "Car", "Bike", "Van" });
        JCheckBox bay = new JCheckBox("In service bay", !add && current.inServiceBay());
        bay.setBackground(PAPER);
        if (add) {
            dialog.field("Model", model);
            dialog.field("Registration", plate);
            dialog.field("Category", type);
        } else
            dialog.noteText(current.model() + "  /  " + current.plate());
        dialog.field("Daily rate (INR)", amount);
        if (!add) {
            dialog.field("Availability", bay);
            dialog.noteText(
                    "The new rate applies to future reservations. Release all open rentals before putting the vehicle into service.");
        }
        dialog.open(() -> {
            BigDecimal value = rate(amount);
            String name = model.getText(), number = plate.getText(), cat = (String) type.getSelectedItem();
            boolean service = bay.isSelected();
            return () -> {
                if (add)
                    return desk.service.addVehicle(number, name, cat, value);
                desk.service.updateVehicle(current.id(), value, service);
                return current.id();
            };
        }, id -> desk.saved(DeskFrame.Page.FLEET, id, add ? "Vehicle added." : "Vehicle updated."));
    }

    static void customer(DeskFrame desk, Customer current) {
        boolean add = current == null;
        FormDialog dialog = new FormDialog(desk, add ? "Register customer" : "Edit customer",
                add ? "Register customer" : "Save changes");
        JTextField name = new JTextField(add ? "" : current.name(), 18);
        JTextField phone = new JTextField(add ? "" : current.phone(), 18);
        JTextField licence = new JTextField(add ? "" : current.licence(), 18);
        dialog.field("Full name", name);
        dialog.field("Phone (10 digits)", phone);
        dialog.field("Driving licence", licence);
        dialog.open(() -> {
            String fullName = name.getText(), number = phone.getText(), proof = licence.getText();
            return () -> {
                if (add)
                    return desk.service.addCustomer(fullName, number, proof);
                desk.service.updateCustomer(current.id(), fullName, number, proof);
                return current.id();
            };
        }, id -> desk.saved(DeskFrame.Page.CUSTOMERS, id, add ? "Customer registered." : "Customer updated."));
    }

    static void availability(DeskFrame desk, FleetPanel fleet, LocalDate from, LocalDate to) {
        LocalDate today = desk.service.today();
        FormDialog d = new FormDialog(desk, "Find available vehicles", "Show available");
        JTextField start = new JTextField((from == null ? today : from).toString());
        JTextField due = new JTextField((to == null ? today.plusDays(1) : to).toString());
        d.noteText(
                "Enter pickup and due dates in YYYY-MM-DD format. A vehicle can be handed over again on its due date.");
        d.field("Pickup date", start);
        d.field("Due date", due);
        LocalDate[] chosen = new LocalDate[2];
        d.open(() -> {
            chosen[0] = date(start);
            chosen[1] = date(due);
            Pricing.checkDates(chosen[0], chosen[1]);
            if (chosen[0].isBefore(desk.service.today()))
                throw new RentalException("Choose today or a later pickup date.");
            return () -> 0L;
        }, ignored -> fleet.range(chosen[0], chosen[1]));
    }

    static void reservation(DeskFrame desk, Vehicle vehicle, LocalDate from, LocalDate to) {
        LocalDate startValue = from == null ? desk.service.today() : from;
        LocalDate dueValue = to == null ? startValue.plusDays(1) : to;
        FormDialog d = new FormDialog(desk, "Reserve vehicle", "Confirm reservation");
        d.noteText(
                vehicle.model() + "  /  " + vehicle.plate() + "\nDaily hire " + Receipt.money(vehicle.dailyRate()));
        JComboBox<Customer> customer = new JComboBox<>(desk.snapshot().customers().toArray(Customer[]::new));
        JTextField start = new JTextField(startValue.toString()), due = new JTextField(dueValue.toString());
        JLabel quote = label("", BOLD, TEAL);
        d.field("Driver", customer);
        d.field("Pickup (YYYY-MM-DD)", start);
        d.field("Due (YYYY-MM-DD)", due);
        d.field("Booked hire", quote);
        Runnable preview = () -> {
            try {
                LocalDate a = date(start), b = date(due);
                Charge price = b.equals(a.plusDays(1)) ? Pricing.quote(vehicle, a) : Pricing.quote(vehicle, a, b);
                quote.setText(price.bookedDays() + (price.bookedDays() == 1 ? " day  /  " : " days  /  ")
                        + Receipt.money(price.total()));
            } catch (RentalException | java.time.DateTimeException ex) {
                quote.setText("Enter a valid date range.");
            }
        };
        DocumentListener watch = new DocumentListener() {
            public void insertUpdate(DocumentEvent e) {
                preview.run();
            }

            public void removeUpdate(DocumentEvent e) {
                preview.run();
            }

            public void changedUpdate(DocumentEvent e) {
                preview.run();
            }
        };
        start.getDocument().addDocumentListener(watch);
        due.getDocument().addDocumentListener(watch);
        preview.run();
        d.noteText("The booked period is charged in full. Each extra day costs the agreed daily rate plus "
                + Receipt.money(vehicle.latePremium()) + ".");
        d.open(() -> {
            Customer selected = (Customer) customer.getSelectedItem();
            if (selected == null)
                throw new RentalException("Register a customer first.");
            LocalDate a = date(start), b = date(due);
            return () -> desk.service.reserve(vehicle.id(), selected.id(), a, b, vehicle.dailyRate());
        }, id -> desk.saved(DeskFrame.Page.RENTALS, id, "Reservation created."));
    }

    static void transition(DeskFrame desk, Rental rental, RentalStatus target) {
        String verb = switch (target) {
        case ACTIVE -> "Record pickup";
        case RETURNED -> "Record return";
        default -> "Cancel reservation";
        };
        FormDialog d = new FormDialog(desk, verb, verb);
        d.noteText(rental.reference() + "  /  " + rental.model() + "\n" + rental.customerName() + "  /  "
                + rental.plate());
        if (target == RentalStatus.RETURNED) {
            try {
                Charge bill = Pricing.invoice(rental, desk.service.today());
                d.field("Return date", label(DATE.format(desk.service.today()), BOLD, INK));
                d.field("Booked hire", label(Receipt.money(bill.hire()), BOLD, INK));
                d.field("Late hire + premium",
                        label(Receipt.money(bill.lateHire().add(bill.premium())), BOLD, INK));
                d.field("Total due", label(Receipt.money(bill.total()), BOLD, TEAL));
            } catch (RentalException ex) {
                desk.error(ex.getMessage());
                return;
            }
        } else if (target == RentalStatus.ACTIVE)
            d.noteText("Confirm that the driver is taking the keys today.");
        else
            d.noteText("Cancelling releases the booking dates. The cancelled record stays in the rental register.");
        d.open(() -> () -> {
            switch (target) {
            case ACTIVE -> desk.service.pickUp(rental.id());
            case RETURNED -> desk.service.returnVehicle(rental.id());
            case CANCELLED -> desk.service.cancel(rental.id());
            default -> throw new IllegalStateException("Unsupported action.");
            }
            return rental.id();
        }, id -> desk.saved(DeskFrame.Page.RENTALS, id,
                "Rental updated to " + target.toString().toLowerCase(java.util.Locale.ROOT) + "."));
    }

    static void invoice(DeskFrame desk, Rental rental) {
        String content;
        try {
            content = Receipt.text(rental);
        } catch (RentalException ex) {
            desk.error(ex.getMessage());
            return;
        }
        JDialog d = new JDialog(desk, "Invoice " + rental.reference(), true);
        d.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        JPanel body = panel(new BorderLayout(0, 12), PAPER);
        body.setBorder(BorderFactory.createEmptyBorder(18, 20, 16, 20));
        JTextArea receipt = new JTextArea(content, 19, 49);
        receipt.setEditable(false);
        receipt.setFont(MONO);
        receipt.setForeground(INK);
        receipt.setBackground(SOFT);
        receipt.setBorder(PAD);
        receipt.setCaretPosition(0);
        receipt.getAccessibleContext().setAccessibleName("Final rental invoice");
        body.add(new JScrollPane(receipt), BorderLayout.CENTER);
        JPanel actions = panel(new FlowLayout(FlowLayout.RIGHT, 7, 0), PAPER);
        actions.add(button("Close", Kind.SECONDARY, d::dispose));
        actions.add(button("Print", Kind.SECONDARY, () -> {
            try {
                receipt.print();
            } catch (PrinterException ex) {
                JOptionPane.showMessageDialog(d, ex.getMessage(), "Printer", JOptionPane.ERROR_MESSAGE);
            }
        }));
        actions.add(button("Save as text", Kind.PRIMARY, () -> saveInvoice(d, rental, content)));
        body.add(actions, BorderLayout.SOUTH);
        d.setContentPane(body);
        d.pack();
        shortcut(d.getRootPane(), "ESCAPE", "close invoice", d::dispose);
        d.setLocationRelativeTo(desk);
        d.setVisible(true);
    }

    private static void saveInvoice(JDialog parent, Rental rental, String content) {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Save rental invoice");
        chooser.setFileFilter(new FileNameExtensionFilter("Text files (*.txt)", "txt"));
        chooser.setSelectedFile(new File("Invoice-" + rental.reference() + ".txt"));
        if (chooser.showSaveDialog(parent) != JFileChooser.APPROVE_OPTION)
            return;
        Path chosen = chooser.getSelectedFile().toPath();
        Path target = chosen.getFileName().toString().toLowerCase(java.util.Locale.ROOT).endsWith(".txt") ? chosen
                : chosen.resolveSibling(chosen.getFileName() + ".txt");
        if (Files.exists(target) && JOptionPane.showConfirmDialog(parent, "Replace the existing file?",
                "Save invoice", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION)
            return;
        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() throws Exception {
                Receipt.save(target, content);
                return null;
            }

            @Override
            protected void done() {
                try {
                    get();
                    JOptionPane.showMessageDialog(parent, "Invoice saved to " + target.toAbsolutePath());
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                } catch (ExecutionException ex) {
                    JOptionPane.showMessageDialog(parent, "Could not save the invoice. Choose a writable folder.",
                            "Save invoice", JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }
}

