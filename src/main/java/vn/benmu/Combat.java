package vn.benmu;

import java.util.*;
import vn.benmu.model.*;
import vn.benmu.combat.*;

/** Fixed-step combat. Render poses and release points come from the same attack clock. */
final class Combat {
    record Zone(Vec p,double radius,double begins,double ends,String effect,double damage,Enemy owner,Weapon weapon,Set<Integer> struck) {}
    static final class Stats {
        double dealt,received,last,ttk,criticalDamage;
        int hits,critical,status,attacks,misses;
        final Map<Long,Double> pending=new HashMap<>();
    }
    private final GameSession game;
    private final List<Projectile> shots=new ArrayList<>();
    private final List<Zone> zones=new ArrayList<>();
    private double swing,roll,flute,skill,invincible,guard,riposte,wardUntil,charm;
    private Vec ward;
    private long attackSerial;
    private Stats stats=new Stats();

    Combat(GameSession game) { this.game=game; }
    List<Projectile> shots() { return Collections.unmodifiableList(shots); }
    List<Zone> zones() { return Collections.unmodifiableList(zones); }
    Stats stats() { return stats; }
    double powerRemaining() { return remaining(skill); }
    double fluteRemaining() { return remaining(flute); }
    double invincibility() { return remaining(invincible); }
    Vec ward() { return remaining(wardUntil)>0?ward:null; }
    boolean guarded() { return remaining(guard)>0; }
    void resetStats() { stats=new Stats(); }
    void rest() { swing=roll=flute=skill=0;invincible=game.time()+.7; }
    void clearHostile() { shots.removeIf(s->!s.friendly);zones.removeIf(z->z.owner()!=null); }
    void resetScene() {
        shots.clear();zones.clear();ward=null;wardUntil=0;
        guard=0;riposte=0;invincible=game.time()+.38;
    }
    private double remaining(double end) { return Math.max(0,end-game.time()); }
    private boolean ready(double end) { return remaining(end)==0||game.lab!=null&&game.lab.noCooldown; }
    void add(Projectile shot) { if(shots.size()<260) shots.add(shot); }
    void zone(Vec p,double radius,double warning,String effect,double damage,Enemy owner,Weapon playerWeapon) {
        if(zones.size()<160) zones.add(new Zone(p,radius,game.time()+warning,game.time()+warning+.28,
            effect,damage,owner,playerWeapon,new HashSet<>()));
    }
    void updatePlayer(double dt,GameSession.Input input) {
        var p=game.player(); double now=game.time();
        p.tick(dt);
        if(p.attack()!=null) {
            var attack=p.attack();
            if(attack.releaseAt(p.age())) {
                game.sound(attack.weapon.definition().sound());
                attack.weapon.attack(context(p,attack,attack.weapon.definition().hit()));
            }
            if(attack.followAt(p.age())) {
                attack.struck.clear();
                attack.weapon.attack(context(p,attack,attack.weapon.definition().follow()));
            }
            if(attack.weapon.pose().motion()==WeaponPose.Motion.SWING) {
                double impact=attack.weapon.definition().hit();
                double span=Math.max(.025,impact*.42);
                if(Math.abs(p.age()-impact)<=span||Math.abs(p.age()-dt-impact)<=span) strike(p,attack,p.age());
            }
        }
        Vec aim=input.aim().length()>0?input.aim().unit():input.movement().length()>0?input.movement().unit():p.direction();
        if(input.lure()&&!p.locked()) game.distract(aim);
        boolean canRoll=!p.locked()||p.attack()!=null&&p.attack().released()&&p.age()>p.duration()-.12;
        if(input.roll()&&canRoll&&ready(roll)) {
            Vec dir=input.movement().length()>0?input.movement().unit():aim;
            p.begin(Player.State.ROLL,.24,dir); roll=now+p.hero().roll()-(game.progress().has("smithQuest")?.18:0);
            riposte=now+1.5;game.sound("roll");return;
        }
        if(p.locked()) return;
        if(input.flute()&&ready(flute)&&(game.progress().has("letter")||game.lab!=null)) {
            p.begin(Player.State.ITEM,.24,aim);
            flute=now+(game.progress().has("reedCache")?3.1:4.8);game.castFlute();return;
        }
        if(input.power()&&ready(skill)&&usePower(aim)) { skill=now+p.hero().cooldown();return; }
        if(input.ration()&&p.health()<p.maxHealth()&&game.items().rations()>0) { game.channelHeal(true);return; }
        if(input.attack()&&ready(swing)) {
            Weapon weapon=game.data.weapons.get(game.items().weapon());var d=weapon.definition();
            long id=++attackSerial;p.startAttack(weapon,aim,id);swing=now+d.cooldown();
            if(d.damage()>0) { stats.attacks++;stats.pending.put(id,now+d.duration()+Math.max(d.life(),1.1)); }
        }
    }
    private boolean usePower(Vec aim) {
        var p=game.player();Vec at=p.position();
        switch(p.hero().id()) {
            case "lua" -> { p.begin(Player.State.ROLL,.28,aim);riposte=game.time()+1.5;game.sound("roll");return true; }
            case "an" -> {
                if(p.health()>=p.maxHealth()) return false;
                game.channelHeal(false);return true;
            }
            case "ron" -> guard=game.time()+1.6;
            case "tram" -> {
                Set<Integer> touched=new HashSet<>();
                for(int i=-1;i<=1;i++) add(new Projectile(at.add(new Vec(0,-7)).add(aim.mul(11)),
                    Vec.polar(aim.angle()+i*.22).mul(212),Projectile.Art.ARROW,2,.62,1,true,null,touched,0));
            }
            case "hong" -> {
                for(int i=-1;i<=1;i++) {
                    Vec target=at.add(aim.mul(38)).add(Vec.polar(aim.angle()+Math.PI/2).mul(i*19));
                    if(game.map().clear(at,target)) zone(target,19,.20,"flame",1,null,game.data.weapons.get("ember"));
                }
            }
            default -> {
                for(var e:game.enemies()) if(!e.definition.boss()&&e.alive()&&e.position().distance(at)<43) {
                    e.interrupt(.69);
                    Vec away=e.position().sub(at).unit().mul(12);
                    e.moveTo(game.map().slide(e.position(),away,e.radius(),e.definition.air(),false));
                }
            }
        }
        p.begin(Player.State.ITEM,.27,aim);game.fx("ring",at,32,32,4,.46);game.sound("switch");
        return true;
    }
    private Weapon.Context context(Player p,Player.Attack attack,double when) {
        return new Weapon.Context() {
            @Override public Vec feet() { return p.position(); }
            @Override public Vec aim() { return attack.aim; }
            @Override public long attackId() { return attack.id; }
            @Override public Set<Integer> struck() { return attack.struck; }
            @Override public Vec muzzle() {
                return attack.weapon.pose().transform(p.position(),attack.aim,when,attack.weapon.definition()).muzzle();
            }
            @Override public void projectile(Projectile shot) { add(shot); }
            @Override public void melee(Weapon weapon) { strike(p,attack,when); }
            @Override public void ward() {
                ward=p.position();wardUntil=game.time()+2;game.fx("ring",ward,32,32,4,.66);
            }
            @Override public void bomb(Vec aim,Weapon weapon) {
                Vec p=game.map().slide(game.player().position(),aim.mul(63),2,true,false);
                zone(p,29,.63,"flame",weapon.definition().damage(),null,weapon);
            }
        };
    }
    private void strike(Player p,Player.Attack attack,double when) {
        var d=attack.weapon.definition();
        if(d.trait().equals("lunge")) game.movePlayer(attack.aim.mul(14));
        Vec origin=p.position();
        for(Enemy enemy:game.enemies()) {
            if(!enemy.alive()||attack.struck.contains(enemy.serial)) continue;
            Vec gap=enemy.position().sub(origin);
            double angle=attack.aim.angle()+attack.weapon.pose().sweep(when,d.hit(),d.arc());
            Vec axis=Vec.polar(angle);
            double tolerance=Math.atan2(enemy.radius()+4,Math.max(1,gap.length()));
            double threshold=attack.weapon.pose().motion()==WeaponPose.Motion.SWING
                ? Math.max(d.arc(),Math.cos(tolerance+.16)) : d.arc();
            if(gap.length()>d.reach()+enemy.radius()||gap.unit().dot(axis)<threshold||
                !game.map().clear(origin,enemy.position())) continue;
            double amount=d.damage();
            if(d.trait().equals("opening")&&enemy.state()==Enemy.State.RECOVER) amount+=2;
            if(d.trait().equals("waterside")&&Set.of("mollusc","axolot","squid","frog","fish").contains(enemy.definition.id())) amount+=2;
            if(d.trait().equals("riposte")&&remaining(riposte)>0) amount+=2;
            if(d.id().equals("ninjaku")&&when==d.follow()) amount=1;
            impact(enemy,attack.weapon,amount,attack.id);
            attack.struck.add(enemy.serial);
        }
    }
    void impact(Enemy enemy,Weapon weapon,double amount,long attackId) {
        if(!enemy.alive()) return;
        String id=enemy.definition.id();
        String trait=weapon==null?"":weapon.definition().trait();
        boolean heavy=weapon!=null&&Set.of("hammer","pickaxe","bigSword").contains(weapon.definition().id());
        if((id.equals("lantern")||id.equals("samurai")&&enemy.state()==Enemy.State.TELL)
                &&enemy.state()!=Enemy.State.RECOVER&&!heavy && game.lab==null) {
            game.fx("ring",enemy.position(),32,32,4,.28);game.sound("clack");return;
        }
        if(game.lab!=null) amount*=game.lab.damage;
        boolean critical=game.lab!=null&&Math.random()<game.lab.crit;
        if(critical) amount*=2;
        double actual=enemy.receive(amount);
        if(actual>0) {
            stats.hits++;stats.dealt+=actual;stats.last=actual;stats.pending.remove(attackId);
            if(critical) { stats.critical++;stats.criticalDamage+=actual; }
            game.fx("hit",enemy.position().add(new Vec(0,-7)),32,32,4,.19);
        }
        if(!enemy.alive()) { stats.ttk=enemy.lived();game.die(enemy);return; }
        if(heavy&&id.equals("samurai")) enemy.interrupt(1.3);
        if(weapon==null) return;
        boolean slow=weapon.definition().chill()||Set.of("wand","net").contains(weapon.definition().id());
        if(slow&&!enemy.definition.boss()) { enemy.chill(2.2);enemy.interrupt(.38);stats.status++; }
        if(weapon.definition().burn()&&(!enemy.definition.boss()||enemy.state()==Enemy.State.RECOVER)) { enemy.burn();stats.status++; }
        if(!enemy.definition.boss()&&Set.of("scatter","pull").contains(trait)) {
            Vec delta=enemy.position().sub(game.player().position()).unit().mul(trait.equals("pull")?-13:14);
            enemy.moveTo(game.map().slide(enemy.position(),delta,enemy.radius(),enemy.definition.air(),false));
        }
    }
    boolean damagePlayer(double amount) {
        var p=game.player();
        if(game.lab!=null&&game.lab.god||remaining(invincible)>0||p.state()==Player.State.ROLL||!p.alive()) return false;
        if(guarded()) { guard=0;riposte=game.time()+1.5;game.sound("clack");return false; }
        if(game.progress().has("keeperQuest")&&amount>=2&&remaining(charm)==0) { charm=game.time()+14;amount--; }
        if(game.lab!=null) amount=Math.max(0,amount-game.lab.defense);
        if(amount<=0) return false;
        stats.received+=p.takeDamage(amount);invincible=game.time()+.82;
        p.begin(Player.State.HIT,.23,Vec.ZERO);game.sound("ouch");return true;
    }
    void update(double dt) {
        for(var shot:List.copyOf(shots)) {
            if(!shots.contains(shot)) continue;
            Vec old=shot.position();
            if(shot.art==Projectile.Art.BONE&&shot.age()>.35) {
                Vec back=game.player().position().sub(old);
                if(back.length()<10) { shots.remove(shot);continue; }
                shot.steer(back.unit().mul(179));
            }
            Vec p=shot.advance(dt);
            if(shot.exhausted()||!game.map().clear(old,p)) { shots.remove(shot);continue; }
            if(shot.friendly) {
                for(var enemy:game.enemies()) if(enemy.alive()&&enemy.position().add(new Vec(0,-5)).distance(p)<=enemy.radius()+6
                        &&shot.struck.add(enemy.serial)) {
                    impact(enemy,shot.weapon,shot.damage,shot.attackId);shot.consume();
                    if(shot.exhausted()) { shots.remove(shot);break; }
                }
            } else {
                var active=game.player().attack();
                if(ward()!=null&&p.distance(ward)<30) { shots.remove(shot);continue; }
                var playerPoint=game.player().position().add(new Vec(0,-5));
                if(p.distance(playerPoint)<9) {
                    if(active!=null&&active.weapon.definition().trait().equals("parry")) {
                        add(new Projectile(p,shot.velocity().mul(-1.2),shot.art,2,.7,1,true,active.weapon,new HashSet<>(),active.id));
                        game.sound("clack");
                    } else game.damagePlayer(shot.damage);
                    shots.remove(shot);
                }
            }
        }
        for(var z:List.copyOf(zones)) {
            // This snapshot may outlive a boss's death and the purge of its hostile zones.
            if(!zones.contains(z)||z.owner()!=null&&!z.owner().alive()) continue;
            if(game.time()>=z.ends()) { zones.remove(z);continue; }
            if(game.time()<z.begins()) continue;
            if((z.owner()!=null||z.weapon()!=null&&z.weapon().definition().bomb())
                    &&game.player().position().distance(z.p())<z.radius()&&z.struck().add(-1)) game.damagePlayer(z.damage());
            if(z.weapon()!=null) for(var enemy:game.enemies()) {
                if(enemy.alive()&&enemy.position().distance(z.p())<z.radius()+enemy.radius()&&z.struck().add(enemy.serial))
                    impact(enemy,z.weapon(),z.damage(),0);
            }
        }
        var it=stats.pending.entrySet().iterator();
        while(it.hasNext()) if(it.next().getValue()<=game.time()) { it.remove();stats.misses++; }
    }
}
