package world;

import core.Camera;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Rectangle2D;

public class Platform {

    protected double x;
    protected double y;
    protected double width;
    protected double height;
    protected boolean solid = true;
    protected boolean oneWay = false;

    protected Color bodyColor = new Color(28, 41, 66);
    protected Color topTrimColor = new Color(45, 212, 191);
    protected Color borderColor = new Color(56, 78, 112);

    public Platform(double x, double y, double width, double height) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
    }

    public void update(double dt) {
        // Platform statis tidak bergerak
    }

    public void render(Graphics2D g2, Camera camera) {
        if (!solid) {
            return;
        }
        Rectangle2D.Double bounds = getBounds();
        if (!camera.isVisible(bounds)) {
            return;
        }

        int sx = camera.worldToScreenX(x);
        int sy = camera.worldToScreenY(y);
        int sw = (int) Math.round(width);
        int sh = (int) Math.round(height);

        if (oneWay) {
            // Dek taktis satu arah (bisa ditembus dari bawah & dilewati Boss di lantai)
            g2.setColor(new Color(bodyColor.getRed(), bodyColor.getGreen(), bodyColor.getBlue(), 165));
            g2.fillRect(sx, sy, sw, Math.max(8, sh - 4));
            g2.setColor(topTrimColor);
            g2.fillRect(sx, sy, sw, 4);
            g2.setColor(borderColor);
            for (int gx = sx + 12; gx < sx + sw - 12; gx += 24) {
                g2.fillRect(gx, sy + Math.max(6, sh - 5), 12, 3);
            }
            return;
        }

        g2.setColor(bodyColor);
        g2.fillRect(sx, sy, sw, sh);

        g2.setColor(borderColor);
        g2.drawRect(sx, sy, sw - 1, sh - 1);
        for (int gx = sx + 48; gx < sx + sw - 16; gx += 48) {
            g2.drawLine(gx, sy + 5, gx, sy + sh - 2);
        }

        g2.setColor(topTrimColor);
        g2.fillRect(sx, sy, sw, Math.min(4, sh));
    }

    public Rectangle2D.Double getBounds() {
        return new Rectangle2D.Double(x, y, width, height);
    }

    public double getDeltaX() { return 0.0; }
    public double getDeltaY() { return 0.0; }

    public double getX() { return x; }
    public double getY() { return y; }
    public double getWidth() { return width; }
    public double getHeight() { return height; }

    public boolean isSolid() { return solid; }
    public void setSolid(boolean solid) { this.solid = solid; }

    public boolean isOneWay() { return oneWay; }
    public Platform setOneWay(boolean oneWay) {
        this.oneWay = oneWay;
        return this;
    }

    public void setColors(Color bodyColor, Color topTrimColor, Color borderColor) {
        this.bodyColor = bodyColor;
        this.topTrimColor = topTrimColor;
        this.borderColor = borderColor;
    }
}