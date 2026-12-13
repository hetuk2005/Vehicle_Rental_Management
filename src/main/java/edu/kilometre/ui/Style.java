package edu.kilometre.ui;

import edu.kilometre.service.Receipt;
import javax.swing.*;
import javax.swing.border.Border;
import javax.swing.plaf.basic.BasicButtonUI;
import javax.swing.table.*;
import java.awt.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

final class Style {
    static final Color TEAL = new Color(0x123F43), MINT = new Color(0xE8F2EF), INK = new Color(0x172D30),
            TICKET = new Color(0xF6CC63);
    static final Color PAPER = Color.WHITE;
    static final Color RULE = mix(TEAL, PAPER, .78);
    static final Color MUTED = mix(INK, PAPER, .25);
    static final Color SOFT = mix(MINT, PAPER, .53);
    static final Color PALE = mix(MINT, TEAL, .13);
    static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd MMM uuuu", Locale.ENGLISH);
    static final Font BODY = new Font("Dialog", Font.PLAIN, 14);
    static final Font BOLD = BODY.deriveFont(Font.BOLD);
    static final Font DISPLAY = new Font("Serif", Font.PLAIN, 40);
    static final Font MONO = new Font(Font.MONOSPACED, Font.PLAIN, 14);
    static final Border PAD = BorderFactory.createEmptyBorder(8, 10, 8, 10);

    private Style() {
    }

    static Color mix(Color a, Color b, double shareB) {
        return new Color((int) (a.getRed() * (1 - shareB) + b.getRed() * shareB),
                (int) (a.getGreen() * (1 - shareB) + b.getGreen() * shareB),
                (int) (a.getBlue() * (1 - shareB) + b.getBlue() * shareB));
    }

    static void install() {
        for (String key : new String[] { "Label.font", "Button.font", "TextField.font", "ComboBox.font",
                "Table.font", "TableHeader.font", "CheckBox.font", "OptionPane.messageFont",
                "OptionPane.buttonFont", "MenuItem.font", "TextArea.font" }) {
            UIManager.put(key, BODY);
        }
        UIManager.put("Panel.background", PAPER);
        UIManager.put("Label.foreground", INK);
        UIManager.put("TextField.foreground", INK);
        UIManager.put("TextField.selectionBackground", PALE);
        UIManager.put("ComboBox.background", PAPER);
        UIManager.put("ComboBox.selectionBackground", TEAL);
        UIManager.put("ComboBox.selectionForeground", PAPER);
        UIManager.put("Table.focusCellHighlightBorder", BorderFactory.createLineBorder(TEAL, 2));
        UIManager.put("ScrollPane.border", BorderFactory.createEmptyBorder());
    }

    static JLabel label(String text, Font font, Color color) {
        JLabel label = new JLabel();
        label.putClientProperty("html.disable", true);
        label.setText(text);
        label.setFont(font);
        label.setForeground(color);
        return label;
    }

    static JPanel panel(LayoutManager layout, Color color) {
        JPanel panel = new JPanel(layout);
        panel.setBackground(color);
        return panel;
    }

    static JPanel line(Color color) {
        JPanel line = panel(null, color);
        line.setPreferredSize(new Dimension(1, 1));
        line.setMaximumSize(new Dimension(Integer.MAX_VALUE, 1));
        return line;
    }

    enum Kind {
        PRIMARY, SECONDARY, NAV, ON_DARK
    }

    static JButton button(String text, Kind kind, Runnable action) {
        JButton button = new DeskButton(text, kind);
        button.addActionListener(e -> action.run());
        return button;
    }

    private static final class DeskButton extends JButton {
        private final Kind kind;

