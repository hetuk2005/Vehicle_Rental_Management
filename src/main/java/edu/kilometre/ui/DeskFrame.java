package edu.kilometre.ui;

import edu.kilometre.service.*;
import javax.swing.*;
import java.awt.*;
import java.time.format.DateTimeFormatter;
import java.util.EnumMap;
import java.util.Locale;
import java.util.concurrent.ExecutionException;
import static edu.kilometre.ui.Style.*;

public final class DeskFrame extends JFrame {
    enum Page {
        FLEET("Fleet"), RENTALS("Rentals"), CUSTOMERS("Customers");

        final String title;

        Page(String title) {
            this.title = title;
        }
    }

    final RentalService service;
    private final EnumMap<Page, RegisterPanel<?>> registers = new EnumMap<>(Page.class);
    private final EnumMap<Page, JButton> links = new EnumMap<>(Page.class);
    private final CardLayout cards = new CardLayout();
    private final JPanel content = new JPanel(cards);
    private final JLabel message = label("Opening register…", BODY.deriveFont(12f), MUTED);
    private final JLabel date = label("", BOLD.deriveFont(13f), MINT);
    private final Timer turnover;
    private Page current = Page.FLEET;
    private DeskSnapshot snapshot;
    private int request;

    public DeskFrame(RentalService service) {
        super("Kilometre | Vehicle Rental Management System");
        this.service = service;
        setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        JPanel root = panel(new BorderLayout(), PAPER);
        setContentPane(root);
        JPanel top = panel(new BorderLayout(15, 0), TEAL);
        top.setBorder(BorderFactory.createEmptyBorder(12, 25, 12, 25));
        JPanel name = panel(new FlowLayout(FlowLayout.LEFT, 0, 0), TEAL);
        name.add(label("Kilometre", DISPLAY.deriveFont(Font.BOLD, 31f), PAPER));
        top.add(name, BorderLayout.WEST);
        JPanel navigation = panel(new FlowLayout(FlowLayout.CENTER, 3, 0), TEAL);
        for (Page p : Page.values()) {
            JButton button = button(p.title, Kind.NAV, () -> navigate(p));
            button.setMnemonic(p.title.charAt(0));
            button.getAccessibleContext()
                    .setAccessibleDescription("Open the " + p.title.toLowerCase(Locale.ROOT) + " register");
            links.put(p, button);
            navigation.add(button);
        }
        date.setHorizontalAlignment(SwingConstants.LEFT);
        date.setPreferredSize(new Dimension(130, 22));
        top.add(navigation, BorderLayout.CENTER);
        top.add(date, BorderLayout.EAST);
        root.add(top, BorderLayout.NORTH);

        registers.put(Page.FLEET, new FleetPanel(this));
        registers.put(Page.RENTALS, new RentalsPanel(this));
        registers.put(Page.CUSTOMERS, new CustomersPanel(this));
        for (Page p : Page.values())
            content.add(registers.get(p), p.name());
        root.add(content, BorderLayout.CENTER);

        JPanel bottom = panel(new BorderLayout(8, 0), MINT);
        bottom.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, RULE),
                BorderFactory.createEmptyBorder(4, 25, 4, 20)));
        bottom.add(message, BorderLayout.CENTER);
        JButton refresh = button("Refresh", Kind.SECONDARY, () -> refresh("Register refreshed."));
        refresh.setBorder(BorderFactory.createEmptyBorder(5, 11, 5, 11));
        refresh.setToolTipText("Refresh records (F5)");
        bottom.add(refresh, BorderLayout.EAST);
        root.add(bottom, BorderLayout.SOUTH);
        shortcut(getRootPane(), "F5", "refresh", () -> refresh("Register refreshed."));
        shortcut(getRootPane(), "control F", "find records", () -> registers.get(current).focusSearch());
        setMinimumSize(new Dimension(665, 510));
        Rectangle bounds = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        setSize(Math.min(1160, bounds.width), Math.min(745, bounds.height));
        setLocationRelativeTo(null);
        navigate(Page.FLEET);
        refresh("Register ready.");
        turnover = new Timer(60000, e -> {
            if (snapshot != null && !service.today().equals(snapshot.today()))
                refresh("Register updated for today.");
        });
        turnover.start();
    }

    DeskSnapshot snapshot() {
        return snapshot;
    }

    void navigate(Page page) {
        current = page;
        cards.show(content, page.name());
        for (Page p : Page.values()) {
            JButton link = links.get(p);
            link.putClientProperty("currentPage", p == page);
            link.repaint();
        }
    }

    void saved(Page page, long id, String feedback) {
        RegisterPanel<?> panel = registers.get(page);
        panel.clearFilters();
        panel.want(id);
        navigate(page);
        refresh(feedback);
    }

    private void refresh(String feedback) {
        int generation = ++request;
        message.setText("Loading records…");
        new SwingWorker<DeskSnapshot, Void>() {
            @Override
            protected DeskSnapshot doInBackground() throws Exception {
                return service.snapshot();
            }

            @Override
            protected void done() {
                if (generation != request)
                    return;
                try {
                    snapshot = get();
                    date.setText(snapshot.today()
                            .format(DateTimeFormatter.ofPattern("EEE, dd MMM uuuu", Locale.ENGLISH)));
                    for (RegisterPanel<?> register : registers.values())
                        register.accept(snapshot);
                    message.setText(feedback);
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    message.setText("Refresh interrupted. Press F5 to retry.");
                } catch (ExecutionException ex) {
                    message.setText("Could not load records. Press F5 to retry.");
                    error(ex.getCause().getMessage());
                }
            }
        }.execute();
    }

    void error(String text) {
        JOptionPane.showMessageDialog(this, text, "Rental desk", JOptionPane.ERROR_MESSAGE);
    }

    public static void installStyle() {
        Style.install();
    }

    @Override
    public void dispose() {
        if (turnover != null)
            turnover.stop();
        super.dispose();
    }
}

