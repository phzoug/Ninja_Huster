package vn.benmu;

import vn.benmu.model.*;
import vn.benmu.combat.Projectile;
import java.util.*;
import static vn.benmu.world.Tables.*;

/** AI states share timing rules. The registered strategy owns the attack pattern. */
class Enemy extends Actor {
    record Definition(String id,String name,double hp,double radius,double aggro,boolean boss,String flag,
                      String profile,boolean air,String hint,String lore,String reward,int coins) {
        static Definition parse(String[] r) {
            return new Definition(r[0],r[1],number(r[2]),number(r[3]),number(r[4]),r[5].equals("1"),
                r[6],r[7],r[8].equals("1"),r[9],r[10],r[11],integer(r[12]));
        }
    }
    enum State { WATCH, CHASE, REPOSITION, TELL, ATTACK, RECOVER }
    record Cue(Vec from,Vec to,double radius) {
        static Cue area(Vec center,double r) { return new Cue(center,center,r); }
        static Cue ray(Vec from,Vec to) { return new Cue(from,to,0); }
    }
    record Pattern(String id,double reach,double tell,double recovery,Action action,Preview preview) {
        Pattern(String id,double reach,double tell,double recovery,Action action) {
            this(id,reach,tell,recovery,action,(e,g)->List.of(Cue.area(e.target(),15)));
        }
    }
    @FunctionalInterface interface Preview { List<Cue> build(Enemy enemy,GameSession game); }
    @FunctionalInterface interface Action { void execute(Enemy enemy, GameSession game); }
    @FunctionalInterface interface Strategy { Pattern pick(Enemy enemy,GameSession game); }
    final Definition definition;
    final Vec origin;
    final int serial;
    final boolean labSpawned;
    private final Strategy strategy;
    private BossTactics tactics;
    private State state=State.WATCH;
    private Pattern pattern,forced;
    private List<Cue> cues=List.of();
    private Vec target=Vec.ZERO;
    private double age,cooldown=.22,slow,stun,burn,flash,aliveTime;
    private boolean engaged,stationary,moving,split;
    private int sequence;
    private int stage=1,attackStage=1;

    Enemy(Definition d,Vec position,int serial,boolean labSpawned,Strategy strategy) {
        super(position,d.hp());
        this.definition=d;this.origin=position;this.serial=serial;this.labSpawned=labSpawned;this.strategy=strategy;
    }
    @Override public double radius() { return definition.radius(); }
    State state() { return state; }
    Vec target() { return target; }
    Vec aim() { var v=target.sub(position()).unit();return v.length()==0?direction():v; }
    double age() { return age; }
    double flash() { return flash; }
    double lived() { return aliveTime; }
    double idleSeconds() { return tactics==null?0:tactics.idle(); }
    String decision() { return tactics==null?state.toString():tactics.decision(); }
    Vec plannedStep() { return tactics==null?null:tactics.anchor(); }
    double readyIn(String attack,double at) { return tactics==null?0:tactics.readyIn(attack,at); }
    double remaining() { return Math.max(0,cooldown); }
    int stage() { return stage; }
    int attackStage() { return attackStage; }
    boolean moving() { return moving; }
    boolean engaged() { return engaged; }
    String attackName() { return pattern==null?"":pattern.id(); }
    List<Cue> cues() { return cues; }
    double tellProgress() { return pattern==null?0:Math.min(1,age/pattern.tell()); }
    void stationary(boolean value) { stationary=value; }
    void chill(double time) { slow=time; }
    void burn() { if(burn<=0) burn=1.1; }
    void interrupt(double duration) { stun=duration; transition(State.RECOVER); }
    void alert() { engaged=true; }
    void force(Pattern attack) { forced=Objects.requireNonNull(attack); engaged=true;stationary=false;cooldown=0;transition(State.CHASE); }
    void forceStage(int n) {
        if(!definition.boss()||n<1||n>3) throw new IllegalArgumentException("Giai đoạn boss 1–3");
        heal(maxHealth());
        takeDamage(maxHealth()*(n==1?0:n==2?.37:.68));stage=n;engaged=true;
    }
    double receive(double value) { flash=.16;alert();return takeDamage(value); }

