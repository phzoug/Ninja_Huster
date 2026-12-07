package vn.benmu.combat;

import vn.benmu.model.Vec;
import java.util.Set;

public final class Projectile {
    public enum Art {
        ARROW("arrow",13,5,1,0), TWIN("twinArrow",13,5,1,0),
        KUNAI("kunai",16,16,1,-45), STAR("stars",15,15,1,0),
        BONE("bone",7,12,1,-90), ORB("orb",16,16,4,-90),
        FIRE("fireShot",16,16,4,-45), ICE("windShot",16,10,9,180),
        THORN("thorn",24,20,4,0), FEATHER("feather",16,16,1,-90),
        GHOST("ghostShot",53,35,8,0), MOON("windShot",16,10,9,180);
        public final String id;
        public final int w,h,frames;
        public final double nativeAngle;
        Art(String id,int w,int h,int frames,double nativeDegrees) {
            this.id=id;this.w=w;this.h=h;this.frames=frames;nativeAngle=Math.toRadians(nativeDegrees);
        }
        public double angle(Vec velocity,double age) {
            return this==STAR ? age*17 : velocity.angle()-nativeAngle;
        }
        static Art from(String id) {
            return switch(id) {
                case "arrow" -> ARROW; case "twinArrow" -> TWIN; case "kunai" -> KUNAI;
                case "stars" -> STAR; case "bone" -> BONE; case "orb" -> ORB;
                case "fireShot" -> FIRE; case "windShot" -> ICE;
                default -> throw new IllegalArgumentException("Projectile: "+id);
            };
        }
    }
    private Vec position,velocity;
    private double age;
    private int remaining;
    public final Art art;
    public final double damage,life;
    public final boolean friendly;
    public final Weapon weapon;
    public final Set<Integer> struck;
    public final long attackId;

    public Projectile(Vec position, Vec velocity, Art art, double damage, double life, int hits,
                      boolean friendly, Weapon weapon, Set<Integer> struck, long attackId) {
        this.position=position;this.velocity=velocity;this.art=art;this.damage=damage;this.life=life;
        this.remaining=hits;this.friendly=friendly;this.weapon=weapon;this.struck=struck;this.attackId=attackId;
    }
    public Vec position() { return position; }
    public Vec velocity() { return velocity; }
    public double age() { return age; }
    public double rotation() { return art.angle(velocity,age); }
    public void steer(Vec next) { velocity=next; }
    public Vec advance(double dt) { age+=dt;position=position.add(velocity.mul(dt));return position; }
    public boolean exhausted() { return age>=life||remaining<=0; }
    public void consume() { remaining--; }
}
