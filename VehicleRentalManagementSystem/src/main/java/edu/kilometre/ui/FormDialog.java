package edu.kilometre.ui;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.function.LongConsumer;
import static edu.kilometre.ui.Style.*;

/** Form values are captured on the EDT. JDBC and file work run in SwingWorker. */
final class FormDialog extends JDialog {
    @FunctionalInterface
    interface Capture {
        Callable<Long> read() throws Exception;
    }

    private final JPanel fields = panel(new GridBagLayout(), PAPER);
    private final JTextArea status = note("");
    private final JButton save, cancel;
    private JComponent first;
    private int row;
    private boolean busy;
    private Capture capture;
    private LongConsumer done;

    FormDialog(DeskFrame owner, String title, String action) {
        super(owner, title, true);
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        JPanel root = panel(new BorderLayout(0, 13), PAPER);
        root.setBorder(BorderFactory.createEmptyBorder(20, 24, 18, 24));
        setContentPane(root);
        root.add(label(title, DISPLAY.deriveFont(29f), INK), BorderLayout.NORTH);
        JScrollPane scroll = new JScrollPane(fields);
        scroll.setBorder(null);
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        root.add(scroll, BorderLayout.CENTER);
        JPanel footer = panel(new BorderLayout(0, 7), PAPER);
        status.setFont(BOLD.deriveFont(13f));
        status.setForeground(TEAL);
        status.setRows(2);
        status.getAccessibleContext().setAccessibleName("Form status");
        footer.add(status, BorderLayout.CENTER);
        JPanel buttons = panel(new FlowLayout(FlowLayout.RIGHT, 8, 0), PAPER);
        cancel = button("Close", Kind.SECONDARY, this::dismiss);
        save = button(action, Kind.PRIMARY, this::submit);
        buttons.add(cancel);
        buttons.add(save);
        footer.add(buttons, BorderLayout.SOUTH);
        root.add(footer, BorderLayout.SOUTH);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                dismiss();
            }
        });
        shortcut(getRootPane(), "ESCAPE", "close form", this::dismiss);
        getRootPane().setDefaultButton(save);
    }

    private static JTextArea note(String text) {
        JTextArea area = new JTextArea(text);
        area.setFont(BODY);
        area.setBackground(PAPER);
        area.setForeground(MUTED);
        area.setEditable(false);
        area.setFocusable(false);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setBorder(null);
        return area;
    }

    void noteText(String text) {
        JTextArea area = note(text);
        area.setColumns(34);
        area.setRows(Math.max(2, (text.length() + 45) / 46));
        place(area, 0, 2);
    }

    void field(String name, JComponent input) {
        JLabel label = label(name, BOLD.deriveFont(13f), INK);
        label.setLabelFor(input);
        input.getAccessibleContext().setAccessibleName(name);
        Style.field(input);
        if (first == null && input.isEnabled())
            first = input;
        place(label, 0, 1);
        place(input, 1, 1);
    }

    private void place(JComponent control, int column, int span) {
        GridBagConstraints g = new GridBagConstraints();
        g.gridx = column;
        g.gridy = row;
        g.gridwidth = span;
        g.weightx = column == 1 || span == 2 ? 1 : 0;
        g.fill = GridBagConstraints.HORIZONTAL;
        g.anchor = GridBagConstraints.WEST;
        g.insets = new Insets(5, 0, 5, column == 0 && span == 1 ? 14 : 0);
        fields.add(control, g);
        if (column == 1 || span == 2)
            row++;
    }

    void open(Capture capture, LongConsumer done) {
        this.capture = capture;
        this.done = done;
        pack();
        Dimension screen = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds().getSize();
        setSize(Math.min(510, screen.width - 22), Math.min(getPreferredSize().height + 12, screen.height - 36));
        setLocationRelativeTo(getOwner());
        if (first != null)
            SwingUtilities.invokeLater(() -> first.requestFocusInWindow());
        setVisible(true);
    }

    private void dismiss() {
        if (!busy)
            dispose();
    }

    private void submit() {
        if (busy)
            return;
        Callable<Long> task;
        try {
            task = capture.read();
        } catch (Exception ex) {
            problem(ex);
            return;
        }
        busy = true;
        save.setEnabled(false);
        cancel.setEnabled(false);
        status.setText("Working…");
        enabledFields(false);
        new SwingWorker<Long, Void>() {
            @Override
            protected Long doInBackground() throws Exception {
                return task.call();
            }

            @Override
            protected void done() {
                busy = false;
                try {
                    long result = get();
                    dispose();
                    FormDialog.this.done.accept(result);
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    problem(ex);
                } catch (ExecutionException ex) {
                    problem(ex.getCause());
                }
            }
        }.execute();
    }

    private void enabledFields(boolean enabled) {
        for (Component item : fields.getComponents()) {
            if (item instanceof JTextField || item instanceof JComboBox<?> || item instanceof JCheckBox)
                item.setEnabled(enabled);
        }
    }

    private void problem(Throwable cause) {
        busy = false;
        enabledFields(true);
        save.setEnabled(true);
        cancel.setEnabled(true);
        String explanation = cause.getMessage();
        status.setText(
                explanation == null ? "The operation failed. Review the values and try again." : explanation);
        status.getAccessibleContext().setAccessibleDescription(status.getText());
    }
}

