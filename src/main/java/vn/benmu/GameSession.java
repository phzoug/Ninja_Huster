package vn.benmu;

import java.io.IOException;
import java.util.*;
import java.util.function.Consumer;
import vn.benmu.model.*;
import vn.benmu.world.*;
import vn.benmu.combat.*;

/** All mutable gameplay belongs to one session. The developer lab owns another session. */
final class GameSession {
    enum Mode { PLAY, DIALOG, VERDICT, DEAD, SHOP }
    enum Difficulty {
        NORMAL(1,1,0), HARD(1.12,1.25,2), NIGHTMARE(1.27,1.60,4);
        final double pace,damage;
        final int coins;
        Difficulty(double pace,double damage,int coins) { this.pace=pace;this.damage=damage;this.coins=coins; }
    }
    record Input(Vec movement,Vec aim,boolean attack,boolean roll,boolean interact,boolean flute,
                 boolean power,boolean ration,boolean sneak,boolean lure) {
        static final Input NONE=new Input(Vec.ZERO,Vec.ZERO,false,false,false,false,false,false,false,false);
    }
    record Fx(String art,Vec position,int width,int height,int frames,double start,double life) {}
    record Pickup(String item,Vec position,int count) {}
    static final class LabRules {
        boolean god,ghost,gates,freeze,freeRations,noCooldown,resist;
        double speed=0,damage=1,defense=0,crit=0;
    }

    final Content data;
    final LabRules lab;
    final Combat combat;
    final Enemy.Factory factory=new Enemy.Factory();
    final QuestController quests;
    final NavigationSystem navigation;
    final SessionTrace trace=new SessionTrace();
    private final SaveStore saves;
    private final Consumer<String> audio;
    private final List<Enemy> enemies=new ArrayList<>();
    private final List<Fx> effects=new ArrayList<>();
    private final List<Pickup> pickups=new ArrayList<>();
    private final Set<String> defeated=new HashSet<>();
    private final Set<String> revealed=new HashSet<>();
    private final Progress progress;
    private final Inventory items;
    private String checkpoint;
    private Vec checkpointPosition;
    private WorldMap map;
    private Player player;
    private Difficulty difficulty;
    private Mode mode=Mode.PLAY;
    private double time,noticeUntil,lureUntil;
    private Vec lure,raw=Vec.ZERO,motion=Vec.ZERO;
    private boolean sneaking;
    private int serial,blocked,scene;
    private String notice="";
    private String musicOverride="";
    private Consume healing;
    private Content.Story dialogue;
    private Runnable finish;
    private int page;
    private record Consume(double done,boolean ration) {}

