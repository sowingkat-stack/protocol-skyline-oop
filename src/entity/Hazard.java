package entity;

import java.awt.geom.Rectangle2D;

public interface Hazard {
    int getHazardDamage();
    boolean isActive();
    Rectangle2D.Double getBounds();

    default double getKnockbackX(Entity target) {
        return target.getCenterX() < getBounds().getCenterX() ? -280.0 : 280.0;
    }
}