package com.assignment.laundry.gui;

import java.awt.*;
import java.awt.geom.*;

/** Vector icons drawn with Java2D on a 24x24 grid, so they look the same on every OS (no emoji fonts). */
public final class Icons {

    private Icons() {}

    public enum Kind {
        DASHBOARD, CHART, LOG, USERS, SETTINGS, INFO, PLAY, PAUSE, STOP, RESET, WASHER, DRYER, CARD,
        WARNING, CLOCK, CHECK, BELL, BOLT, USER, QUEUE, OFFLINE, LOCK, SEARCH, DOWNLOAD, CLOSE, SCENARIO,
        ALERT, CONGEST, ARROW
    }

    public static void paint(Graphics2D g0, Kind k, float x, float y, float size, Color c) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.translate(x, y);
        float sc = size / 24f;
        g.scale(sc, sc);
        g.setColor(c);
        g.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        switch (k) {
            case DASHBOARD -> {
                g.draw(new RoundRectangle2D.Float(3, 3, 7, 7, 2, 2));
                g.draw(new RoundRectangle2D.Float(14, 3, 7, 7, 2, 2));
                g.draw(new RoundRectangle2D.Float(3, 14, 7, 7, 2, 2));
                g.draw(new RoundRectangle2D.Float(14, 14, 7, 7, 2, 2));
            }
            case CHART -> {
                g.setStroke(new BasicStroke(3.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.draw(new Line2D.Float(6, 20, 6, 12));
                g.draw(new Line2D.Float(12, 20, 12, 5));
                g.draw(new Line2D.Float(18, 20, 18, 9));
            }
            case LOG -> {
                g.draw(new RoundRectangle2D.Float(3, 4, 18, 16, 3, 3));
                Path2D p = new Path2D.Float(); p.moveTo(7, 9); p.lineTo(10.5, 12); p.lineTo(7, 15); g.draw(p);
                g.draw(new Line2D.Float(12.5f, 15, 17, 15));
            }
            case USERS -> {
                g.draw(new Ellipse2D.Float(5.5f, 4, 7, 7));
                Path2D p = new Path2D.Float(); p.moveTo(3, 20); p.quadTo(3, 14, 9, 14); p.quadTo(15, 14, 15, 20); g.draw(p);
                g.draw(new Ellipse2D.Float(14.5f, 6, 5, 5));
                Path2D q = new Path2D.Float(); q.moveTo(17, 14.2f); q.quadTo(21, 14.5f, 21, 19); g.draw(q);
            }
            case USER -> {
                g.draw(new Ellipse2D.Float(8, 3.5f, 8, 8));
                Path2D p = new Path2D.Float(); p.moveTo(4, 21); p.quadTo(4, 14, 12, 14); p.quadTo(20, 14, 20, 21); g.draw(p);
            }
            case SETTINGS -> {
                g.draw(new Ellipse2D.Float(8.5f, 8.5f, 7, 7));
                g.draw(new Ellipse2D.Float(5.2f, 5.2f, 13.6f, 13.6f));
                for (int i = 0; i < 8; i++) {
                    double a = i * Math.PI / 4;
                    g.draw(new Line2D.Double(12 + Math.cos(a) * 6.8, 12 + Math.sin(a) * 6.8, 12 + Math.cos(a) * 9.6, 12 + Math.sin(a) * 9.6));
                }
            }
            case INFO -> {
                g.draw(new Ellipse2D.Float(3, 3, 18, 18));
                g.draw(new Line2D.Float(12, 11, 12, 17));
                g.fill(new Ellipse2D.Float(11, 6.3f, 2, 2));
            }
            case PLAY -> {
                Path2D p = new Path2D.Float(); p.moveTo(7, 4.5f); p.lineTo(19.5f, 12); p.lineTo(7, 19.5f); p.closePath();
                g.fill(p); g.draw(p);
            }
            case PAUSE -> {
                g.fill(new RoundRectangle2D.Float(6, 4.5f, 4, 15, 1.5f, 1.5f));
                g.fill(new RoundRectangle2D.Float(14, 4.5f, 4, 15, 1.5f, 1.5f));
            }
            case STOP -> g.fill(new RoundRectangle2D.Float(5.5f, 5.5f, 13, 13, 2.5f, 2.5f));
            case RESET -> {
                g.draw(new Arc2D.Float(4, 4, 16, 16, 120, -285, Arc2D.OPEN));
                Path2D p = new Path2D.Float();
                p.moveTo(5.2f, 3.2f); p.lineTo(5.6f, 8.6f); p.lineTo(10.8f, 7.4f);
                g.draw(p);
            }
            case WASHER -> {
                g.draw(new RoundRectangle2D.Float(4, 2.5f, 16, 19, 3, 3));
                g.draw(new Ellipse2D.Float(7, 8, 10, 10));
                g.fill(new Ellipse2D.Float(6.3f, 4.6f, 2, 2));
                g.draw(new Line2D.Float(11, 5.6f, 17, 5.6f));
            }
            case DRYER -> {
                g.draw(new RoundRectangle2D.Float(4, 2.5f, 16, 19, 3, 3));
                g.draw(new Ellipse2D.Float(7, 8, 10, 10));
                Path2D p = new Path2D.Float(); p.moveTo(9.5f, 13.2f); p.quadTo(12, 10.5f, 14.5f, 13); g.draw(p);
                g.fill(new Ellipse2D.Float(6.3f, 4.6f, 2, 2));
                g.draw(new Line2D.Float(11, 5.6f, 17, 5.6f));
            }
            case CARD -> {
                g.draw(new RoundRectangle2D.Float(2.5f, 5, 19, 14, 3, 3));
                g.setStroke(new BasicStroke(2.6f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND));
                g.draw(new Line2D.Float(3, 10, 21, 10));
                g.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.draw(new Line2D.Float(6.5f, 15, 10.5f, 15));
            }
            case WARNING, ALERT -> {
                Path2D p = new Path2D.Float(); p.moveTo(12, 3.2f); p.lineTo(22, 20.5f); p.lineTo(2, 20.5f); p.closePath();
                g.draw(p);
                g.draw(new Line2D.Float(12, 9.5f, 12, 14.5f));
                g.fill(new Ellipse2D.Float(11, 16.3f, 2, 2));
            }
            case CLOCK -> {
                g.draw(new Ellipse2D.Float(3, 3, 18, 18));
                Path2D p = new Path2D.Float(); p.moveTo(12, 7); p.lineTo(12, 12); p.lineTo(15.5f, 14); g.draw(p);
            }
            case CHECK -> {
                Path2D p = new Path2D.Float(); p.moveTo(4.5f, 12.5f); p.lineTo(9.8f, 17.8f); p.lineTo(19.5f, 6.5f); g.draw(p);
            }
            case BELL, CONGEST -> {
                Path2D p = new Path2D.Float();
                p.moveTo(4.5f, 18); p.lineTo(19.5f, 18); p.lineTo(17.8f, 15.2f); p.lineTo(17.8f, 10);
                p.curveTo(17.8f, 4.2f, 6.2f, 4.2f, 6.2f, 10); p.lineTo(6.2f, 15.2f); p.closePath();
                g.draw(p);
                g.draw(new Line2D.Float(10, 21, 14, 21));
                g.draw(new Line2D.Float(12, 3, 12, 4.6f));
            }
            case BOLT -> {
                Path2D p = new Path2D.Float();
                p.moveTo(13.5f, 2.5f); p.lineTo(5, 13.5f); p.lineTo(11, 13.5f); p.lineTo(10, 21.5f);
                p.lineTo(19, 10); p.lineTo(13, 10); p.closePath();
                g.draw(p);
            }
            case QUEUE -> {
                for (int i = 0; i < 3; i++) g.draw(new Ellipse2D.Float(2.5f + i * 6.8f, 8.5f, 5, 5));
                g.draw(new Line2D.Float(3, 18.5f, 21, 18.5f));
            }
            case OFFLINE -> {
                g.draw(new Ellipse2D.Float(3, 3, 18, 18));
                g.draw(new Line2D.Float(6, 6, 18, 18));
            }
            case LOCK -> {
                g.draw(new RoundRectangle2D.Float(5, 11, 14, 10, 2.5f, 2.5f));
                g.draw(new Arc2D.Float(7.5f, 3.5f, 9, 11, 0, 180, Arc2D.OPEN));
            }
            case SEARCH -> {
                g.draw(new Ellipse2D.Float(4, 4, 12, 12));
                g.draw(new Line2D.Float(14, 14, 20, 20));
            }
            case DOWNLOAD -> {
                g.draw(new Line2D.Float(12, 3.5f, 12, 15));
                Path2D p = new Path2D.Float(); p.moveTo(7, 10.5f); p.lineTo(12, 15.5f); p.lineTo(17, 10.5f); g.draw(p);
                g.draw(new Line2D.Float(4.5f, 20, 19.5f, 20));
            }
            case CLOSE -> {
                g.draw(new Line2D.Float(6, 6, 18, 18));
                g.draw(new Line2D.Float(18, 6, 6, 18));
            }
            case SCENARIO -> {
                g.draw(new Ellipse2D.Float(3, 3, 18, 18));
                g.fill(new Ellipse2D.Float(9, 9, 6, 6));
            }
            case ARROW -> {
                g.draw(new Line2D.Float(4, 12, 19, 12));
                Path2D p = new Path2D.Float(); p.moveTo(13, 6); p.lineTo(19.5f, 12); p.lineTo(13, 18); g.draw(p);
            }
        }
        g.dispose();
    }
}
