package vn.benmu;

import java.util.*;
import vn.benmu.model.Vec;

/** Individual positioning profiles and scoring based on observed motion, range and recent attacks. */
final class BossTactics {
    record Profile(double near,double far,double speed,double orbit,double leash) {}
    private static final Map<String,Profile> PROFILES=Map.ofEntries(
        Map.entry("bamboo",new Profile(24,49,35,.20,132)),
        Map.entry("frog",new Profile(40,70,43,.57,132)),
        Map.entry("squid",new Profile(66,104,30,.62,118)),
        Map.entry("samurai",new Profile(18,43,46,.28,137)),
        Map.entry("tengu",new Profile(60,94,52,.88,142)),
        Map.entry("raccoonBoss",new Profile(30,64,51,.91,144)),
        Map.entry("cyclops",new Profile(62,111,31,.42,137)),
        Map.entry("slimeBoss",new Profile(38,70,30,.26,125)),
        Map.entry("flameBoss",new Profile(56,94,35,.56,134)),
        Map.entry("spiritBoss",new Profile(52,88,43,.82,141)),
        Map.entry("dragonBoss",new Profile(67,111,47,.94,151)));
    private static final Set<String> AREA=Set.of("pools","cross","decoy","embers","haunt","gale","orbit");
    private static final Set<String> CLOSE=Set.of("stomp","stamp","guard","pounce","slash");
    private final Profile profile;
    private final List<Enemy.Pattern> patterns;
    private final Map<String,Double> cooldowns=new HashMap<>();
    private String last="", decision="Theo dõi";
    private double nextPlan;
    private Vec anchor;
    private Vec observed=Vec.ZERO, velocity=Vec.ZERO;
    private double sampledAt;
    private double idle;
    private int side;

    BossTactics(String id,List<Enemy.Pattern> patterns,int serial) {
        this.profile=Objects.requireNonNull(PROFILES.get(id),id);
        this.patterns=patterns;side=(serial%2==0?1:-1);
    }
    Enemy.Pattern choose(Enemy enemy,GameSession game,double range) {
        Enemy.Pattern answer=null;double best=Double.NEGATIVE_INFINITY;
        double lateral=Math.abs(velocity.dot(enemy.position().sub(game.player().position()).unit()));
        double pace=velocity.length();
        for(var option:patterns) {
            if(range>option.reach()||cooldowns.getOrDefault(option.id(),0.0)>game.time()) continue;
            String id=option.id();
            if(id.equals("split")&&enemy.stage()==1) continue;
            double score=(id.equals(last)?-28:12)+Math.min(18,option.reach()-range)*.39;
            if(CLOSE.contains(id)) score+=range<profile.near()+11?22:-9;
            if(AREA.contains(id)) score+=Math.max(0,pace-lateral)*.38+enemy.stage()*2;
            if(id.equals("leap")||id.equals("jump")||id.equals("slash")) score+=lateral*.21;
            if(id.equals("split")) score+=range>50?10:-15;
            if(score>best) {best=score;answer=option;}
        }
        return answer;
    }
    void used(Enemy.Pattern pattern,double time) {
        cooldowns.put(pattern.id(),time+pattern.tell()+pattern.recovery()+2.15);
        last=pattern.id();anchor=null;
    }
    void observe(GameSession game) {
        if(game.time()<sampledAt+.12) return;
        Vec p=game.player().position();
        velocity=sampledAt==0?Vec.ZERO:p.sub(observed).mul(1/(game.time()-sampledAt));
        if(velocity.length()>130) velocity=velocity.unit().mul(130);
        observed=p;sampledAt=game.time();
    }
    Vec aim(Enemy.Pattern pattern,GameSession game) {
        Vec p=game.player().position();
        if(!AREA.contains(pattern.id())) return p;
        return p.add(velocity.mul(.14));
    }
    Vec reposition(Enemy enemy,GameSession game) {
        Vec p=enemy.position(),player=game.player().position(),toward=player.sub(p);
        double distance=toward.length();
        if(toward.length()<1) toward=enemy.direction();
        if(anchor==null||game.time()>=nextPlan||anchor.distance(p)<4) {
            nextPlan=game.time()+.24;
            Vec axis=toward.unit();
            Vec tangent=new Vec(-axis.y(),axis.x()).mul(side);
            boolean returnHome=p.distance(enemy.origin)>profile.leash();
            boolean line=game.map().clear(p,player);
            Vec preferred;
            if(returnHome) { decision="Về vùng giao tranh";preferred=enemy.origin.sub(p).unit(); }
            else if(distance>profile.far()||!line) {
                decision=line?"Áp sát":"Vòng vật cản";
                preferred=axis.mul(.91).add(tangent.mul(profile.orbit()*.65)).unit();
            } else if(distance<profile.near()-8&&profile.orbit()>.35) {
                decision="Tạo khoảng cách";
                preferred=axis.mul(-.85).add(tangent.mul(.55)).unit();
            } else {
                decision="Đổi góc tấn công";
                preferred=tangent.mul(profile.orbit()).add(axis.mul(distance>profile.near()+4?.40:.09)).unit();
            }
            anchor=search(enemy,game,preferred,distance,returnHome);
            if(anchor.distance(p)<3) {decision="Va chạm · thử phía đối diện";side=-side;}
        }
        return anchor;
    }
    private Vec search(Enemy e,GameSession g,Vec preferred,double formerRange,boolean returnHome) {
        Vec p=e.position();Vec best=p;
        double bestScore=Double.NEGATIVE_INFINITY;
        for(int i=0;i<9;i++) {
            double offset=i==0?0:((i+1)/2)*.49*(i%2==0?-side:side);
            Vec ray=Vec.polar(preferred.angle()+offset);
            Vec next=g.map().slide(p,ray.mul(26),e.radius(),e.definition.air(),false);
            double walked=p.distance(next);
            if(walked<5) continue;
            double home=next.distance(e.origin);
            if(home>profile.leash()+20&&home>p.distance(e.origin)) continue;
            double desired=returnHome?0:Math.clamp(formerRange,profile.near(),profile.far());
            double gap=returnHome?home:next.distance(g.player().position());
            boolean sight=g.map().clear(next,g.player().position());
            double score=walked*.56+ray.dot(preferred)*13-Math.abs(gap-desired)*.30+(sight?5:0);
            if(score>bestScore) {bestScore=score;best=next;}
        }
        return best;
    }
    void recordMove(boolean moved,double dt) { idle=moved?0:idle+dt; }
    void waitFor(String reason,double dt) { decision=reason;idle+=dt; }
    double speed() { return profile.speed(); }
    double idle() {return idle;}
    String decision() {return decision;}
    Vec anchor() {return anchor;}
    double readyIn(String name,double now) {return Math.max(0,cooldowns.getOrDefault(name,0.0)-now);}
}