    GameSession(Content data,SaveStore saves,SaveStore.Run run,Consumer<String> audio,boolean dev) {
        this.data=data;this.saves=saves;this.audio=audio;lab=dev?new LabRules():null;
        progress=run.progress();items=run.inventory();
        difficulty=Difficulty.valueOf(run.difficulty().toUpperCase(Locale.ROOT));
        combat=new Combat(this);quests=new QuestController(this);navigation=new NavigationSystem(this);
        WorldMap start=data.maps.get(run.map());
        if(start.id.equals("training")&&!dev) throw new IllegalArgumentException("Khu thử nghiệm dành riêng cho DEV");
        player=new Player(data.heroes.get(run.hero()),start.start);
        player.setMaxHealth(player.maxHealth()+bonusHealth());player.heal(player.maxHealth());
        if(!owns(items.weapon())) items.equip("sword");
        load(start.id,run.position(),true);
    }
    static SaveStore.Run fresh(String hero,String difficulty) {
        return new SaveStore.Run(new Progress(),new Inventory(),"quay",Vec.tile(10,15),hero,difficulty);
    }
    Player player() { return player; }
    WorldMap map() { return map; }
    List<Enemy> enemies() { return Collections.unmodifiableList(enemies); }
    List<Fx> effects() { return Collections.unmodifiableList(effects); }
    List<Pickup> pickups() { return Collections.unmodifiableList(pickups); }
    Progress progress() { return progress; }
    Inventory items() { return items; }
    Mode mode() { return mode; }
    double time() { return time; }
    boolean sneaking() { return sneaking; }
    Vec lure() { return time<lureUntil?lure:null; }
    Vec raw() { return raw; }
    Vec motion() { return motion; }
    int blocked() { return blocked; }
    String notice() { return noticeUntil>time?notice:""; }
    Content.Story dialogue() { return dialogue; }
    int page() { return page; }
    Difficulty difficulty() { return difficulty; }
    double enemyPace() { return difficulty.pace; }
    boolean revealed(String id) { return revealed.contains(id); }
    double bonusHealth() { return (progress.has("rootCache")?1:0)+(progress.has("peakCache")?1:0); }
    String track() {
        if(!musicOverride.isBlank()) return musicOverride;
        if(mode==Mode.DEAD) return "ending";
        return enemies.stream().anyMatch(e->e.alive()&&e.engaged()&&e.definition.boss())?
            (map.id.equals("peak")?"fightPeak":"fight"):map.music;
    }
    void music(String track) { musicOverride=track; }
    void sound(String id) { audio.accept("s_"+id); }
    void announce(String value) { notice=value;noticeUntil=time+4; }
    void fx(String art,Vec p,int w,int h,int n,double life) { effects.add(new Fx(art,p,w,h,n,time,life)); }
    boolean owns(String id) {
        if(!data.weapons.has(id)) return false;
        String unlock=data.weapons.get(id).definition().unlock();
        return progress.allows(unlock)||items.bonusWeapons().contains(id);
    }
    void equip(String id) {
        if(!owns(id)) throw new IllegalArgumentException("Vũ khí chưa mở: "+id);
        items.equip(id); announce(data.weapons.get(id).definition().name());sound("switch");save();
    }
    void grant(String id,int quantity) {
        if(quantity<1||quantity>999||!data.items.containsKey(id)) throw new IllegalArgumentException("Vật phẩm hoặc số lượng không hợp lệ");
        switch(id) {
            case "coins" -> items.addCoins(quantity);
            case "ration" -> items.addRations(quantity);
            case "letter","bell" -> progress.mark("letter");
            case "necklace" -> progress.mark("keeperQuest");
            case "feather" -> progress.mark("smithQuest");
            default -> {
                if(data.weapons.has(id)) items.grantWeapon(id);
                else items.treasure(id);
            }
        }
    }
    void changeHero(String id) { player.changeHero(data.heroes.get(id),bonusHealth());save(); }
    void setDifficulty(String value) { difficulty=Difficulty.valueOf(value.toUpperCase(Locale.ROOT)); }
    void load(String id,Vec p,boolean updateCheckpoint) {
        WorldMap destination=data.maps.get(id);
        var spawn=destination.nearest(p,player.radius(),false);
        trace.add("Bản đồ "+(map==null?"mới":map.id)+" → "+id);
        clearDialogue("chuyển bản đồ");
        scene++;
        map=destination;
        navigation.invalidate();
        player.moveTo(spawn);player.reset();
        if(updateCheckpoint) { checkpoint=id;checkpointPosition=player.position(); }
        progress.visit(id);
        enemies.clear();effects.clear();pickups.clear();revealed.clear();
        combat.resetScene();quests.resetScene();
        lureUntil=0; healing=null; musicOverride=""; setMode(Mode.PLAY,"đã nạp bản đồ");
        int i=0;
        for(var seed:map.enemies()) {
            var d=data.enemies.get(seed.id());
            String key=id+":"+i++;
            if((!d.flag().isBlank()&&progress.has(d.flag()))||defeated.contains(key)) continue;
            enemies.add(factory.spawn(d,seed.position(),i,false));
        }
        announce(map.title);sound("enter");
    }
    void teleport(String id,Vec p) {
        if(lab==null) throw new IllegalStateException("Cần Developer Mode");
        if(!id.equals(map.id)) load(id,p,false);
        else {
            player.moveTo(lab.ghost?p:map.nearest(p,player.radius(),false));
            clearDialogue("dịch chuyển trong vùng");
            player.reset();healing=null;scene++;
        }
        setMode(Mode.PLAY,"dịch chuyển");
        navigation.invalidate();
    }
    void reloadLabScene(String id) {
        if(lab==null) throw new IllegalStateException("Chỉ dùng trong Developer Mode");
        defeated.removeIf(key->key.startsWith(id+":"));
        load(id,data.maps.get(id).start,false);
    }
    void transition(WorldMap.Site site) {
        load(site.destination(),site.entry(),true);save();
    }
    void rest() {
        player.setMaxHealth(player.hero().health()+bonusHealth());
        player.heal(player.maxHealth());combat.rest();
        checkpoint=map.id;checkpointPosition=player.position();
        fx("spark",player.position(),32,32,5,.64);
        sound("heal");announce("Đã nghỉ và lưu tại đèn trạm");save();
    }
    void respawn() {
        defeated.clear();load(checkpoint,checkpointPosition,false);player.heal(player.maxHealth());
    }
    SaveStore.Run snapshot(boolean atPlayer) {
        return new SaveStore.Run(progress,items,atPlayer?map.id:checkpoint,atPlayer?player.position():checkpointPosition,
            player.hero().id(),difficulty.name().toLowerCase(Locale.ROOT));
    }
    void save() {
        if(lab!=null) return;
        try { saves.write(snapshot(false)); }
        catch(IOException e) { trace.add("Lỗi lưu · "+e);announce("Lỗi lưu: "+e.getMessage()); }
    }
    private void setMode(Mode next,String why) {
        if(mode==next) return;
        trace.add(mode+" → "+next+" · "+why);
        mode=next;
        if(mode!=Mode.PLAY) { raw=Vec.ZERO;motion=Vec.ZERO; }
    }
    private Runnable clearDialogue(String why) {
        if(dialogue!=null) trace.add("Đóng thoại · "+dialogue.title()+" · "+why);
        Runnable callback=finish;
        finish=null;dialogue=null;page=0;
        if(mode==Mode.DIALOG) setMode(Mode.PLAY,why);
        return callback;
    }
    void cancelDialogue() { clearDialogue("hủy"); }
    void talk(Content.Story value,Runnable done) {
        Objects.requireNonNull(value);
        if(mode==Mode.DIALOG) return;
        if(value.lines().isEmpty()) {
            trace.add("Bỏ qua cảnh thoại rỗng · "+value.title());
            if(done!=null) done.run();
            return;
        }
        dialogue=value;finish=done;page=0;
        setMode(Mode.DIALOG,value.title());sound("switch");
    }
    void nextDialogue() {
        if(mode!=Mode.DIALOG) return;
        if(page+1<dialogue.lines().size()) { page++;sound("switch");return; }
        Runnable callback=clearDialogue("đọc hết");
        if(callback!=null) callback.run();
    }
    void verdict() {
        if(progress.verdict().isBlank()) setMode(Mode.VERDICT,"chọn phán quyết");
        else talk(data.endings.get(progress.verdict()),null);
    }
    void choose(String id) {
        if(mode!=Mode.VERDICT) return;
        var ending=data.endings.get(id);
        progress.decide(id);sound("win");save();talk(ending,null);
    }
    void shop(boolean open) {
        if(open) clearDialogue("mở cửa hàng");
        setMode(open?Mode.SHOP:Mode.PLAY,open?"mở cửa hàng":"đóng bảng");
    }
    void buy(String id) {
        var item=data.shop.get(id);
        if(item==null) throw new IllegalArgumentException("Món hàng không tồn tại");
        if(id.equals("ration")?items.rations()==5:progress.has(item.flag())) { announce("Món hàng đã đủ");return; }
        if(!items.spend(item.cost())) { announce("Chưa đủ xu");return; }
        if(id.equals("ration")) items.addRations(1);else progress.mark(item.flag());
        announce("Đã mua "+item.name());sound("coin");save();
    }
    void mark(String flag,String message) { progress.mark(flag);announce(message);sound("loot");save(); }
    Enemy spawn(String id,Vec location,boolean stationary) {
        if(lab==null) throw new IllegalStateException("Cần Developer Mode");
        if(enemies.stream().filter(e->e.alive()&&e.labSpawned).count()>=60) throw new IllegalStateException("Tối đa 60 quái thử còn sống");
        var d=data.enemies.get(id);
        Vec p=map.nearest(location,d.radius(),d.air());
        Enemy enemy=factory.spawn(d,p,6000+(++serial),true);
        enemy.stationary(stationary);enemies.add(enemy);
        return enemy;
    }
    void clearSpawn() { enemies.removeIf(e->e.labSpawned);combat.resetScene();pickups.clear(); }
    void summon(Enemy owner,String id,int count) {
        if(enemies.stream().filter(Enemy::alive).count()>=65) return;
        var d=data.enemies.get(id);
        for(int i=0;i<count;i++) {
            Vec p=map.nearest(owner.position().add(Vec.polar(time+i*2).mul(27)),d.radius(),d.air());
            enemies.add(factory.spawn(d,p,7000+(++serial),true));
        }
    }
    void drop(String id,Vec position,int count) {
        if(pickups.size()>=64) return;
        pickups.add(new Pickup(id,map.nearest(position,2,false),count));
    }
    void die(Enemy enemy) {
        if(!enemy.labSpawned) progress.observe(enemy.definition.id());
        if(!enemy.labSpawned) defeated.add(map.id+":"+(enemy.serial-1));
        if(!enemy.labSpawned&&enemy.definition.boss()) {
            String flag=enemy.definition.flag();
            if(!flag.isEmpty()) progress.mark(flag);
            if(!enemy.definition.reward().isEmpty()) items.treasure(enemy.definition.reward());
            items.addCoins(Math.max(4,enemy.definition.coins())+difficulty.coins);
            combat.clearHostile(); player.heal(player.maxHealth());sound("jingle");save();
            announce("Đã hạ "+enemy.definition.name()+" · Lối và phần thưởng đã mở");
        } else if(!enemy.labSpawned) {
            if(enemy.definition.id().equals("goldRaccoon")) mark("starUnlocked","Nhận Phi tiêu ba cánh");
            drop("coins",enemy.position(),1);
            if(enemy.serial%5==0) drop("ration",enemy.position().add(new Vec(5,0)),1);
        }
        fx("slump",enemy.position().add(new Vec(0,-7)),32,32,6,.45);
    }
    void enemyShot(Vec p,Vec aim,Projectile.Art art,double speed) {
        combat.add(new Projectile(p,aim.mul(speed),art,difficulty.damage,1.05,1,false,null,new HashSet<>(),0));
    }
    void hazard(Vec p,double radius,double warning,String effect,double damage,Enemy owner) {
        combat.zone(p,radius,warning,effect,damage*difficulty.damage,owner,null);
    }
    void impact(Enemy enemy,Weapon weapon,double amount,long attackId) { combat.impact(enemy,weapon,amount,attackId); }
    void damagePlayer(double amount) {
        if(combat.damagePlayer(amount)) {
            healing=null;
            if(!player.alive()) {
                player.begin(Player.State.DEAD,.48,Vec.ZERO);setMode(Mode.DEAD,"hết sinh lực");sound("death");
            }
        }
    }
    void channelHeal(boolean ration) {
        if(player.health()>=player.maxHealth() || (ration&&items.rations()==0)) return;
        healing=new Consume(time+.73,ration);player.begin(Player.State.ITEM,.73,Vec.ZERO);
        sound(ration?"pickup":"spirit");
    }
    void update(double dt,Input input) {
        if(mode==Mode.DEAD) { time+=dt;player.tick(dt);return; }
        if(mode!=Mode.PLAY) return;
        time+=dt;
        effects.removeIf(f->time-f.start()>f.life());
        raw=input.movement();sneaking=input.sneak()&&!player.locked()&&!input.attack();
        if(input.interact()) {
            int currentScene=scene;
            quests.interactNearest();
            if(mode!=Mode.PLAY||scene!=currentScene) return;
        }
        combat.updatePlayer(dt,input);
        if(healing!=null&&time>=healing.done()) {
            boolean ration=healing.ration();healing=null;
            if(!ration||lab!=null&&lab.freeRations||items.consumeRation()) {
                player.heal(ration?2:1);sound("heal");save();
            }
        }
        Vec prior=player.position();
        if(player.state()==Player.State.ROLL&&player.locked()) {
            movePlayer(player.committed().mul(184*dt));
        } else {
            double speed=lab!=null&&lab.speed>0?lab.speed:player.hero().speed();
            if(player.locked()) speed*=player.state()==Player.State.HIT?.34:.64;
            if(sneaking) speed*=.57;
            if(map.surface(prior)==5) speed*=.66;
            Vec direction=input.movement().unit();
            if(!player.locked()) player.face(direction);
            movePlayer(direction.mul(speed*dt));
        }
        for(var belt:map.decorations()) if(belt.id().equals("belt")&&
            Math.abs(belt.position().x()-player.position().x())<8&&Math.abs(belt.position().y()-player.position().y())<8) {
            if(player.state()!=Player.State.ROLL) movePlayer(new Vec(belt.direction()*32*dt,0));
            break;
        }
        motion=player.position().sub(prior).mul(1/dt);
        if(raw.length()>0&&motion.length()<1) blocked++;
        player.motion(motion.length()>1);
        if(motion.length()>10&&player.state()==Player.State.WALK&&((int)((time-dt)*4)!=(int)(time*4)))
            sound(Set.of("cave","tower","works","crypt","training").contains(map.id)?"stone":"step");
        long aiStart=System.nanoTime();
        if(lab==null||!lab.freeze) for(Enemy enemy:List.copyOf(enemies)) if(enemy.alive()) enemy.update(this,dt);
        trace.aiNanos=System.nanoTime()-aiStart;
        combat.update(dt);
        for(var it=pickups.iterator();it.hasNext();) {
            var item=it.next();
            if(item.position().distance(player.position())>12 || item.item().equals("ration")&&items.rations()==5) continue;
            grant(item.item(),item.count());it.remove();sound("coin");save();
        }
    }
    void movePlayer(Vec delta) { player.moveTo(map.slide(player.position(),delta,player.radius(),false,lab!=null&&lab.ghost)); }
    void castFlute() {
        if(!progress.has("letter")&&lab==null) return;
        sound("cast");fx("ring",player.position().add(new Vec(0,-7)),32,32,4,.48);
        for(var site:map.sites()) if(site.kind().equals("cache")&&site.position().distance(player.position())<=72
                &&!progress.has(site.id())&&revealed.add(site.id())) {
            fx("spark",site.position(),32,32,5,.62);announce(site.clue().isBlank()?"Đã lộ một kho bí mật":site.clue());sound("secret");
        }
        for(var e:enemies) if(e.alive()&&e.position().distance(player.position())<=72
                &&Set.of("spiritBoss","cyclops","spirit","lantern","samurai","frog").contains(e.definition.id()))
            e.interrupt(e.definition.id().equals("lantern")?2.6:1.25);
    }
    void distract(Vec aim) {
        if(time<lureUntil+2.5&&lure!=null) return;
        for(int distance=84;distance>=14;distance-=14) {
            Vec target=player.position().add(aim.mul(distance));
            if(!map.passable(target,2,false)||!map.clear(player.position(),target)) continue;
            lure=target;lureUntil=time+2;
            sound("clack");fx("spark",target,32,32,5,.45);return;
        }
    }
}
