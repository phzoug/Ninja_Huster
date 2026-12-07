package vn.benmu;

import java.util.*;
import vn.benmu.world.WorldMap.Site;
import vn.benmu.model.Vec;

/** Coordinates map interactions, dialogue callbacks, rewards and gate conditions. */
final class QuestController {
    private final GameSession game;
    private final int[] order={2,0,1};
    private int posts;
    QuestController(GameSession game) { this.game=game; }
    void resetScene() { posts=0; }
    void restorePostsForLab(int count) { if(game.lab!=null) posts=Math.clamp(count,0,2); }
    int postsDone() { return posts; }
    boolean lit(int index) {
        for(int i=0;i<posts;i++) if(order[i]==index) return true;
        return game.progress().has("marsh");
    }
    boolean visible(Site o) {
        return game.progress().allows(o.hidden())&&(!o.kind().equals("cache")||game.revealed(o.id())||game.progress().has(o.id()));
    }
    Optional<Site> nearest() {
        Vec pos=game.player().position();
        var nearest=game.map().sites().stream().filter(this::visible).filter(s->s.position().distance(pos)<30)
            .min(Comparator.comparingDouble(s->s.position().distance(pos)));
        if(nearest.isEmpty()&&game.map().id.equals("quay")) {
            var ferry=game.map().npcs().stream().filter(n->n.id().equals("ferryman")&&n.position().distance(pos)<28).findFirst();
            if(ferry.isPresent()) {
                Vec p=ferry.get().position();
                return Optional.of(new Site("ferry","Nói với chú Rêu","talk",p,"",p,"","","",0,0,0,"ferry","",""));
            }
        }
        return nearest;
    }
    String requirement(Site o) {
        return switch(o.id()) {
            case "altar" -> "tower";
            case "toGrove" -> "letter";
            default -> o.gate().isEmpty()?o.hidden():o.gate();
        };
    }
    String blocked(Site o) {
        if(game.lab!=null&&game.lab.gates&&!o.destination().isBlank()) return "";
        String need=requirement(o);
        if(game.progress().allows(need)) return "";
        return switch(need) {
            case "fiveTrials" -> "Cần năm dấu, khuôn mực răng sứt và bản lệnh chưa niêm.";
            case "allTrials" -> "Hãy đặt ấn và phán quyết ở Đài Thiên Ấn.";
            case "sluice" -> "Mở van tại Thác Trầm Vũ.";
            case "trialSky" -> "Rồng Lam còn giữ ấn.";
            case "letter" -> "Ghé bà Mây nhận mật thư.";
            case "grove" -> "Ông Tre còn giữ dấu mở đường.";
            case "marsh" -> "Gõ đèn theo nhịp Đông, Tây, Giữa.";
            case "tower" -> "Ếch Già còn giữ cửa xả.";
            default -> "Chưa đủ điều kiện: "+(game.data.goals.has(need)?game.data.goals.get(need).title():need);
        };
    }
    void interactNearest() { nearest().ifPresent(this::interact); }
    void interact(Site o) {
        String locked=blocked(o);
        if(!locked.isEmpty()) { game.announce(locked);game.sound("clack");return; }
        if(!o.destination().isBlank()) { game.transition(o);return; }
        switch(o.kind()) {
            case "shop" -> game.shop(true);
            case "talk" -> talkNpc(o.story());
            case "fieldGuide" -> {
                String[] guide=game.data.guides.get(o.guide());
                game.talk(new Content.Story(guide[1],o.guide()+"Face",List.of(guide[game.progress().has(guide[2])?4:3])),null);
            }
            case "atlasPrize" -> story("routeReward",()->game.mark("atlasPrize","Đã nhận Cúp Sáu Dấu"));
            case "sluice" -> game.mark("sluice","Đã mở van và lối vào Kho Mực Ngầm");
            case "windAltar" -> story("repaired",()->game.mark("complete","Chuông đã thông · Tới Nhà Sổ Mật"));
            case "skyBell" -> game.verdict();
            case "proof" -> {
                var clue=game.data.proofs.get(o.id());
                game.talk(clue.story(),()->game.mark(clue.flag(),"Đã ghi chứng cứ: "+clue.story().title()));
            }
            case "lever" -> {
                if(!game.items().weapon().equals("hammer")) game.announce("Trang bị búa mỏ để gỡ chốt");
                else game.mark("lift","Cầu thợ mỏ đã mở");
            }
            case "cache" -> cache(o);
            case "post" -> post(o.post());
            case "fishSpot","oreSpot" -> harvest(o);
            case "patrolMentor" -> mentor();
            default -> plain(o.id());
        }
    }
    private void plain(String id) {
        switch(id) {
            case "letter" -> {
                if(game.progress().has("letter")) story("repeat",null);
                else story("letter",()->game.mark("letter","Đã nhận mật thư và sáo tre"));
            }
            case "shrine" -> {
                if(game.enemies().stream().anyMatch(e->e.alive()&&e.engaged()&&e.definition.boss())) game.announce("Rời giao tranh trước khi nghỉ.");
                else game.rest();
            }
            case "clue" -> { game.progress().mark("clue");story("clue",game::save); }
            case "altar" -> story("ending",()->game.mark("ended","Cửa xả đã thông · Xuống bờ cồn phía nam"));
            default -> game.announce(id);
        }
    }
    private void story(String id,Runnable done) { game.talk(game.data.dialogue.get(id),done); }
    private void talkNpc(String id) {
        if(id.equals("archive")) {
            story(id,()->{ game.progress().mark("archiveBrief");game.save(); });
            return;
        }
        if(id.equals("keeper")&&game.progress().has("coastCache")) {
            story(game.progress().has("keeperQuest")?"keeperDone":"afterKeeper",()->game.mark("keeperQuest","Đã nhận Mặt dây thuyền"));
        } else if(id.equals("smith")&&game.progress().has("caveCache")) {
            story(game.progress().has("smithQuest")?"smithDone":"afterSmith",()->game.mark("smithQuest","Đã nhận Lông nhẹ"));
        } else {
            Runnable brief=switch(id) {
                case "keeper" -> ()->{ game.progress().mark("brief-keeperQuest");game.save(); };
                case "smith" -> ()->{ game.progress().mark("brief-smithQuest");game.save(); };
                default -> null;
            };
            story(id.equals("guide")&&game.progress().has("complete")?"repaired":id,brief);
        }
    }
    private void mentor() {
        boolean ready=game.progress().seen().containsAll(Set.of("bat","reed"));
        var s=new Content.Story("Cô Diều","kiteMentorFace",List.of(ready
            ?"Con đã quan sát đường bay của dơi và lối áp sát của tre con. Hãy mang Phi đao của đội tuần đê."
            :"Hãy quan sát dơi và tre con trong Rừng Lau Xám rồi ghé lại."));
        game.talk(s,ready?()->game.mark("knifeQuest","Đã nhận Phi đao"):()->{ game.progress().mark("mentorBrief");game.save(); });
    }
    private void cache(Site o) {
        if(game.progress().has(o.id())) return;
        if(!game.revealed(o.id())) { game.announce("Dùng sáo gần dấu bí mật.");return; }
        if(game.data.caches.has(o.id())) {
            var c=game.data.caches.get(o.id());game.items().treasure(c[2]);game.items().addCoins(Integer.parseInt(c[3]));
        }
        if(o.id().equals("peakCache")) game.progress().mark("frostUnlocked");
        game.mark(o.id(),"Đã mở kho báu");game.player().setMaxHealth(game.player().hero().health()+game.bonusHealth());
        game.player().heal(game.player().maxHealth());
        game.fx("spark",o.position(),32,32,5,.62);game.sound("secret");
    }
    private void post(int index) {
        if(lit(index)) return;
        if(index!=order[posts]) { posts=0;game.announce("Sai nhịp. Đọc bia để xem thứ tự.");game.sound("warn");return; }
        posts++;game.sound("switch");game.announce(posts+"/3 đèn đúng nhịp");
        if(posts==3) { game.mark("marsh","Ba đèn cùng sáng · Đã mở cửa tháp");game.player().heal(game.player().maxHealth()); }
    }
    private void harvest(Site o) {
        boolean fish=o.kind().equals("fishSpot");
        if(game.progress().has(o.id())) { game.announce("Đã thu lấy ở đây");return; }
        if(!game.items().weapon().equals(fish?"fishing":"pickaxe")) {
            game.announce(fish?"Trang bị cần câu":"Trang bị cuốc đá");return;
        }
        if(fish&&game.items().rations()>=5) { game.announce("Túi cơm đã đầy");return; }
        if(fish) game.items().addRations(1);else game.items().addCoins(6);
        game.mark(o.id(),fish?"Đã đổi cá lấy cơm nắm":"Đã thu quặng · +6 xu");
    }
}
