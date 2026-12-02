package world;

import core.Camera;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Rectangle2D;

public class Platform {

    public enum Style {
        DEFAULT,
        HELIPAD,
        INDUSTRIAL,
        TOWER_METAL,
        CITADEL
    }

    protected double x;
    protected double y;
    protected double width;
    protected double height;
    protected boolean solid = true;
    protected boolean oneWay = false;
    protected Style style = Style.DEFAULT;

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
            g2.setColor(new Color(bodyColor.getRed(), bodyColor.getGreen(), bodyColor.getBlue(), 175));
            g2.fillRect(sx, sy, sw, Math.max(8, sh - 3));
            g2.setColor(topTrimColor);
            g2.fillRect(sx, sy, sw, 4);
            g2.setColor(borderColor);
            for (int gx = sx + 10; gx < sx + sw - 12; gx += 22) {
                g2.fillRect(gx, sy + Math.max(6, sh - 5), 10, 3);
            }
            return;
        }

        // Badan dasar platform
        g2.setColor(bodyColor);
        g2.fillRect(sx, sy, sw, sh);

        // Detail tekstur arsitektur sesuai tema sektor
        if (style == Style.HELIPAD) {
            // Sektor 1: Marka landasan putih-cyan & paku keling dek pesawat
            g2.setColor(borderColor);
            for (int gx = sx + 64; gx < sx + sw - 16; gx += 64) {
                g2.drawLine(gx, sy + 6, gx, sy + sh - 2);
            }
            if (sh >= 40) {
                g2.setColor(new Color(226, 232, 240, 120));
                for (int mx = sx + 22; mx < sx + sw - 36; mx += 84) {
                    g2.fillRect(mx, sy + 12, 34, 4);
                }
                g2.setColor(new Color(148, 163, 184, 90));
                for (int rx = sx + 14; rx < sx + sw - 14; rx += 64) {
                    g2.fillRect(rx, sy + 24, 3, 3);
                }
            }
        } else if (style == Style.INDUSTRIAL) {
            // Sektor 2: Garis hazard kuning-hitam & rangka silang baja transit
            g2.setColor(new Color(18, 22, 36));
            g2.fillRect(sx, sy + 4, sw, Math.min(12, sh - 4));
            g2.setColor(new Color(250, 204, 21, 185));
            for (int hx = sx + 8; hx < sx + sw - 14; hx += 28) {
                g2.fillRect(hx, sy + 6, 12, Math.min(7, Math.max(2, sh - 8)));
            }
            if (sh >= 50) {
                g2.setColor(borderColor);
                for (int gx = sx + 56; gx < sx + sw - 20; gx += 56) {
                    g2.drawLine(gx, sy + 16, gx, sy + sh - 2);
                    g2.drawLine(gx, sy + 16, Math.min(sx + sw - 2, gx + 56), sy + Math.min(sh - 2, 72));
                }
            }
        } else if (style == Style.TOWER_METAL) {
            // Sektor 3: Panel server menara ber-LED ungu/cyan
            g2.setColor(borderColor);
            for (int gx = sx + 44; gx < sx + sw - 12; gx += 44) {
                g2.drawLine(gx, sy + 5, gx, sy + sh - 2);
            }
            if (sh >= 42) {
                for (int lx = sx + 14; lx < sx + sw - 20; lx += 44) {
                    g2.setColor(new Color(15, 11, 28));
                    g2.fillRect(lx, sy + 14, 20, Math.min(28, sh - 22));
                    g2.setColor(((lx / 44) % 2 == 0) ? new Color(192, 132, 252, 185) : new Color(56, 189, 248, 175));
                    g2.fillRect(lx + 4, sy + 19, 12, 3);
                    g2.fillRect(lx + 4, sy + 26, 8, 3);
                }
            }
        } else if (style == Style.CITADEL) {
            // Sektor 4: Pelat tempur Ruang Kendali dengan saluran energi merah & lis emas
            g2.setColor(borderColor);
            for (int gx = sx + 72; gx < sx + sw - 16; gx += 72) {
                g2.drawLine(gx, sy + 6, gx, sy + sh - 2);
            }
            if (sh >= 45) {
                g2.setColor(new Color(239, 68, 68, 120));
                g2.fillRect(sx + 6, sy + 16, Math.max(0, sw - 12), 4);
                g2.setColor(new Color(250, 204, 21, 145));
                for (int cx = sx + 30; cx < sx + sw - 30; cx += 72) {
                    g2.fillRect(cx, sy + 28, 18, 3);
                }
            }
        } else {
            g2.setColor(borderColor);
            for (int gx = sx + 48; gx < sx + sw - 16; gx += 48) {
                g2.drawLine(gx, sy + 5, gx, sy + sh - 2);
            }
        }

        // Bingkai & lis neon permukaan atas
        g2.setColor(borderColor);
        g2.drawRect(sx, sy, sw - 1, sh - 1);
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

    public Style getStyle() { return style; }
    public Platform setStyle(Style style) {
        this.style = (style != null) ? style : Style.DEFAULT;
        return this;
    }

    public void setColors(Color bodyColor, Color topTrimColor, Color borderColor) {
        this.bodyColor = bodyColor;
        this.topTrimColor = topTrimColor;
        this.borderColor = borderColor;
    }
}