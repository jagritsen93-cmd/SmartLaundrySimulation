package com.assignment.laundry.gui;

import com.assignment.laundry.gui.AppModel.SimPage;
import com.assignment.laundry.model.CustomerStats;
import com.assignment.laundry.model.CustomerStats.Stage;
import com.assignment.laundry.simulation.LaundrySimulation;
import com.assignment.laundry.util.SimClock;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.*;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;

/** All customers with their thread, stage, resource and timings; searchable and filterable. */
public class CustomersPage extends JPanel implements SimPage {

    private static final String[] COLS = {"Customer ID", "Thread", "Current Stage", "Resource", "Status",
            "Arrival Time", "Waiting Time", "Completion Time", "Total Time", "Thread State"};

    private List<CustomerStats> customers = new ArrayList<>();
    private long now;

    private final AbstractTableModel model = new AbstractTableModel() {
        @Override public int getRowCount() { return customers.size(); }
        @Override public int getColumnCount() { return COLS.length; }
        @Override public String getColumnName(int c) { return COLS[c]; }
        @Override public Object getValueAt(int r, int c) {
            CustomerStats cs = customers.get(r);
            return switch (c) {
                case 0 -> cs.id();
                case 1 -> cs.threadName();
                case 2 -> cs.stage.label;
                case 3 -> cs.resource;
                case 4 -> cs.stage.status;
                case 5 -> cs.arrivalTime < 0 ? "—" : time(cs.arrivalTime);
                case 6 -> cs.arrivalTime < 0 ? "—" : String.format("%.1fs", cs.waitingSoFarMs(now) / 1000.0);
                case 7 -> cs.exitTime > 0 ? time(cs.exitTime) : "—";
                case 8 -> cs.arrivalTime < 0 ? "—" : String.format("%.1fs", cs.totalSoFarMs(now) / 1000.0);
                default -> { Thread t = cs.thread; yield t == null ? "NEW" : t.getState().name(); }
            };
        }
    };

    private final JTable table = new JTable(model);
    private final TableRowSorter<TableModel> sorter = new TableRowSorter<>(model);
    private final Controls.SearchField search = new Controls.SearchField("Search customer, thread, stage, resource...", 340);
    private final List<Controls.Chip> chips = new ArrayList<>();
    private String filter = "All";
    private final JourneyView journey = new JourneyView();
    private final Card tableCard = new Card("CUSTOMER LIST", Theme.BLUE);
    private int tick;

