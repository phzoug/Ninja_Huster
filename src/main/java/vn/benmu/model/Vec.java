package vn.benmu.model;

/** Screen coordinates: positive X points right and positive Y points down. */
public record Vec(double x, double y) {
    public static final Vec ZERO = new Vec(0, 0);
    public Vec add(Vec other) { return new Vec(x + other.x, y + other.y); }
    public Vec sub(Vec other) { return new Vec(x - other.x, y - other.y); }
    public Vec mul(double factor) { return new Vec(x * factor, y * factor); }
    public double dot(Vec other) { return x * other.x + y * other.y; }
    public double length() { return Math.hypot(x, y); }
    public double distance(Vec other) { return sub(other).length(); }
    public Vec unit() { double n = length(); return n < 1e-9 ? ZERO : mul(1 / n); }
    public double angle() { return Math.atan2(y, x); }
    public static Vec polar(double angle) { return new Vec(Math.cos(angle), Math.sin(angle)); }
    public int facing() { return Math.abs(x) > Math.abs(y) ? (x < 0 ? 2 : 3) : (y < 0 ? 1 : 0); }
    public static Vec tile(int x, int y) { return new Vec(x * 16 + 8, y * 16 + 8); }
}
