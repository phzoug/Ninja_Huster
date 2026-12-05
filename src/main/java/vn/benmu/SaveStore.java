package vn.benmu;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import vn.benmu.model.*;
import static java.nio.file.StandardCopyOption.*;

final class SaveStore {
    record Run(Progress progress,Inventory inventory,String map,Vec position,String hero,String difficulty) {}
    private final Path path;
    SaveStore(Path path) { this.path=path; }
    boolean exists() { return Files.isRegularFile(path); }
    void write(Run run) throws IOException {
        var p=new Properties();
        p.setProperty("version","1");
        p.setProperty("map",run.map());
        p.setProperty("x",Double.toString(run.position().x()));
        p.setProperty("y",Double.toString(run.position().y()));
        p.setProperty("hero",run.hero());
        p.setProperty("difficulty",run.difficulty());
        p.setProperty("weapon",run.inventory().weapon());
        p.setProperty("coins",Integer.toString(run.inventory().coins()));
        p.setProperty("rations",Integer.toString(run.inventory().rations()));
        p.setProperty("tracked",run.progress().tracked());
        p.setProperty("verdict",run.progress().verdict());
        p.setProperty("flags",String.join(",",run.progress().flags()));
        p.setProperty("seen",String.join(",",run.progress().seen()));
        p.setProperty("visits",String.join(",",run.progress().visited()));
        p.setProperty("treasures",String.join(",",run.inventory().treasures()));
        p.setProperty("weapons",String.join(",",run.inventory().bonusWeapons()));
        Files.createDirectories(path.toAbsolutePath().getParent());
        Path staged=Files.createTempFile(path.toAbsolutePath().getParent(),".benmu-",".tmp");
        try {
            try(var stream=Files.newOutputStream(staged)) { p.store(stream,"Ninja Ben Mu - Java"); }
            try { Files.move(staged,path,ATOMIC_MOVE,REPLACE_EXISTING); }
            catch(AtomicMoveNotSupportedException e) { Files.move(staged,path,REPLACE_EXISTING); }
        } finally { Files.deleteIfExists(staged); }
    }
    Run read() throws IOException {
        Properties p=new Properties();
        try(var stream=Files.newInputStream(path)) { p.load(stream); }
        try {
            if(!"1".equals(p.getProperty("version"))) throw new IllegalArgumentException("Phiên bản");
            var progress=new Progress();var items=new Inventory();
            progress.track(p.getProperty("tracked","main"));
            for(String flag:tokens(p,"flags")) progress.mark(flag);
            for(String enemy:tokens(p,"seen")) progress.observe(enemy);
            for(String map:tokens(p,"visits")) progress.visit(map);
            for(String id:tokens(p,"treasures")) items.treasure(id);
            for(String id:tokens(p,"weapons")) items.grantWeapon(id);
            if(!p.getProperty("verdict","").isEmpty()) progress.decide(p.getProperty("verdict"));
            items.addCoins(Integer.parseInt(p.getProperty("coins")));
            items.addRations(Integer.parseInt(p.getProperty("rations")));
            items.equip(p.getProperty("weapon","sword"));
            var point=new Vec(Double.parseDouble(p.getProperty("x")),Double.parseDouble(p.getProperty("y")));
            if(!Double.isFinite(point.x())||!Double.isFinite(point.y())) throw new IllegalArgumentException("Tọa độ");
            return new Run(progress,items,p.getProperty("map"),point,p.getProperty("hero","nep"),p.getProperty("difficulty","normal"));
        } catch(IllegalArgumentException|NullPointerException e) { throw new IOException("Tệp lưu sai định dạng",e); }
    }
    private static List<String> tokens(Properties p,String key) {
        return Arrays.stream(p.getProperty(key,"").split(",")).filter(v->v.matches("[A-Za-z0-9_-]+")).toList();
    }
}
