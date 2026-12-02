package world;

import core.Camera;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Rectangle2D;

public class MovingPlatform extends Platform {

    private final double startX;
    private final double startY;
    private final double endX;
    private final double endY;
    private final double speed;
    private final double pauseDuration;

    private boolean movingToEnd = true;
    private double pauseTimer = 0.0;
    private double deltaX = 0.0;
    private double deltaY = 0.0;

    public MovingPlatform(double startX, double startY, double width, double height,
                          double endX, double endY, double speed) {
        this(startX, startY, width, height, endX, endY, speed, 0.35);
    }

    public MovingPlatform(double startX, double startY, double width, double height,
                          double endX, double endY, double speed, double pauseDuration) {
        super(startX, startY, width, height);
        this.startX = startX;
        this.startY = startY;
        this.endX = endX;
        this.endY = endY;
        this.speed = speed;
        this.pauseDuration = pauseDuration;

        this.bodyColor = new Color(36, 48, 78);
        this.topTrimColor = new Color(251, 191, 36); // Aksen amber untuk platform bergerak
        this.borderColor = new Color(94, 114, 152);
    }

    @Override
    public void update(double dt) {
        double prevX = x;
        double prevY = y;

        if (pauseTimer > 0.0) {
            pauseTimer -= dt;
            deltaX = 0.0;
            deltaY = 0.0;
            return;
        }

        double targetX = movingToEnd ? endX : startX;
        double targetY = movingToEnd ? endY : startY;

        double dx = targetX - x;
        double dy = targetY - y;
        double dist = Math.hypot(dx, dy);
        double step = speed * dt;

        if (dist <= step || dist < 0.001) {
            x = targetX;
            y = targetY;
            movingToEnd = !movingToEnd;
            pauseTimer = pauseDuration;
        } else {
            x += (dx / dist) * step;
            y += (dy / dist) * step;
        }

        deltaX = x - prevX;
        deltaY = y - prevY;
    }

    @Override
    public void render(Graphics2D g2, Camera camera) {
        if (!solid) {
            return;
        }
        Rectangle2D.Double bounds = getBounds();
        if (!camera.isVisible(bounds)) {
            return;
        }

        super.render(g2, camera);

        int sx = camera.worldToScreenX(x);
        int sy = camera.worldToScreenY(y);
        int sw = (int) Math.round(width);
        int sh = (int) Math.round(height);

        // Indikator pendorong anti-gravitasi di bawah platform
        g2.setColor(new Color(56, 189, 248));
        g2.fillRect(sx + 10, sy + sh, 16, 4);
        g2.fillRect(sx + sw - 26, sy + sh, 16, 4);
    }

    @Override
    public double getDeltaX() { return deltaX; }

    @Override
    public double getDeltaY() { return deltaY; }
}