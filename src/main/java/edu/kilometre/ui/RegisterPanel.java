package edu.kilometre.ui;

import edu.kilometre.service.DeskSnapshot;
import javax.swing.*;
import javax.swing.event.*;
import javax.swing.table.AbstractTableModel;
import java.awt.*;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import static edu.kilometre.ui.Style.*;

abstract class RegisterPanel<T> extends JPanel {
    record Column(String title, Class<?> type, int width) {
    }

    record Row<T>(T item, Object[] values) {
    }

    final DeskFrame desk;
    final JTextField search = new JTextField(12);
    final JComboBox<String> filter;
    final JPanel tools = panel(new FlowLayout(FlowLayout.LEFT, 7, 0), PAPER);
    final Slip slip = new Slip();
    private final JLabel summary = label("Loading records…", BODY, MUTED);
    private final JLabel count = label(" ", BODY.deriveFont(12f), MUTED);
    private final JLabel empty = label("Loading records…", BODY, MUTED);
    private final CardLayout cards = new CardLayout();
    private final JPanel rowsArea = new JPanel(cards);
    private final Column[] columns;
    private final List<Row<T>> rows = new ArrayList<>();
    private final Model model = new Model();
    private final JTable table;
    private final JSplitPane split;
    private DeskSnapshot data;
    private boolean replacing;
    private long requestedId = -1;

    RegisterPanel(DeskFrame desk, String title, String action, Runnable addAction, String[] filters,
            Column... columns) {
        super(new BorderLayout(0, 13));
        this.desk = desk;
        this.columns = columns;
        filter = new JComboBox<>(filters);
        setBackground(PAPER);
        setBorder(BorderFactory.createEmptyBorder(19, 25, 9, 25));
        JPanel heading = panel(new BorderLayout(12, 0), PAPER);
        JPanel titles = panel(new GridLayout(0, 1, 0, 0), PAPER);
        // Give the heading its own natural height and keep the summary aligned to the grid.
        titles.setLayout(new BoxLayout(titles, BoxLayout.Y_AXIS));
        titles.add(label(title, DISPLAY, INK));
        titles.add(summary);
        heading.add(titles, BorderLayout.WEST);
        JPanel addBox = panel(new FlowLayout(FlowLayout.RIGHT, 0, 7), PAPER);
        addBox.add(button(action, Kind.SECONDARY, addAction));
        heading.add(addBox, BorderLayout.EAST);
        add(heading, BorderLayout.NORTH);

        JPanel left = panel(new BorderLayout(0, 12), PAPER);
        JLabel searchLabel = label("Search", BOLD.deriveFont(13f), INK);
        searchLabel.setLabelFor(search);
        field(search);
        search.getAccessibleContext().setAccessibleName("Search " + title);
        field(filter);
        filter.getAccessibleContext().setAccessibleName("Filter " + title);
        tools.add(searchLabel);
        tools.add(search);
        tools.add(filter);
        left.add(tools, BorderLayout.NORTH);

        table = new JTable(model);
        Style.table(table);
        table.getAccessibleContext().setAccessibleName(title);
        for (int i = 0; i < columns.length; i++)
            table.getColumnModel().getColumn(i).setPreferredWidth(columns[i].width());
        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createMatteBorder(1, 0, 1, 0, RULE));
        scroll.getViewport().setBackground(PAPER);
        rowsArea.add(scroll, "rows");
        JPanel emptyBox = panel(new GridBagLayout(), SOFT);
        empty.setHorizontalAlignment(SwingConstants.CENTER);
        emptyBox.add(empty);
        rowsArea.add(emptyBox, "empty");
        cards.show(rowsArea, "empty");
        left.add(rowsArea, BorderLayout.CENTER);
        left.add(count, BorderLayout.SOUTH);