    public CustomersPage(EventStore store) {
        setOpaque(false);
        setLayout(new BorderLayout(0, 12));
        setBorder(BorderFactory.createEmptyBorder(16, 22, 16, 22));

        // ── toolbar ──────────────────────────────────────────────────────
        JPanel top = new JPanel(); top.setOpaque(false);
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
        top.add(StatisticsPage.pageTitle("Customers", "One thread per customer - live stage, resource and timings"));
        JPanel tools = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 6)); tools.setOpaque(false);
        tools.setAlignmentX(Component.LEFT_ALIGNMENT);
        ButtonGroup bg = new ButtonGroup();
        String[] names = {"All", "Active", "Waiting", "Retrying", "Done"};
        Color[] cols = {Theme.NAVY_600, Theme.BLUE, Theme.YELLOW, Theme.RED, Theme.GREEN};
        for (int i = 0; i < names.length; i++) {
            Controls.Chip c = new Controls.Chip(names[i], cols[i]);
            final String n = names[i];
            c.addActionListener(e -> { filter = n; applyFilter(); });
            bg.add(c); chips.add(c); tools.add(c);
        }
        chips.get(0).setSelected(true);
        tools.add(search);
        top.add(tools);
        add(top, BorderLayout.NORTH);

        // ── table ────────────────────────────────────────────────────────
        table.setRowSorter(sorter);
        for (int i = 0; i < COLS.length; i++) sorter.setSortable(i, false);
        table.setRowHeight(30);
        table.setShowGrid(false);
        table.setIntercellSpacing(new Dimension(0, 0));
        table.setFont(Theme.font(Font.PLAIN, 12f));
        table.setForeground(Theme.TXT);
        table.setSelectionBackground(Theme.BLUE_BG);
        table.setSelectionForeground(Theme.TXT);
        table.setFillsViewportHeight(true);
        table.setBackground(Color.WHITE);
        table.setDefaultRenderer(Object.class, new CellRenderer());
        JTableHeader th = table.getTableHeader();
        th.setReorderingAllowed(false);
        th.setPreferredSize(new Dimension(100, 34));
        th.setDefaultRenderer(new HeaderRenderer());
        int[] widths = {90, 100, 120, 100, 130, 100, 100, 120, 100, 130};
        for (int i = 0; i < widths.length; i++) { table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]); table.getColumnModel().getColumn(i).setMinWidth(i == 4 ? 124 : 70); }
        table.getSelectionModel().addListSelectionListener(e -> { if (!e.getValueIsAdjusting()) showJourney(); });

        JScrollPane sp = new JScrollPane(table);
        sp.setBorder(BorderFactory.createLineBorder(Theme.BORDER));
        sp.setColumnHeaderView(table.getTableHeader());     // explicit: auto-wiring only happens once the window is shown
        sp.getViewport().setBackground(Color.WHITE);
        sp.getVerticalScrollBar().setUI(new Ui.ThinScrollBarUI(false));
        sp.getVerticalScrollBar().setPreferredSize(new Dimension(10, 10));
        tableCard.body().add(sp);

        Card jc = new Card("CUSTOMER JOURNEY", Theme.TEAL);
        jc.body().add(journey);
        jc.setPreferredSize(new Dimension(100, 150));

        JPanel center = new JPanel(new BorderLayout(0, 12)); center.setOpaque(false);
        center.add(tableCard, BorderLayout.CENTER);
        center.add(jc, BorderLayout.SOUTH);
        add(center, BorderLayout.CENTER);

        search.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { applyFilter(); }
            public void removeUpdate(DocumentEvent e) { applyFilter(); }
            public void changedUpdate(DocumentEvent e) { applyFilter(); }
        });
    }

    private static String time(long ms) { return SimClock.mmss(ms) + String.format(".%d", (ms / 100) % 10); }

    private void applyFilter() {
        final String q = search.getText().trim().toLowerCase();
        final String f = filter;
        sorter.setRowFilter(new RowFilter<>() {
            @Override public boolean include(Entry<? extends TableModel, ? extends Integer> e) {
                CustomerStats cs = customers.get(e.getIdentifier());
                Stage s = cs.stage;
                boolean ok = switch (f) {
                    case "Active"   -> s == Stage.WASHING || s == Stage.DRYING || s == Stage.PAYING;
                    case "Waiting"  -> s == Stage.WASH_QUEUE || s == Stage.DRY_QUEUE || s == Stage.PAY_QUEUE;
                    case "Retrying" -> s == Stage.WASH_RETRY || s == Stage.PAY_RETRY;
                    case "Done"     -> s == Stage.COMPLETED;
                    default -> true;
                };
                if (!ok) return false;
                if (q.isEmpty()) return true;
                String hay = (cs.id() + " " + cs.threadName() + " " + s.label + " " + cs.resource + " " + s.status).toLowerCase();
                return hay.contains(q);
            }
        });
    }

    private void showJourney() {
        int r = table.getSelectedRow();
        journey.set(r < 0 ? null : customers.get(table.convertRowIndexToModel(r)));
    }

    @Override public void bind(LaundrySimulation sim) {
        customers = sim.getCustomers();
        model.fireTableDataChanged();
        applyFilter();
        showJourney();
    }

    @Override public void refresh(LaundrySimulation sim) {
        if (customers != sim.getCustomers()) bind(sim);
        if (tick++ % 3 != 0) return;                         // table updates ~3x per second are plenty
        now = sim.getClock().now();
        int sel = table.getSelectedRow();
        model.fireTableRowsUpdated(0, Math.max(0, customers.size() - 1));
        if (!filter.equals("All") || !search.getText().isEmpty()) applyFilter();
        if (sel >= 0 && sel < table.getRowCount()) table.setRowSelectionInterval(sel, sel);
        int done = 0, active = 0;
        for (CustomerStats c : customers) { if (c.stage == Stage.COMPLETED) done++; else if (c.stage.isActive()) active++; }
        tableCard.setMeta(table.getRowCount() + " shown · " + active + " active · " + done + " done", Theme.TXT_SEC);
        journey.repaint();
    }

    // ── renderers ───────────────────────────────────────────────────────
    private static final class HeaderRenderer extends DefaultTableCellRenderer {
        @Override public Component getTableCellRendererComponent(JTable t, Object v, boolean s, boolean f, int r, int c) {
            JLabel l = (JLabel) super.getTableCellRendererComponent(t, v, false, false, r, c);
            l.setBackground(Theme.NAVY_800); l.setForeground(Theme.ON_DARK);
            l.setFont(Theme.font(Font.BOLD, 11f)); l.setOpaque(true);
            l.setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 6));
            l.setHorizontalAlignment(SwingConstants.LEFT);
            return l;
        }
    }

    private static final class CellRenderer extends DefaultTableCellRenderer {
        @Override public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean f, int r, int c) {
            if (c == 4) return new StatusCell(String.valueOf(v), sel, r);
            JLabel l = (JLabel) super.getTableCellRendererComponent(t, v, sel, false, r, c);
            l.setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 6));
            l.setFont(c == 0 || c == 1 ? Theme.font(Font.BOLD, 12f) : (c == 9 ? Theme.mono(Font.PLAIN, 11f) : Theme.font(Font.PLAIN, 12f)));
            l.setForeground(c == 9 ? ("WAITING".equals(v) || "BLOCKED".equals(v) ? new Color(0x9A6B00) : Theme.TXT_SEC) : (c == 1 ? new Color(0x0E7490) : Theme.TXT));
            if (!sel) l.setBackground(r % 2 == 0 ? Color.WHITE : new Color(0xF7F9FC));
            return l;
        }
    }

    private static final class StatusCell extends JComponent {
        final String status; final boolean sel; final int row;
        StatusCell(String s, boolean sel, int row) { status = s; this.sel = sel; this.row = row; }
        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = Theme.quality(g);
            g2.setColor(sel ? Theme.BLUE_BG : row % 2 == 0 ? Color.WHITE : new Color(0xF7F9FC));
            g2.fillRect(0, 0, getWidth(), getHeight());
            Color c = switch (status) {
                case "ACTIVE" -> Theme.BLUE; case "WAITING" -> new Color(0xB07A00); case "PROCESSING" -> Theme.PURPLE;
                case "RETRYING" -> Theme.RED; case "DONE" -> Theme.GREEN; case "STOPPED" -> Theme.RED; default -> Theme.TXT_MUTED;
            };
            Theme.pill(g2, status, 8, (getHeight() - 20) / 2f, Theme.font(Font.BOLD, 9.5f), c, Theme.alpha(c, 28), true);
            g2.dispose();
        }
    }

    /** Timeline of the selected customer: each stage change with its simulation time and resource. */
    private static final class JourneyView extends JComponent {
        private CustomerStats cs;
        void set(CustomerStats c) { cs = c; repaint(); }
        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = Theme.quality(g);
            if (cs == null) { Theme.text(g2, "Select a customer to see the path it took through the facility.", 0, 20, Theme.font(Font.PLAIN, 12f), Theme.TXT_MUTED); g2.dispose(); return; }
            Theme.text(g2, cs.id() + "  ·  " + cs.threadName(), 0, 14, Theme.font(Font.BOLD, 12.5f), Theme.TXT);
            float x = 0, y = 34; Font f = Theme.font(Font.BOLD, 10.5f);
            List<CustomerStats.Step> steps = new ArrayList<>(cs.journey);
            for (int i = 0; i < steps.size(); i++) {
                CustomerStats.Step s = steps.get(i);
                String t = SimClock.mmss(s.atMs()) + "  " + s.stage().label + ("—".equals(s.resource()) ? "" : " @ " + s.resource());
                int cw = Theme.textWidth(g2, f, t) + 20;
                if (x + cw > getWidth()) { x = 0; y += 30; }
                Color c = colorOf(s.stage());
                boolean last = i == steps.size() - 1;
                g2.setColor(last ? c : Theme.alpha(c, 30));
                g2.fill(new RoundRectangle2D.Float(x, y, cw, 22, 22, 22));
                Theme.text(g2, t, x + 10, y + 15, f, last ? Color.WHITE : c);
                x += cw + 8;
            }
            if (steps.isEmpty()) Theme.text(g2, "Has not arrived yet.", 0, 40, Theme.font(Font.PLAIN, 12f), Theme.TXT_MUTED);
            g2.dispose();
        }
        private static Color colorOf(Stage s) {
            return switch (s) {
                case WASHING -> Theme.BLUE; case DRYING -> Theme.ORANGE; case PAYING -> Theme.PURPLE; case COMPLETED -> Theme.GREEN;
                case WASH_RETRY, PAY_RETRY, STOPPED -> Theme.RED; case SCHEDULED -> Theme.TXT_SEC; default -> new Color(0xB07A00);
            };
        }
    }
}