    void update(GameSession game,double dt) {
        age+=dt;aliveTime+=dt;flash=Math.max(0,flash-dt); moving=false;
        if(burn>0 && (burn-=dt)<=0) game.impact(this,null,1,0);
        if(!alive()||stationary) { if(tactics!=null&&stationary) tactics.waitFor("Đứng yên theo thiết lập",dt);return; }
        if(stun>0) { stun-=dt;if(tactics!=null) tactics.waitFor("Bị gián đoạn",dt);return; }
        if(tactics!=null&&engaged) tactics.observe(game);
        slow=Math.max(0,slow-dt);cooldown=Math.max(0,cooldown-dt);
        double distance=position().distance(game.player().position());
        if(definition.boss()) {
            double ratio=health()/maxHealth();
            stage=ratio<=.35?3:ratio<=.68?2:1;
            if(definition.id().equals("slimeBoss")&&stage>=2&&!split) {
                split=true;game.summon(this,"slime",3);
            }
        }
        double detection=definition.aggro()*(game.sneaking()&&!definition.boss()?.49:1);
        if(distance<detection && game.map().clear(position(),game.player().position())) {
            if(!engaged&&definition.boss()) game.announce(definition.name()+" · "+definition.hint());
            engaged=true;if(state==State.WATCH) transition(State.CHASE);game.progress().observe(definition.id());
        }
        if(game.lure()!=null&&!definition.boss()&&state!=State.TELL&&state!=State.ATTACK
                &&position().distance(game.lure())<95&&distance>25) {
            move(game,game.lure(),41,dt);return;
        }
        if(state==State.TELL) {
            if(tactics!=null) tactics.waitFor("Báo đòn · "+pattern.id(),dt);
            if(age>=pattern.tell()) {
                transition(State.ATTACK);
                pattern.action().execute(this,game);
            }
            return;
        }
        if(state==State.ATTACK) {
            if(tactics!=null) tactics.waitFor("Thi triển · "+pattern.id(),dt);
            if(age>=.24) transition(State.RECOVER);
            return;
        }
        if(state==State.RECOVER) {
            if(tactics!=null) tactics.waitFor("Hồi phục · có thể phản công",dt);
            if(age>=Math.max(.25,pattern==null?.6:pattern.recovery()) && stun<=0) {
                cooldown=definition.boss()?.2:.42;transition(engaged?State.CHASE:State.WATCH);
            }
            return;
        }
        if(!engaged) {
            if(distance<125&&origin.distance(position())<38)
                move(game,origin.add(new Vec(12*Math.cos(game.time()+serial),8*Math.sin(game.time()+serial))),15,dt);
            return;
        }
        if(tactics!=null) {
            Pattern option=forced!=null?forced:tactics.choose(this,game,distance);
            if(cooldown==0&&option!=null&&(forced!=null||game.map().clear(position(),game.player().position()))) {
                boolean manual=forced!=null;
                startAttack(option,manual?game.player().position():tactics.aim(option,game),game);
                tactics.used(option,game.time());
                game.sound("warn");
            } else if(forced==null) {
                if(state!=State.REPOSITION) transition(State.REPOSITION);
                move(game,tactics.reposition(this,game),tactics.speed(),dt);
                tactics.recordMove(moving,dt);
            }
            return;
        }
        Pattern next=strategy.pick(this,game);
        boolean ranged=next.reach()>65;
        if(cooldown==0&&(forced!=null||distance<=next.reach()&&game.map().clear(position(),game.player().position()))) {
            startAttack(next,game.player().position(),game);
            return;
        }
        if(ranged&&distance<28) move(game,position().add(position().sub(game.player().position())),41,dt);
        else if(distance>(ranged?next.reach()*.72:15)) {
            Vec desired=game.player().position();
            if(definition.profile().equals("flank")&&distance>32)
                desired=desired.add(Vec.polar(game.time()*3+serial).mul(21));
            move(game,desired,definition.boss()?36:definition.profile().equals("tank")?33:57,dt);
        }
    }
    private void startAttack(Pattern next,Vec point,GameSession game) {
        pattern=next;forced=null;sequence++;target=point;attackStage=stage;
        face(aim());cues=List.copyOf(next.preview().build(this,game));transition(State.TELL);
    }
    private void transition(State next) { state=next;age=0; }
    private void move(GameSession g,Vec goal,double speed,double dt) {
        Vec p=position(),direction=goal.sub(p).unit();
        if(direction.length()==0) return;
        Vec delta=direction.mul(speed*dt*(slow>0?.48:1)*g.enemyPace());
        Vec next=g.map().slide(p,delta,radius(),definition.air(),false);
        if(next.distance(p)<.01) {
            double tilt=(serial%2==0?1:-1)*Math.PI/2;
            next=g.map().slide(p,Vec.polar(direction.angle()+tilt).mul(delta.length()),radius(),definition.air(),false);
        }
        moveTo(next); moving=next.distance(p)>.01;if(moving) face(next.sub(p));
        target=goal;
    }
    int sequence() { return sequence; }

    static final class Factory {
        private final Map<String,List<Pattern>> bossPatterns=BossPatterns.all();
        private final Map<String,Pattern> fields=BossPatterns.regular();
        Enemy spawn(Definition d,Vec p,int serial,boolean lab) {
            if(d.boss()) {
                Enemy boss=new Boss(d,p,serial,lab,(e,g)->null);
                boss.tactics=new BossTactics(d.id(),patterns(d.id()),serial);
                return boss;
            }
            return new Enemy(d,p,serial,lab,(e,g)->fields.getOrDefault(d.profile(),fields.get("pounce")));
        }
        List<Pattern> patterns(String id) { return bossPatterns.getOrDefault(id,List.of()); }
    }
    private static final class Boss extends Enemy {
        Boss(Definition d,Vec p,int serial,boolean lab,Strategy strategy) { super(d,p,serial,lab,strategy); }
    }
}