        split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, left, slip);
        split.setUI(new javax.swing.plaf.basic.BasicSplitPaneUI());
        ((javax.swing.plaf.basic.BasicSplitPaneUI) split.getUI()).getDivider().setBackground(PAPER);
        ((javax.swing.plaf.basic.BasicSplitPaneUI) split.getUI()).getDivider().setBorder(null);
        split.setBorder(null);
        split.setContinuousLayout(true);
        split.setResizeWeight(1);
        split.setDividerSize(12);
        split.setBackground(PAPER);
        left.setMinimumSize(new Dimension(350, 150));
        slip.setMinimumSize(new Dimension(235, 135));
        add(split, BorderLayout.CENTER);
        addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                int direction = getWidth() >= 855 ? JSplitPane.HORIZONTAL_SPLIT : JSplitPane.VERTICAL_SPLIT;
                if (split.getOrientation() != direction)
                    split.setOrientation(direction);
                if (direction == JSplitPane.HORIZONTAL_SPLIT)
                    split.setDividerLocation(Math.max(360, split.getWidth() - 292));
                else
                    split.setDividerLocation(.56);
            }
        });
        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && !replacing && data != null)
                showSlip();
        });
        search.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) {
                render();
            }

            public void removeUpdate(DocumentEvent e) {
                render();
            }

            public void changedUpdate(DocumentEvent e) {
                render();
            }
        });
        filter.addActionListener(e -> render());
    }

    abstract List<T> records(DeskSnapshot snapshot);

    abstract long id(T item);

    abstract Object[] values(T item, DeskSnapshot snapshot);

    abstract String filterValue(T item);

    abstract String summary(DeskSnapshot snapshot);

    abstract void detail(T item, DeskSnapshot snapshot);

    boolean include(T item, DeskSnapshot snapshot) {
        return true;
    }

    String searchText(T item) {
        return "";
    }

    void accept(DeskSnapshot next) {
        data = next;
        render();
    }

    void want(long id) {
        requestedId = id;
    }

    void clearFilters() {
        search.setText("");
        filter.setSelectedIndex(0);
    }

    void focusSearch() {
        search.requestFocusInWindow();
        search.selectAll();
    }

    private T selected() {
        int chosen = table.getSelectedRow();
        if (chosen < 0)
            return null;
        int index = table.convertRowIndexToModel(chosen);
        return index >= 0 && index < rows.size() ? rows.get(index).item() : null;
    }

    void render() {
        if (data == null || table == null)
            return;
        T before = selected();
        long keep = requestedId >= 0 ? requestedId : before == null ? -1 : id(before);
        requestedId = -1;
        String query = search.getText().strip().toLowerCase(Locale.ROOT);
        String choice = (String) filter.getSelectedItem();
        replacing = true;
        rows.clear();
        for (T item : records(data)) {
            if (!include(item, data) || (filter.getSelectedIndex() > 0 && !filterValue(item).equals(choice)))
                continue;
            Object[] cells = values(item, data);
            StringBuilder searchable = new StringBuilder(searchText(item));
            for (Object cell : cells)
                searchable.append(' ').append(display(cell));
            if (searchable.toString().toLowerCase(Locale.ROOT).contains(query))
                rows.add(new Row<>(item, cells));
        }
        model.fireTableDataChanged();
        if (!rows.isEmpty()) {
            int target = 0;
            for (int i = 0; i < rows.size(); i++)
                if (id(rows.get(i).item()) == keep) {
                    target = table.convertRowIndexToView(i);
                    break;
                }
            if (target >= 0) {
                table.setRowSelectionInterval(target, target);
                table.scrollRectToVisible(table.getCellRect(target, 0, true));
            }
        }
        replacing = false;
        cards.show(rowsArea, rows.isEmpty() ? "empty" : "rows");
        empty.setText(records(data).isEmpty() ? "No records yet." : "No matches. Change your search or filters.");
        count.setText(rows.size() + " of " + records(data).size() + " records");
        summary.setText(summary(data));
        showSlip();
    }

    private void showSlip() {
        slip.clear();
        T item = selected();
        if (item != null)
            detail(item, data);
        else
            slip.title("Register detail", "Select a record");
        slip.finish();
    }

    private final class Model extends AbstractTableModel {
        public int getRowCount() {
            return rows.size();
        }

        public int getColumnCount() {
            return columns.length;
        }

        public String getColumnName(int col) {
            return columns[col].title();
        }

        public Class<?> getColumnClass(int col) {
            return columns[col].type();
        }

        public Object getValueAt(int row, int col) {
            return rows.get(row).values()[col];
        }
    }
}

