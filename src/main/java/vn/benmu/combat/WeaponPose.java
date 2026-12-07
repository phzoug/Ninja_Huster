package vn.benmu.combat;

import vn.benmu.model.Vec;
import static vn.benmu.world.Tables.*;

/** Anchor and orientation calibrated in the original sprite's pixel coordinates. */
public record WeaponPose(Vec grip, double nativeAngle, Motion motion, int scale) {
    public enum Motion { SWING, THRUST, DRAW, THROW, CAST }
    public static WeaponPose parse(String[] r) {
        return new WeaponPose(new Vec(number(r[1]),number(r[2])),Math.toRadians(number(r[3])),
            Motion.valueOf(r[4].toUpperCase(java.util.Locale.ROOT)),integer(r[5]));
    }
    public record Transform(Vec hand, Vec muzzle, double angle, boolean behind, boolean visible) {}
    public double sweep(double t, double hit, double reachArc) {
        if(motion!=Motion.SWING) return 0;
        double swing=Math.acos(Math.clamp(reachArc,-1,1));
        double active=Math.max(.025,hit*.42);
        if(t<hit-active) return -swing*Math.clamp(t/(hit-active),0,1);
        return swing*Math.max(-1,Math.min(1,(t-hit)/active));
    }
    public Transform transform(Vec feet, Vec aim, double time, Weapon.Definition weapon) {
        double hit=weapon.hit(), phase=Math.max(0,Math.min(1,time/weapon.duration()));
        double angle=aim.angle()+sweep(time,hit,weapon.arc());
        Vec weaponAxis=Vec.polar(angle);
        double wind=Math.max(0,1-Math.abs(time-hit)/Math.max(.05,hit));
        double extension=switch(motion) {
            case SWING -> 4+wind*4; case THRUST -> 4+wind*6;
            case DRAW -> 9-wind*3; case THROW -> 4+wind*6; case CAST -> 6+phase*3;
        };
        Vec hand=feet.add(new Vec(0,-7)).add(weaponAxis.mul(extension));
        Vec muzzle=hand.add(aim.mul(motion==Motion.DRAW?7:4));
        return new Transform(hand,muzzle,angle-nativeAngle,aim.y()<-.30,motion!=Motion.THROW||time<=hit);
    }
}