        DeskButton(String text, Kind kind) {
            super(text);
            this.kind = kind;
            setUI(new BasicButtonUI());
            setContentAreaFilled(false);
            setOpaque(false);
            setFocusPainted(false);
            setBorderPainted(false);
            setRolloverEnabled(true);
            setFont(BOLD);
            setBorder(BorderFactory.createEmptyBorder(10, 14, 10, 14));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D p = (Graphics2D) g.create();
            p.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            boolean selected = Boolean.TRUE.equals(getClientProperty("currentPage"));
            boolean dark = kind == Kind.NAV || kind == Kind.ON_DARK;
            Color fill = switch (kind) {
            case PRIMARY -> TICKET;
            case SECONDARY -> PAPER;
            case NAV -> selected ? MINT : TEAL;
            case ON_DARK -> TEAL;
            };
            if (getModel().isPressed())
                fill = mix(fill, dark ? PAPER : INK, .18);
            else if (getModel().isRollover())
                fill = mix(fill, dark && !selected ? PAPER : TEAL, .12);
            if (!isEnabled())
                fill = PALE;
            Color text = !isEnabled() ? MUTED : dark && !selected ? PAPER : INK;
            setForeground(text);
            p.setColor(fill);
            p.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 7, 7);
            if (kind == Kind.SECONDARY || kind == Kind.ON_DARK) {
                p.setColor(kind == Kind.ON_DARK ? PALE : RULE);
                p.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 7, 7);
            }
            if (isFocusOwner()) {
                p.setColor(dark && !selected ? TICKET : TEAL);
                p.setStroke(new BasicStroke(2f));
                p.drawRoundRect(3, 3, getWidth() - 7, getHeight() - 7, 5, 5);
            }
            p.dispose();
            super.paintComponent(g);
        }
    }

    static void field(JComponent component) {
        component.setFont(BODY);
        component.setMinimumSize(new Dimension(64, 36));
        if (component instanceof JTextField field) {
            field.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(RULE), PAD));
            field.addFocusListener(new java.awt.event.FocusAdapter() {
                @Override
                public void focusGained(java.awt.event.FocusEvent e) {
                    outline(TEAL);
                }

                @Override
                public void focusLost(java.awt.event.FocusEvent e) {
                    outline(RULE);
                }

                private void outline(Color color) {
                    field.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(color), PAD));
                }
            });
        }
    }

    static String display(Object value) {
        if (value instanceof LocalDate date)
            return DATE.format(date);
        if (value instanceof BigDecimal money)
            return Receipt.money(money);
        return value == null ? "" : value.toString();
    }

    static void table(JTable table) {
        table.setRowHeight(43);
        table.setFont(BODY);
        table.setFillsViewportHeight(true);
        table.setBackground(PAPER);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setShowHorizontalLines(true);
        table.setShowVerticalLines(false);
        table.setGridColor(RULE);
        table.setIntercellSpacing(new Dimension(0, 1));
        table.setAutoCreateRowSorter(true);
        table.getTableHeader().setReorderingAllowed(false);
        table.getTableHeader().setPreferredSize(new Dimension(0, 36));
        TableCellRenderer header = table.getTableHeader().getDefaultRenderer();
        table.getTableHeader().setDefaultRenderer((t, v, selected, focus, row, col) -> {
            Component c = header.getTableCellRendererComponent(t, v, selected, focus, row, col);
            if (c instanceof JLabel label) {
                label.setFont(BOLD.deriveFont(13f));
                label.setForeground(TEAL);
                label.setBackground(MINT);
                label.setHorizontalAlignment(t.getColumnClass(t.convertColumnIndexToModel(col)) == BigDecimal.class
                        ? SwingConstants.RIGHT
                        : SwingConstants.LEFT);
                label.setBorder(BorderFactory.createEmptyBorder(0, 9, 0, 10));
            }
            return c;
        });
        DefaultTableCellRenderer cell = new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable t, Object value, boolean selected, boolean focus,
                    int row, int col) {
                super.getTableCellRendererComponent(t, "", selected, focus, row, col);
                putClientProperty("html.disable", true);
                setText(display(value));
                setToolTipText(null);
                setFont(col == 0 ? BOLD : BODY);
                setForeground(INK);
                setBackground(selected ? PALE : (row % 2 == 0 ? PAPER : SOFT));
                setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createMatteBorder(0, selected && col == 0 ? 3 : 0, 0, 0, TEAL),
                        BorderFactory.createEmptyBorder(0, selected && col == 0 ? 6 : 9, 0, 5)));
                if (focus)
                    setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(TEAL),
                            BorderFactory.createEmptyBorder(0, 7, 0, 3)));
                setHorizontalAlignment(value instanceof BigDecimal ? RIGHT : LEFT);
                return this;
            }
        };
        for (Class<?> type : new Class<?>[] { Object.class, String.class, BigDecimal.class, LocalDate.class,
                Long.class }) {
            table.setDefaultRenderer(type, cell);
        }
    }

    static void shortcut(JComponent component, String keys, String name, Runnable action) {
        component.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(keys), name);
        component.getActionMap().put(name, new AbstractAction() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                action.run();
            }
        });
    }
}

