package entity;

public interface Damageable {
    void takeDamage(int amount, double knockbackX);
    boolean isAlive();
    int getHp();
    int getMaxHp();
}