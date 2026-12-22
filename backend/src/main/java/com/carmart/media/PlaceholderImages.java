package com.carmart.media;

import java.awt.*;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;

/** Draws original placeholder car pictures for demo data (no fonts needed, so it works on a slim JRE). */
public final class PlaceholderImages {
    private PlaceholderImages() {}

    public enum View { FRONT, SIDE, INTERIOR }

    public static BufferedImage draw(Color paint, View view, boolean tall) {
        int w = 1600, h = 1000;
        var img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        if (view == View.INTERIOR) {
            drawInterior(g, w, h, paint);
        } else {
            g.setPaint(new GradientPaint(0, 0, new Color(0xE9EBEF), 0, h, new Color(0xC9CDD4)));
            g.fillRect(0, 0, w, h);
            g.setColor(new Color(0xB4B8C0));
            g.fillRect(0, (int) (h * 0.78), w, h);
            drawCar(g, paint, view == View.FRONT ? 0.82 : 1.0, tall, w, h);
        }
        g.dispose();
        return img;
    }

    private static void drawCar(Graphics2D g, Color paint, double scale, boolean tall, int w, int h) {
        int carW = (int) (1100 * scale), bodyH = tall ? 230 : 170, cabinH = tall ? 210 : 150;
        int x = (w - carW) / 2, ground = (int) (h * 0.78), bodyY = ground - 70 - bodyH;
        g.setColor(new Color(0, 0, 0, 40));
        g.fillOval(x - 30, ground - 30, carW + 60, 60);
        g.setColor(paint.darker());
        g.fill(new RoundRectangle2D.Double(x + carW * 0.2, bodyY - cabinH + 30, carW * 0.55, cabinH, 120, 120));
        g.setColor(new Color(0x9FB3C8));
        g.fill(new RoundRectangle2D.Double(x + carW * 0.25, bodyY - cabinH + 55, carW * 0.21, cabinH - 50, 40, 40));
        g.fill(new RoundRectangle2D.Double(x + carW * 0.49, bodyY - cabinH + 55, carW * 0.21, cabinH - 50, 40, 40));
        g.setPaint(new GradientPaint(0, bodyY, paint.brighter(), 0, bodyY + bodyH, paint.darker()));
        g.fill(new RoundRectangle2D.Double(x, bodyY, carW, bodyH, 90, 90));
        g.setColor(new Color(0xFFF4C2));
        g.fillOval(x + carW - 70, bodyY + 40, 50, 30);
        g.setColor(new Color(0xC81E1E));
        g.fillOval(x + 15, bodyY + 40, 40, 28);
        for (double cx : new double[] {0.2, 0.8}) {
            int r = tall ? 105 : 90, wx = (int) (x + carW * cx) - r, wy = ground - 70 - r + 40;
            g.setColor(new Color(0x1B1D21));
            g.fillOval(wx, wy, r * 2, r * 2);
            g.setColor(new Color(0x8E949C));
            g.fillOval(wx + r / 2, wy + r / 2, r, r);
        }
    }

    private static void drawInterior(Graphics2D g, int w, int h, Color accent) {
        g.setPaint(new GradientPaint(0, 0, new Color(0x2A2D33), 0, h, new Color(0x121316)));
        g.fillRect(0, 0, w, h);
        g.setColor(new Color(0x3A3E46));
        g.fillRoundRect(100, 380, w - 200, 220, 60, 60); // dashboard
        g.setColor(new Color(0x0E2233));
        g.fillRoundRect(w / 2 - 200, 410, 400, 150, 20, 20); // screen
        g.setStroke(new BasicStroke(38));
        g.setColor(new Color(0x1A1B1E));
        g.drawOval(320, 470, 360, 360); // steering wheel
        g.setColor(accent);
        g.setStroke(new BasicStroke(10));
        g.drawLine(140, 640, w - 140, 640); // accent trim line in body color
    }
}
