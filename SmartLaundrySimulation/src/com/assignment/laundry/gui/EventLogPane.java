package com.assignment.laundry.gui;

import com.assignment.laundry.util.SimEvent;
import com.assignment.laundry.util.SimEvent.Level;

import javax.swing.*;
import javax.swing.text.*;
import java.awt.*;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/** Terminal-style scrolling log. Colours by level, always shows the thread that produced the line. */
public class EventLogPane extends JScrollPane implements EventStore.Listener {

    private final JTextPane pane = new JTextPane();
    private final StyledDocument doc = pane.getStyledDocument();
    private final int maxLines;
    private final EventStore store;

    private Set<Level> levels = EnumSet.allOf(Level.class);
    private String query = "";
    private int shown;
    private boolean hintShown;
    private final boolean showHint;

    public EventLogPane(EventStore store, int maxLines, boolean showHint) {
        super(VERTICAL_SCROLLBAR_AS_NEEDED, HORIZONTAL_SCROLLBAR_NEVER);
        this.showHint = showHint;
        this.store = store;
        this.maxLines = maxLines;
        pane.setEditable(false);
        pane.setBackground(Theme.TERM_BG);
        pane.setForeground(Theme.TERM_INFO);
        pane.setFont(Theme.mono(Font.PLAIN, 11.5f));
        pane.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));
        ((DefaultCaret) pane.getCaret()).setUpdatePolicy(DefaultCaret.NEVER_UPDATE);
        setViewportView(pane);
        setBorder(null);
        getViewport().setBackground(Theme.TERM_BG);
        Ui.styleDark(this);
        getVerticalScrollBar().setPreferredSize(new Dimension(10, 10));
        store.addListener(this);
        showHint();
    }

    private void showHint() {
        if (!showHint) return;
        try {
            doc.insertString(0, "$ waiting for the simulation to start...\n$ press START SIMULATION in the sidebar\n", attr(Theme.TERM_TIME, false));
            hintShown = true;
        } catch (BadLocationException ignored) {}
    }

    public int shownCount() { return shown; }

    public void setFilter(Set<Level> levels, String query) {
        this.levels = levels;
        this.query = query == null ? "" : query.trim().toLowerCase();
        reload();
    }

    private boolean matches(SimEvent e) {
        if (!levels.contains(e.level)) return false;
        return query.isEmpty() || e.format().toLowerCase().contains(query);
    }

    @Override public void onEvents(List<SimEvent> batch) {
        JScrollBar bar = getVerticalScrollBar();
        boolean stick = bar.getValue() + bar.getVisibleAmount() >= bar.getMaximum() - 48;   // user has not scrolled up
        if (hintShown) { clearDoc(); hintShown = false; }
        for (SimEvent e : batch) if (matches(e)) append(e);
        trim();
        if (stick) pane.setCaretPosition(doc.getLength());
    }

    @Override public void onCleared() { clearDoc(); showHint(); }

    public void reload() {
        clearDoc();
        List<SimEvent> all = store.all();
        int from = Math.max(0, all.size() - 4000);
        for (int i = from; i < all.size(); i++) if (matches(all.get(i))) append(all.get(i));
        trim();
        pane.setCaretPosition(doc.getLength());
    }

    private void clearDoc() {
        try { doc.remove(0, doc.getLength()); } catch (BadLocationException ignored) {}
        shown = 0;
    }

    private void append(SimEvent e) {
        Color msg = switch (e.level) {
            case SUCCESS -> Theme.TERM_OK;
            case INFO    -> Theme.TERM_INFO;
            case WAITING -> Theme.TERM_WAIT;
            case WARNING -> Theme.TERM_WARN;
            case ERROR   -> Theme.TERM_ERR;
        };
        try {
            int pos = doc.getLength();
            doc.insertString(pos, "● ", attr(msg, false));
            doc.insertString(doc.getLength(), "[" + e.time() + "] ", attr(Theme.TERM_TIME, false));
            doc.insertString(doc.getLength(), String.format("%-13s", "[" + e.thread + "]"), attr(
                    e.customerId >= 0 ? Theme.TERM_THREAD : new Color(0xC4B5FD), true));
            doc.insertString(doc.getLength(), " " + e.message + "\n", attr(msg, e.level == Level.ERROR));
            shown++;
        } catch (BadLocationException ignored) {}
    }

    private void trim() {
        if (shown <= maxLines) return;
        try {
            Element root = doc.getDefaultRootElement();
            int drop = shown - maxLines;
            int end = root.getElement(Math.min(drop, root.getElementCount() - 1)).getStartOffset();
            doc.remove(0, end);
            shown -= drop;
        } catch (BadLocationException ignored) {}
    }

    private static SimpleAttributeSet attr(Color c, boolean bold) {
        SimpleAttributeSet a = new SimpleAttributeSet();
        StyleConstants.setForeground(a, c);
        StyleConstants.setBold(a, bold);
        return a;
    }
}
