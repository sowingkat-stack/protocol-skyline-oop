package entity;

import core.Camera;

import java.awt.Graphics2D;
import java.awt.geom.Rectangle2D;

public abstract class Entity {

    protected double x;
    protected double y;
    protected double width;
    protected double height;
    protected double vx;
    protected double vy;

    protected boolean facingRight = true;
    protected boolean grounded = false;
    protected boolean active = true;

    public Entity(double x, double y, double width, double height) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
    }

    public abstract void update(double dt);

    public abstract void render(Graphics2D g2, Camera camera);

    public Rectangle2D.Double getBounds() {
        return new Rectangle2D.Double(x, y, width, height);
    }

    public double getX() { return x; }
    public void setX(double x) { this.x = x; }

    public double getY() { return y; }
    public void setY(double y) { this.y = y; }

    public double getWidth() { return width; }
    public double getHeight() { return height; }

    public double getVx() { return vx; }
    public void setVx(double vx) { this.vx = vx; }

    public double getVy() { return vy; }
    public void setVy(double vy) { this.vy = vy; }

    public double getCenterX() { return x + width * 0.5; }
    public double getCenterY() { return y + height * 0.5; }
    public double getRight() { return x + width; }
    public double getBottom() { return y + height; }

    public boolean isFacingRight() { return facingRight; }
    public void setFacingRight(boolean facingRight) { this.facingRight = facingRight; }

    public boolean isGrounded() { return grounded; }
    public void setGrounded(boolean grounded) { this.grounded = grounded; }

    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}