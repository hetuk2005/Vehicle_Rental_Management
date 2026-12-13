package edu.kilometre.ui;

import javax.swing.*;
import java.awt.*;
import static edu.kilometre.ui.Style.*;

/** The docket beside each register follows the current selection. */
final class Slip extends JPanel {
    private final JPanel items = panel(null, TEAL);

    Slip() {
        super(new BorderLayout());
        setBackground(TEAL);
        items.setLayout(new BoxLayout(items, BoxLayout.Y_AXIS));
        items.setBorder(BorderFactory.createEmptyBorder(18, 20, 18, 20));
        JScrollPane scroll = new JScrollPane(items);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().setBackground(TEAL);
        scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        add(scroll);
        setPreferredSize(new Dimension(280, 200));
    }

    void clear() {
        items.removeAll();
    }

    void finish() {
        items.add(Box.createVerticalGlue());
        items.revalidate();
        items.repaint();
    }

    private void addItem(JComponent item) {
        item.setAlignmentX(LEFT_ALIGNMENT);
        if (item instanceof JLabel) {
            item.setMaximumSize(new Dimension(Integer.MAX_VALUE, item.getPreferredSize().height));
        }
        items.add(item);
    }

    private void gap(int px) {
        items.add(Box.createVerticalStrut(px));
    }

    void title(String type, String heading) {
        addItem(label(type, BOLD.deriveFont(13f), TICKET));
        gap(7);
        JTextArea name = new JTextArea(heading);
        name.setFont(DISPLAY.deriveFont(27f));
        name.setForeground(PAPER);
        name.setBackground(TEAL);
        name.setLineWrap(true);
        name.setWrapStyleWord(true);
        name.setEditable(false);
        name.setFocusable(false);
        name.setBorder(null);
        // Supply a real wrapping measure before BoxLayout computes the text area's first size.
        name.setSize(new Dimension(235, Short.MAX_VALUE));
        Dimension measured = name.getPreferredSize();
        name.setMaximumSize(new Dimension(Integer.MAX_VALUE, measured.height));
        addItem(name);
        gap(13);
        addItem(line(mix(TEAL, PAPER, .32)));
        gap(13);
    }

    void field(String name, String value) {
        addItem(label(name, BODY.deriveFont(12f), MINT));
        gap(1);
        JLabel detail = label(value, BOLD, PAPER);
        detail.setToolTipText(value);
        addItem(detail);
        gap(10);
    }

    void amount(String title, String value) {
        addItem(label(title, BODY.deriveFont(12f), MINT));
        addItem(label(value, DISPLAY.deriveFont(31f), TICKET));
        gap(10);
    }

    JButton action(String title, boolean primary, Runnable action) {
        JButton b = button(title, primary ? Kind.PRIMARY : Kind.ON_DARK, action);
        b.setMaximumSize(new Dimension(Integer.MAX_VALUE, b.getPreferredSize().height));
        addItem(b);
        gap(7);
        return b;
    }
}

