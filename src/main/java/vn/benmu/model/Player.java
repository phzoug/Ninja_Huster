package vn.benmu.model;

import vn.benmu.combat.Weapon;
import vn.benmu.world.Tables;
import java.util.HashSet;
import java.util.Set;

public final class Player extends Actor {
    public record Hero(String id,String name,double health,double speed,double roll,double cooldown,String icon,
                       String flag,String power,String story,String clan) {
        public static Hero parse(String[] r) {
            return new Hero(r[0],r[1],Tables.number(r[2]),Tables.number(r[3]),Tables.number(r[4]),Tables.number(r[5]),
                r[6],r[7],r[8],r[9],r[10]);
        }
    }
    public enum State { IDLE, WALK, ATTACK, ROLL, HIT, ITEM, DEAD }
    public static final class Attack {
        public final Weapon weapon;
        public final Vec aim;
        public final long id;
        public final Set<Integer> struck=new HashSet<>();
        private boolean released,following;
        public Attack(Weapon weapon,Vec aim,long id) { this.weapon=weapon;this.aim=aim;this.id=id; }
        public boolean released() { return released; }
        public boolean releaseAt(double time) {
            if(released||time<weapon.definition().hit()) return false;
            released=true;return true;
        }
        public boolean followAt(double time) {
            if(following||weapon.definition().follow()==0||time<weapon.definition().follow()) return false;
            following=true;return true;
        }
    }
    private Hero hero;
    private State state=State.IDLE;
    private Attack attack;
    private double age,duration;
    private Vec committed=Vec.ZERO;
    public Player(Hero hero,Vec p) { super(p,hero.health());this.hero=hero; }
    public Hero hero() { return hero; }
    public void changeHero(Hero next,double extra) { hero=next;setMaxHealth(next.health()+extra);heal(maxHealth());reset(); }
    public State state() { return state; }
    public double age() { return age; }
    public double duration() { return duration; }
    public Attack attack() { return attack; }
    public Vec committed() { return committed; }
    public void startAttack(Weapon weapon,Vec aim,long id) {
        begin(State.ATTACK,weapon.definition().duration(),aim);
        attack=new Attack(weapon,aim,id);
    }
    public void begin(State next,double length,Vec direction) {
        state=next;duration=length;age=0;committed=direction;attack=null;
        if(next==State.ROLL||next==State.ATTACK) face(direction);
    }
    public void tick(double dt) { age+=dt; }
    public boolean locked() { return duration>0&&age<duration; }
    public void motion(boolean walking) {
        if(!alive()||locked()) return;
        State next=walking?State.WALK:State.IDLE;
        if(state!=next) begin(next,0,Vec.ZERO);
    }
    public void reset() { begin(State.IDLE,0,Vec.ZERO); }
    @Override public double radius() { return 4; }
}
