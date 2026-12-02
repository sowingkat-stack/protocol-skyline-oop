package core;

import entity.Entity;

import java.awt.geom.Rectangle2D;
import java.util.Random;

public class Camera {

    private double x;
    private double y;

    private final int viewportWidth;
    private final int viewportHeight;

    private double mapWidth;
    private double mapHeight;

    private double smoothing = 8.5;

    private double shakeTimer = 0.0;
    private double shakeIntensity = 0.0;
    private double shakeOffsetX = 0.0;
    private double shakeOffsetY = 0.0;
    private final Random random = new Random();

    public Camera(int viewportWidth, int viewportHeight) {
        this.viewportWidth = viewportWidth;
        this.viewportHeight = viewportHeight;
        this.mapWidth = viewportWidth;
        this.mapHeight = viewportHeight;
    }

    public void setMapBounds(double mapWidth, double mapHeight) {
        this.mapWidth = Math.max(viewportWidth, mapWidth);
        this.mapHeight = Math.max(viewportHeight, mapHeight);
        clamp();
    }

    public void follow(Entity target, double dt) {
        if (target == null) {
            updateShake(dt);
            return;
        }
        followPoint(target.getCenterX(), target.getCenterY(), dt);
    }

    public void followPoint(double targetX, double targetY, double dt) {
        double desiredX = targetX - viewportWidth * 0.5;
        double desiredY = targetY - viewportHeight * 0.55;

        double factor = 1.0 - Math.exp(-smoothing * dt);
        x += (desiredX - x) * factor;
        y += (desiredY - y) * factor;

        clamp();
        updateShake(dt);
    }

    public void snapTo(Entity target) {
        if (target == null) {
            return;
        }
        snapToPoint(target.getCenterX(), target.getCenterY());
    }

    public void snapToPoint(double targetX, double targetY) {
        x = targetX - viewportWidth * 0.5;
        y = targetY - viewportHeight * 0.55;
        clamp();
    }

    public void triggerShake(double intensity, double durationSeconds) {
        this.shakeIntensity = Math.max(this.shakeIntensity, intensity);
        this.shakeTimer = Math.max(this.shakeTimer, durationSeconds);
    }

    private void updateShake(double dt) {
        if (shakeTimer > 0.0) {
            shakeTimer -= dt;
            shakeOffsetX = (random.nextDouble() * 2.0 - 1.0) * shakeIntensity;
            shakeOffsetY = (random.nextDouble() * 2.0 - 1.0) * shakeIntensity;
            if (shakeTimer <= 0.0) {
                shakeTimer = 0.0;
                shakeIntensity = 0.0;
                shakeOffsetX = 0.0;
                shakeOffsetY = 0.0;
            }
        }
    }

    private void clamp() {
        double maxX = Math.max(0.0, mapWidth - viewportWidth);
        double maxY = Math.max(0.0, mapHeight - viewportHeight);

        if (x < 0.0) x = 0.0;
        if (x > maxX) x = maxX;
        if (y < 0.0) y = 0.0;
        if (y > maxY) y = maxY;
    }

    public int worldToScreenX(double worldX) {
        return (int) Math.round(worldX - x + shakeOffsetX);
    }

    public int worldToScreenY(double worldY) {
        return (int) Math.round(worldY - y + shakeOffsetY);
    }

    public boolean isVisible(Rectangle2D.Double bounds) {
        return bounds.x + bounds.width >= x - 64
            && bounds.x <= x + viewportWidth + 64
            && bounds.y + bounds.height >= y - 64
            && bounds.y <= y + viewportHeight + 64;
    }

    public double getX() { return x; }
    public double getY() { return y; }
    public int getViewportWidth() { return viewportWidth; }
    public int getViewportHeight() { return viewportHeight; }
    public double getMapWidth() { return mapWidth; }
    public double getMapHeight() { return mapHeight; }
}