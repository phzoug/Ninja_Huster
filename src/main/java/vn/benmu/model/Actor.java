package vn.benmu.model;

import java.util.Objects;

/** A living map entity owns its position and health invariants. */
public abstract class Actor implements Damageable {
    private Vec position;
    private double health, maxHealth;
    private int facing;
    protected Actor(Vec position, double maxHealth) {
        moveTo(position);
        setMaxHealth(maxHealth);
        heal(maxHealth);
    }
    public final Vec position() { return position; }
    public final void moveTo(Vec value) {
        if (!Double.isFinite(value.x()) || !Double.isFinite(value.y())) throw new IllegalArgumentException("Tọa độ không hợp lệ");
        position = Objects.requireNonNull(value);
    }
    public final void face(Vec direction) {
        if (direction.length() > 0) facing = direction.facing();
    }
    public final int facing() { return facing; }
    public final Vec direction() {
        return switch (facing) {
            case 1 -> new Vec(0, -1); case 2 -> new Vec(-1, 0); case 3 -> new Vec(1, 0); default -> new Vec(0, 1);
        };
    }
    public final double health() { return health; }
    public final double maxHealth() { return maxHealth; }
    public final boolean alive() { return health > 0; }
    public final void setMaxHealth(double amount) {
        if (!Double.isFinite(amount) || amount <= 0) throw new IllegalArgumentException("Sinh lực tối đa phải dương");
        maxHealth = amount;
        health = Math.min(health, maxHealth);
    }
    public final double takeDamage(double amount) {
        if (!Double.isFinite(amount) || amount < 0) throw new IllegalArgumentException("Sát thương không hợp lệ");
        double actual = Math.min(health, amount);
        health -= actual;
        return actual;
    }
    public final void heal(double amount) {
        if (!Double.isFinite(amount) || amount < 0) throw new IllegalArgumentException("Hồi sức không hợp lệ");
        health = Math.min(maxHealth, health + amount);
    }
    public abstract double radius();
}
