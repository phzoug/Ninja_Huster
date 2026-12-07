package vn.benmu.combat;

import java.util.Set;
import vn.benmu.model.Vec;
import static vn.benmu.world.Tables.*;

/** Runtime dispatch is shared by the player and the developer test bench. */
public abstract class Weapon {
    public record Definition(String id,String name,String icon,String hand,String unlock,double damage,double reach,
        double arc,double cooldown,double duration,double hit,String sound,String shot,double speed,double life,int hits,
        int count,double spread,String trait,boolean bomb,boolean burn,boolean chill,String help,String source,double follow) {
        public static Definition parse(String[] r) {
            return new Definition(r[0],r[1],r[2],r[3],r[4],number(r[5]),number(r[6]),number(r[7]),
                number(r[8]),number(r[9]),number(r[10]),r[11],r[12],number(r[13]),number(r[14]),
                integer(r[15]),integer(r[16]),number(r[17]),r[18],r[19].equals("1"),r[20].equals("1"),
                r[21].equals("1"),r[22],r[23],number(r[24]));
        }
    }
    public interface Context {
        Vec feet();
        Vec aim();
        Vec muzzle();
        long attackId();
        Set<Integer> struck();
        void melee(Weapon weapon);
        void projectile(Projectile projectile);
        void bomb(Vec aim, Weapon weapon);
        void ward();
    }
    private final Definition definition;
    private final WeaponPose pose;
    protected Weapon(Definition definition,WeaponPose pose) {
        this.definition=definition;this.pose=pose;
        if(definition.hit()>=definition.duration() || definition.hit()<0 || definition.cooldown()<definition.duration())
            throw new IllegalArgumentException("Nhịp đòn không hợp lệ: "+definition.id());
    }
    public final Definition definition() { return definition; }
    public final WeaponPose pose() { return pose; }
    public abstract void attack(Context context);

    public static Weapon create(Definition d,WeaponPose p) {
        if(d.bomb() || d.trait().equals("ward") || d.trait().equals("fish")) return new UtilityWeapon(d,p);
        if(!d.shot().isEmpty()||Set.of("bow","wand","bone").contains(d.id())) return new ProjectileWeapon(d,p);
        return new MeleeWeapon(d,p);
    }
    public static final class MeleeWeapon extends Weapon {
        private MeleeWeapon(Definition d,WeaponPose p) { super(d,p); }
        @Override public void attack(Context context) {
            context.melee(this);
            if(definition().trait().equals("moon")) {
                context.projectile(new Projectile(context.muzzle(),context.aim().mul(104),Projectile.Art.MOON,
                    1,.23,3,true,this,context.struck(),context.attackId()));
            }
        }
    }
    public static final class ProjectileWeapon extends Weapon {
        private ProjectileWeapon(Definition d,WeaponPose p) { super(d,p); }
        @Override public void attack(Context context) {
            Definition d=definition();
            String shot=d.shot();
            double speed=d.speed(),life=d.life();
            if(shot.isEmpty()) {
                switch(d.id()) {
                    case "bow" -> { shot="arrow";speed=205;life=.82; }
                    case "wand" -> { shot="orb";speed=148;life=1.1; }
                    case "bone" -> { shot="bone";speed=165;life=.95; }
                    default -> throw new IllegalStateException(d.id());
                }
            }
            int count=Math.max(1,d.count());
            for(int i=0;i<count;i++) {
                double angle=context.aim().angle()+(i-(count-1)/2.0)*d.spread();
                context.projectile(new Projectile(context.muzzle(),Vec.polar(angle).mul(speed),Projectile.Art.from(shot),
                    d.damage(),life,Math.max(1,d.hits()),true,this,context.struck(),context.attackId()));
            }
        }
    }
    public static final class UtilityWeapon extends Weapon {
        private UtilityWeapon(Definition d,WeaponPose p) { super(d,p); }
        @Override public void attack(Context context) {
            if(definition().bomb()) context.bomb(context.aim(),this);
            else if(definition().trait().equals("ward")) context.ward();
        }
    }
}
