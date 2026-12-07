package vn.benmu;

import java.awt.*;
import java.io.IOException;
import java.nio.file.Files;
import java.util.*;
import java.util.List;
import java.util.function.Consumer;
import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import vn.benmu.model.Vec;
import vn.benmu.world.Tables;

/** Developer UI and allowlisted console share the production session APIs and definitions. */
final class DeveloperLab {
    static final class Control {
        boolean paused,step,hitbox,ai,anchor,terrain;
        double scale=1;
    }
    private static final String HELP="""
        yard | teleport <map> [x y] | back | reset map
        spawn enemy|boss|weapon|item <id> [n]
        give <id> [n] | equip <weapon> | character <id>
        god on|off | noclip on|off | heal | revive | clear
        unlock weapons|maps|characters
        set speed|damage|defense|crit|maxhp|difficulty <value>
        boss phase <1–3> | boss skill <id>
        quest complete|reset <id> | dialog <id> | verdict public|sealed
        debug ai|hitbox|anchor|terrain on|off
        pause on|off | ai on|off | step | timescale <0.1–4>
        aim <degrees> | preview | slot save|load | save report
        reset stats|player | help
        """;
    private final GameWindow window;
    private final GameSession original;
    private final boolean originalTitle;
    private final Consumer<String> audio;
    private GameSession session;
    private final SaveStore save;
    private final Control control=new Control();
    private final JPanel panel=new JPanel(new BorderLayout(1,6));
    private final JTabbedPane tabs=new JTabbedPane();
    private final JTextArea status=new JTextArea(2,25);
    private final JTextArea inputTrace=new JTextArea(),stats=new JTextArea(),logs=new JTextArea();
    private final List<String> history=new ArrayList<>(),events=new ArrayList<>();
    private int historyCursor,refresh,previewRemaining;
    private double nextWave,interval;
    private int waveCount,waveSize;
    private String waveId="";
    private Vec previewAim=new Vec(1,0),back;
    private String backMap;
    private boolean picking,previewing,navDebug;
    private final JTextArea navigationReport=new JTextArea(10,20);
    private Enemy selected;
    private JComboBox<String> skillOptions;

    DeveloperLab(GameWindow window,GameSession original,boolean title,Consumer<String> audio) {
        this.window=window;this.original=original;originalTitle=title;this.audio=audio;
        save=new SaveStore(window.labSavePath());
        var snapshot=original.snapshot(true);
        // Persisting the copy is optional. Neither reference to the live inventory nor progress crosses into the lab.
        var progress=new vn.benmu.model.Progress();var inventory=new vn.benmu.model.Inventory();
        snapshot.progress().flags().forEach(progress::mark);snapshot.progress().seen().forEach(progress::observe);
        snapshot.progress().visited().forEach(progress::visit);
        progress.track(snapshot.progress().tracked());
        if(!snapshot.progress().verdict().isBlank()) progress.decide(snapshot.progress().verdict());
        inventory.addCoins(snapshot.inventory().coins());inventory.addRations(snapshot.inventory().rations());
        snapshot.inventory().treasures().forEach(inventory::treasure);snapshot.inventory().bonusWeapons().forEach(inventory::grantWeapon);
        inventory.equip(snapshot.inventory().weapon());
        String map=title?"training":snapshot.map();
        Vec at=title?window.content.maps.get("training").start:snapshot.position();
        session=new GameSession(window.content,save,new SaveStore.Run(progress,inventory,map,at,snapshot.hero(),snapshot.difficulty()),audio,true);
        panel.setBorder(BorderFactory.createEmptyBorder(7,6,7,7));panel.setPreferredSize(new Dimension(315,475));
        var header=new JPanel(new BorderLayout());header.add(new JLabel("Developer Mode · F2"),BorderLayout.CENTER);
        button(header,"Gọn",()->{
            boolean next=!tabs.isVisible();tabs.setVisible(next);status.setVisible(next);
            panel.setPreferredSize(new Dimension(next?315:135,475));panel.revalidate();
        });
        panel.add(header,BorderLayout.NORTH);panel.add(tabs,BorderLayout.CENTER);
        configure(status);status.setText("Phiên thử riêng");panel.add(status,BorderLayout.SOUTH);
        maps();spawn();weapons();player();debugTab();quests();navigationTab();assetBrowser();system();console();
    }
    GameSession original() { return original; }
    boolean originalTitle() { return originalTitle; }
    GameSession session() { return session; }
    JPanel panel() { return panel; }
    boolean navigationDebug() { return navDebug; }
    Control control() { return control; }
    WorldRenderer.Debug debug() { return new WorldRenderer.Debug(control.hitbox,control.ai,control.anchor,control.terrain); }
    boolean pick(Vec p) {
        if(!picking) return false;
        picking=false;run(()->session.teleport(session.map().id,p));return true;
    }
    private void run(Runnable task) {
        try { task.run();log("✓ "+(session.notice().isBlank()?"Đã thực hiện":session.notice())); }
        catch(RuntimeException e) {
            if(e instanceof IllegalArgumentException||e instanceof IllegalStateException) session.trace.add("Lệnh lab · "+e);
            else session.trace.fault("Developer Lab",e);
            log("Lỗi · "+e.getMessage());
        }
        if(!(KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner() instanceof javax.swing.text.JTextComponent))
            window.focusGame();
    }
    private void log(String message) {
        status.setText(message);events.add(message);if(events.size()>100) events.removeFirst();
    }
    private JPanel tab(String name) {
        var content=new JPanel();content.setLayout(new BoxLayout(content,BoxLayout.Y_AXIS));
        content.setBorder(BorderFactory.createEmptyBorder(8,7,8,7));
        var scroll=new JScrollPane(content);scroll.setBorder(null);tabs.add(name,scroll);return content;
    }
    private static void configure(JTextArea field) {
        field.setEditable(false);field.setLineWrap(true);field.setWrapStyleWord(true);field.setFont(new Font(Font.MONOSPACED,Font.PLAIN,12));
    }
    private void button(JPanel p,String name,Runnable task) {
        var button=new JButton(name);button.setAlignmentX(Component.LEFT_ALIGNMENT);button.setFocusable(false);
        button.addActionListener(e->run(task));
        if(p.getLayout() instanceof BorderLayout) p.add(button,BorderLayout.EAST);else p.add(button);
    }
    private void check(JPanel p,String title,Consumer<Boolean> change) {
        var check=new JCheckBox(title);check.setAlignmentX(Component.LEFT_ALIGNMENT);check.setFocusable(false);
        check.addItemListener(e->run(()->change.accept(check.isSelected())));p.add(check);
    }
    private static void cap(JPanel p,String title) { var label=new JLabel(title);label.setAlignmentX(Component.LEFT_ALIGNMENT);p.add(label); }
    private JComboBox<String> combo(JPanel p,String label,Collection<String> values) {
        cap(p,label);var out=new JComboBox<>(values.toArray(String[]::new));
        out.setMaximumSize(new Dimension(285,26));out.setAlignmentX(Component.LEFT_ALIGNMENT);p.add(out);return out;
    }
    private JTextField field(JPanel p,String label,String initial) {
        cap(p,label);var field=new JTextField(initial,22);field.setMaximumSize(new Dimension(285,27));field.setAlignmentX(Component.LEFT_ALIGNMENT);
        field.addFocusListener(new java.awt.event.FocusAdapter(){
            @Override public void focusGained(java.awt.event.FocusEvent e) {window.pauseInput();}
        });
        p.add(field);return field;
    }
    private static String value(JComboBox<String> box) { return Objects.toString(box.getSelectedItem(),""); }
    private void maps() {
        var p=tab("Bản đồ");var list=combo(p,"Map ID",window.content.maps.ids());
        var x=field(p,"X pixel","");var y=field(p,"Y pixel","");
        button(p,"Dịch chuyển",()->teleport(value(list),x.getText(),y.getText()));
        button(p,"Sân Tập Tam Tộc",()->teleport("training","",""));
        button(p,"Về vị trí trước",this::back);
        button(p,"Nhấp sân chơi để chọn tọa độ",()->picking=true);
        button(p,"Đặt lại khu vực",()->session.load(session.map().id,session.player().position(),false));
        check(p,"Bỏ qua chốt cửa",v->session.lab.gates=v);
        check(p,"Xuyên địa hình",this::noclip);
    }
    private void spawn() {
        var p=tab("Quái");var kind=combo(p,"ID quái / boss",window.content.enemies.ids());
        var n=field(p,"Số lượng mỗi đợt","1");var hp=field(p,"HP tùy chọn","");
        var fixed=new JCheckBox("Đứng yên");fixed.setFocusable(false);p.add(fixed);
        var stage=combo(p,"Giai đoạn boss",List.of("1","2","3"));
        skillOptions=combo(p,"Đòn của boss đã chọn",List.of());
        button(p,"Spawn",()->spawn(value(kind),whole(n.getText(),1,12),fixed.isSelected(),hp.getText()));
        button(p,"Ba đợt cách nhau 3 giây",()->{
            waveCount=3;waveId=value(kind);waveSize=whole(n.getText(),1,12);interval=3;nextWave=session.time();
        });
        button(p,"Ép giai đoạn",()->targetBoss().forceStage(Integer.parseInt(value(stage))));
        button(p,"Thực hiện đòn",()->forceSkill(value(skillOptions)));
        button(p,"Dọn thực thể kiểm thử",()->{waveCount=0;selected=null;session.clearSpawn();});
    }
    private void weapons() {
        var p=tab("Vũ khí");var w=combo(p,"ID vũ khí",window.content.weapons.ids());
        var item=combo(p,"ID vật phẩm",window.content.items.keySet());
        var preview=new JLabel();preview.setAlignmentX(Component.LEFT_ALIGNMENT);
        Runnable icon=()->{
            var def=window.content.weapons.get(value(w)).definition();
            preview.setIcon(new ImageIcon(window.assets.image(def.icon())));preview.setText(def.name());
        };
        w.addActionListener(e->icon.run());icon.run();p.add(preview);
        button(p,"Trang bị ngay",()->equip(value(w)));
        button(p,"Thả vũ khí xuống đất",()->drop(value(w),1));
        var count=field(p,"Số lượng vật phẩm","1");
        button(p,"Thả vật phẩm",()->drop(value(item),whole(count.getText(),1,999)));
        button(p,"Cho vào túi",()->session.grant(value(item),whole(count.getText(),1,999)));
        var aim=field(p,"Góc ngắm (độ, phải = 0)","0");
        button(p,"Xem thử hoạt ảnh",()->{setAim(aim.getText());equip(value(w));preview();});
        button(p,"Một bước mô phỏng",()->{control.paused=true;control.step=true;});
        check(p,"Dừng hoạt ảnh / mô phỏng",v->control.paused=v);
        check(p,"Tay cầm, điểm phóng, vận tốc",v->control.anchor=v);
    }
    private void player() {
        var p=tab("Nhân vật");var hero=combo(p,"ID nhân vật",window.content.heroes.ids());
        button(p,"Đổi nhân vật",()->session.changeHero(value(hero)));
        button(p,"Thi triển kỹ năng",()->session.update(1/120.0,
            new GameSession.Input(Vec.ZERO,previewAim,false,false,false,false,true,false,false,false)));
        button(p,"Hồi đầy",()->session.player().heal(session.player().maxHealth()));
        button(p,"Hồi sinh",()->{session.teleport(session.map().id,session.player().position());session.player().heal(session.player().maxHealth());});
        check(p,"Bất tử",v->session.lab.god=v);
        check(p,"Bỏ hồi chiêu",v->session.lab.noCooldown=v);
        check(p,"Không mất cơm nắm",v->session.lab.freeRations=v);
        var type=combo(p,"Chỉ số",List.of("speed","damage","defense","crit","maxhp","difficulty"));
        var amount=field(p,"Giá trị","1");
        button(p,"Áp dụng",()->set(value(type),amount.getText()));
        button(p,"Đặt lại chỉ số",this::resetPlayer);
    }
    private void debugTab() {
        var p=tab("Debug");
        check(p,"Vùng trúng đòn / phạm vi",v->control.hitbox=v);
        check(p,"AI, hướng và đích",v->control.ai=v);
        check(p,"Điểm neo và đạn",v->control.anchor=v);
        check(p,"Ô va chạm",v->control.terrain=v);
        check(p,"Đóng băng AI",v->session.lab.freeze=v);
        button(p,"Trả focus về game",window::focusGame);
        configure(inputTrace);p.add(inputTrace);
        configure(stats);p.add(stats);
        button(p,"Đặt lại thống kê",()->session.combat.resetStats());
    }
    private void quests() {
        var p=tab("Truyện");
        var keys=new TreeSet<>(window.content.goals.ids());keys.addAll(window.content.caches.ids());
        keys.addAll(vn.benmu.model.Progress.TRIALS);keys.addAll(List.of("counterfeit","trueOrder","knifeQuest","lift","sluice","atlasPrize"));
        var flag=combo(p,"Mốc",keys);
        button(p,"Hoàn thành mốc",()->session.progress().mark(value(flag)));
        button(p,"Đặt lại mốc",()->session.progress().clear(value(flag)));
        var story=combo(p,"Đoạn hội thoại",window.content.dialogue.ids());
        button(p,"Xem hội thoại",()->session.talk(window.content.dialogue.get(value(story)),null));
        button(p,"Qua trang thoại",session::nextDialogue);
        button(p,"Hủy thoại",session::cancelDialogue);
        button(p,"Mở thử phán quyết",session::verdict);
    }
    private void navigationTab() {
        var p=tab("Chỉ đường");
        var list=combo(p,"Theo dõi",QuestTracker.TRACKS.stream().map(QuestTracker.Track::id).toList());
        list.setSelectedItem(session.navigation.tracker.selected());
        button(p,"Chọn nhiệm vụ",()->session.navigation.tracker.select(value(list)));
        var stage=combo(p,"Mốc nhiệm vụ chính",QuestTracker.MILESTONES);
        button(p,"Đến giai đoạn",()->session.navigation.tracker.jumpForLab(value(stage)));
        check(p,"Tuyến A* trực tiếp",v->navDebug=v);
        check(p,"Ô va chạm",v->control.terrain=v);
        button(p,"Tính lại tuyến",()->{ session.navigation.invalidate();session.navigation.refresh(System.nanoTime(),true); });
        button(p,"Dịch tới mục tiêu",()->{
            var objective=session.navigation.tracker.objective();
            if(objective==null||objective.id().isEmpty()) throw new IllegalStateException("Chưa có mục tiêu cụ thể");
            var at=session.navigation.tracker.locate(objective).orElseThrow(()->new IllegalStateException("Mục tiêu đã biến mất"));
            var map=window.content.maps.get(objective.map());
            session.teleport(map.id,map.nearest(at,4,false));
        });
        configure(navigationReport);p.add(navigationReport);
    }
    private void refreshNavigationReport() {
        var guide=session.navigation.current();
        var graph=window.content.navigationGraph();
        var text=new StringBuilder();
        if(guide==null) text.append("Không theo dõi mục tiêu hoạt động");
        else {
            text.append(guide.objective().action()).append(" · ").append(guide.objective().map());
            if(guide.waypoint()!=null) text.append("\nWaypoint: ").append(coords(guide.waypoint()));
            if(guide.marker()!=null) text.append("\nĐích chỉ dẫn: ").append(coords(guide.marker()));
            if(!guide.error().isEmpty()) text.append("\n").append(guide.error());
            if(guide.route()!=null) {
                for(var gate:guide.route().gates()) text.append("\n").append(gate.from()).append(" → ").append(gate.to()).append(" / ").append(gate.site().id());
                text.append("\nCác điểm: ").append(guide.route().local().points().stream().map(DeveloperLab::coords).toList());
            }
        }
        text.append("\n\nCổng trong vùng:");
        for(var gate:graph.exits(session.map().id)) {
            text.append("\n").append(gate.site().id()).append(" → ").append(gate.to()).append(": ");
            if(graph.open(session,gate)) text.append("mở");
            else {
                String reason=session.quests.blocked(gate.site());
                text.append(reason.isBlank()?gate.site().hidden():reason);
            }
        }
        navigationReport.setText(text.toString());
    }
    private static String coords(Vec point) { return Math.round(point.x())+","+Math.round(point.y()); }
    private void assetBrowser() {
        var p=tab("Asset");
        var search=field(p,"Tìm asset hoặc đường dẫn gốc","");
        var group=combo(p,"Tình trạng",List.of("Đã đóng gói","Danh mục gốc 2.234 tệp"));
        var rows=new DefaultListModel<String>();var list=new JList<>(rows);var scroll=new JScrollPane(list);
        scroll.setPreferredSize(new Dimension(265,180));scroll.setMaximumSize(new Dimension(285,205));scroll.setAlignmentX(Component.LEFT_ALIGNMENT);p.add(scroll);
        var preview=new JLabel();preview.setAlignmentX(Component.LEFT_ALIGNMENT);p.add(preview);
        List<String> originals;
        try {
            originals=Tables.readFile("asset-catalog.tsv").stream().skip(1).map(r->r[0]).toList();
        } catch(IOException e) { originals=List.of(); }
        final var catalogue=originals;
        Runnable filter=()-> {
            rows.clear();String query=search.getText().strip().toLowerCase(Locale.ROOT);
            Collection<String> source=group.getSelectedIndex()==0?window.content.assets.ids():catalogue;
            source.stream().filter(id->id.toLowerCase(Locale.ROOT).contains(query)).limit(240).forEach(rows::addElement);
        };
        search.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { filter.run(); }
            public void removeUpdate(DocumentEvent e) { filter.run(); }
            public void changedUpdate(DocumentEvent e) { filter.run(); }
        });
        group.addActionListener(e->filter.run());filter.run();
        list.addListSelectionListener(e->{
            String id=list.getSelectedValue();if(id==null) return;
            preview.setIcon(null);preview.setText(id);
            if(window.assets.hasImage(id)) {
                var img=window.assets.image(id);
                preview.setText(id+" · "+img.getWidth()+"×"+img.getHeight());
                preview.setIcon(new ImageIcon(img.getSubimage(0,0,Math.min(img.getWidth(),192),Math.min(img.getHeight(),120))));
            }
        });
        button(p,"Nghe tài nguyên chọn",()->{
            String id=list.getSelectedValue();
            if(id!=null&&id.startsWith("m_")) session.music(id.substring(2));
            else if(id!=null&&id.startsWith("s_")) audio.accept(id);
        });
    }
    private void system() {
        var p=tab("Hệ thống");var speed=field(p,"Tốc độ 0,1–4×","1");
        button(p,"Áp dụng tốc độ",()->control.scale=decimal(speed.getText(),.1,4));
        check(p,"Dừng mô phỏng",v->control.paused=v);
        button(p,"Chạy một tick",()->{control.paused=true;control.step=true;});
        button(p,"Lưu slot thử",()->slot("save"));
        button(p,"Nạp slot thử",()->slot("load"));
        button(p,"Tới bến mở đầu",()->session.teleport("quay",window.content.maps.get("quay").start));
        button(p,"Xem túi đồ",window::inventory);
        button(p,"Xem sổ hành trình",window::journal);
        button(p,"Xem bản đồ",window::worldMap);
        button(p,"Xuất nhật ký",this::report);
        configure(logs);p.add(logs);
    }
    private void console() {
        var p=tab("Lệnh");var text=field(p,"help để xem lệnh","");
        var output=new JTextArea(19,25);configure(output);output.setText(HELP);p.add(new JScrollPane(output));
        text.addActionListener(e->{
            String command=text.getText().strip();if(command.isEmpty()) return;
            history.add(command);historyCursor=history.size();text.setText("");
            run(()->{String result=command(command);output.setText(result.isBlank()?"> "+command:result);});
        });
        text.addKeyListener(new java.awt.event.KeyAdapter(){
            @Override public void keyPressed(java.awt.event.KeyEvent e) {
                if(e.getKeyCode()==java.awt.event.KeyEvent.VK_UP||e.getKeyCode()==java.awt.event.KeyEvent.VK_DOWN) {
                    historyCursor=Math.clamp(historyCursor+(e.getKeyCode()==java.awt.event.KeyEvent.VK_UP?-1:1),0,history.size());
                    text.setText(historyCursor<history.size()?history.get(historyCursor):"");
                }
            }
        });
    }
    String command(String line) {
        String[] a=line.strip().split("\\s+");
        String first=a[0],b=arg(a,1),c=arg(a,2),d=arg(a,3);
        if(a.length>4||line.length()>160) throw new IllegalArgumentException("Quá nhiều tham số");
        switch(first) {
            case "help" -> { return HELP; }
            case "yard" -> teleport("training","","");
            case "teleport" -> teleport(b,c,d);
            case "back" -> back();
            case "spawn" -> {
                int n=d.isBlank()?1:whole(d,1,12);
                if(b.equals("weapon")||b.equals("item")) drop(c,n);
                else if(Set.of("enemy","boss").contains(b)&&window.content.enemies.get(c).boss()==b.equals("boss")) spawn(c,n,false,"");
                else throw new IllegalArgumentException("Loại spawn và ID không khớp");
            }
            case "give" -> session.grant(b,c.isBlank()?1:whole(c,1,999));
            case "equip" -> equip(b);
            case "character" -> session.changeHero(b);
            case "god" -> session.lab.god=toggle(b);
            case "noclip" -> noclip(toggle(b));
            case "heal" -> session.player().heal(session.player().maxHealth());
            case "revive" -> session.respawn();
            case "unlock" -> {
                switch(b) {
                    case "maps" -> session.lab.gates=true;
                    case "weapons" -> window.content.weapons.ids().forEach(id->session.items().grantWeapon(id));
                    case "characters" -> window.content.heroes.values().forEach(hero->session.progress().mark(hero.flag()));
                    default -> throw new IllegalArgumentException("maps, weapons hoặc characters");
                }
            }
            case "clear" -> {waveCount=0;session.clearSpawn();}
            case "set" -> set(b,c);
            case "boss" -> {
                if(b.equals("phase")) targetBoss().forceStage(whole(c,1,3));
                else if(b.equals("skill")) forceSkill(c);
                else throw new IllegalArgumentException("phase hoặc skill");
            }
            case "quest" -> {
                if(c.isBlank()||!c.matches("[A-Za-z0-9_-]+")) throw new IllegalArgumentException("ID mốc không hợp lệ");
                if(b.equals("complete")) session.progress().mark(c);
                else if(b.equals("reset")) session.progress().clear(c);
                else throw new IllegalArgumentException("complete hoặc reset");
            }
            case "dialog" -> session.talk(window.content.dialogue.get(b),null);
            case "verdict" -> {if(!window.content.endings.has(b)) throw new IllegalArgumentException("public hoặc sealed");session.verdict();session.choose(b);}
            case "debug" -> {
                boolean on=toggle(c);
                switch(b) {
                    case "ai" -> control.ai=on;case "hitbox" -> control.hitbox=on;
                    case "anchor" -> control.anchor=on;case "terrain" -> control.terrain=on;
                    default -> throw new IllegalArgumentException("Chế độ debug không hợp lệ");
                }
            }
            case "aim" -> setAim(b);case "preview" -> preview();
            case "pause" -> control.paused=toggle(b);
            case "step" -> {control.paused=true;control.step=true;}
            case "ai" -> session.lab.freeze=!toggle(b);
            case "timescale" -> control.scale=decimal(b,.1,4);
            case "slot" -> slot(b);
            case "save" -> { if(!b.equals("report")) throw new IllegalArgumentException("save report");report(); }
            case "reset" -> {
                switch(b) {
                    case "map" -> session.load(session.map().id,session.player().position(),false);
                    case "stats" -> session.combat.resetStats();case "player" -> resetPlayer();
                    default -> throw new IllegalArgumentException("map, stats hoặc player");
                }
            }
            default -> throw new IllegalArgumentException("Lệnh không hỗ trợ. Gõ help.");
        }
        return "";
    }
    private void teleport(String id,String x,String y) {
        var map=window.content.maps.get(id);
        if(x.isBlank()!=y.isBlank()) throw new IllegalArgumentException("Cần đủ X và Y");
        Vec dest=x.isBlank()?map.start:new Vec(decimal(x,0,map.width*16-1),decimal(y,0,map.height*16-1));
        backMap=session.map().id;back=session.player().position();session.teleport(id,dest);
    }
    private void back() {
        if(back==null) throw new IllegalStateException("Chưa có tọa độ trước đó");
        Vec p=back;String map=backMap;teleport(map,Double.toString(p.x()),Double.toString(p.y()));
    }
    private void noclip(boolean active) {
        session.lab.ghost=active;
        if(!active) session.player().moveTo(session.map().nearest(session.player().position(),4,false));
    }
    private void spawn(String id,int n,boolean fixed,String hp) {
        var p=session.player().position();
        double life=hp.isBlank()?0:decimal(hp,1,500);
        for(int i=0;i<n;i++) {
            selected=session.spawn(id,p.add(new Vec(39+(i%4)*18,(i/4)*22)),fixed);
            if(life>0) { selected.setMaxHealth(life);selected.heal(life); }
        }
        if(selected.definition.boss()) {
            skillOptions.removeAllItems();session.factory.patterns(id).forEach(s->skillOptions.addItem(s.id()));
        }
        session.announce("Đã spawn "+n+" × "+id);
    }
    private Enemy targetBoss() {
        if(selected!=null&&selected.alive()&&session.enemies().contains(selected)&&selected.definition.boss()) return selected;
        return session.enemies().stream().filter(e->e.alive()&&e.definition.boss()).findFirst()
            .orElseThrow(()->new IllegalStateException("Chọn hoặc spawn boss trước"));
    }
    private void forceSkill(String id) {
        Enemy boss=targetBoss();
        var skill=session.factory.patterns(boss.definition.id()).stream().filter(p->p.id().equals(id)).findFirst()
            .orElseThrow(()->new IllegalArgumentException("Đòn không có ở boss này"));
        boss.force(skill);session.lab.freeze=false;
    }
    private void equip(String id) {
        window.content.weapons.get(id);session.items().grantWeapon(id);session.equip(id);
    }
    private void drop(String item,int quantity) {
        if(!window.content.items.containsKey(item)) throw new IllegalArgumentException("Vật phẩm không tồn tại");
        session.drop(item,session.player().position().add(new Vec(27,0)),quantity);
    }
    private void set(String key,String value) {
        switch(key) {
            case "speed" -> session.lab.speed=decimal(value,0,500);
            case "damage" -> session.lab.damage=decimal(value,.1,40);
            case "defense" -> session.lab.defense=decimal(value,0,40);
            case "crit" -> session.lab.crit=decimal(value,0,1);
            case "maxhp" -> {
                session.player().setMaxHealth(decimal(value,1,100));session.player().heal(session.player().maxHealth());
            }
            case "difficulty" -> session.setDifficulty(value);
            default -> throw new IllegalArgumentException("Chỉ số không tồn tại");
        }
    }
    private void resetPlayer() {
        var rules=session.lab;rules.god=rules.ghost=rules.freeRations=rules.resist=rules.noCooldown=false;
        rules.speed=rules.defense=rules.crit=0;rules.damage=1;session.changeHero(session.player().hero().id());
    }
    private void setAim(String angle) { previewAim=Vec.polar(Math.toRadians(decimal(angle,-360,360))); }
    private void preview() {
        session.player().reset();session.lab.noCooldown=true;
        control.anchor=true;previewing=true;previewRemaining=1;
        if(control.paused) { previewTick();control.step=true; }
    }
    private void previewTick() {
        session.update(1/120.0,new GameSession.Input(Vec.ZERO,previewAim,true,false,false,false,false,false,false,false));
        if(--previewRemaining<=0) {previewing=false;session.lab.noCooldown=false;}
    }
    private void slot(String option) {
        try {
            if(option.equals("save")) save.write(session.snapshot(true));
            else if(option.equals("load")) {
                session=new GameSession(window.content,save,save.read(),audio,true);
                selected=null;waveCount=0;window.replaceLab(session);
            } else throw new IllegalArgumentException("save hoặc load");
        } catch(IOException e) { throw new IllegalStateException(e.getMessage(),e); }
    }
    private void report() {
        try {
            var path=window.labSavePath().resolveSibling("java-lab-report.txt");
            Files.createDirectories(path.getParent());
            Files.writeString(path,trace()+"\n\n"+combatSummary()+"\n\n"+String.join("\n",events)+"\n\n"+String.join("\n",session.trace.recent())+"\n"+session.trace.failure());
            session.announce("Đã xuất "+path.getFileName());
        } catch(IOException e) { throw new IllegalStateException(e.getMessage(),e); }
    }
    void tick() {
        if(previewing&&!control.paused) previewTick();
        if(!control.paused&&waveCount>0&&session.time()>=nextWave) {
            waveCount--;nextWave=session.time()+interval;run(()->spawn(waveId,waveSize,false,""));
        }
        if(++refresh%10!=0) return;
        inputTrace.setText(trace());stats.setText(combatSummary());
        refreshNavigationReport();
        logs.setText(session.trace.performance()+"\n"+String.format(Locale.ROOT,"%.1f ms · %d quái · %d đạn · %d FX%n",window.frameMs(),
            session.enemies().stream().filter(Enemy::alive).count(),session.combat.shots().size(),session.effects().size())
            +String.join("\n",session.trace.recent().stream().skip(Math.max(0,session.trace.recent().size()-12)).toList()));
    }
    private String trace() {
        var p=session.player();
        var active=p.attack(); String angle="";
        if(active!=null) {
            var pose=active.weapon.pose().transform(p.position(),active.aim,p.age(),active.weapon.definition());
            angle=String.format(Locale.ROOT,"%nNgắm %.1f° · sprite %.1f°",Math.toDegrees(active.aim.angle()),Math.toDegrees(pose.angle()));
        }
        var keys=window.input.held().stream().map(java.awt.event.KeyEvent::getKeyText).sorted().toList();
        var boss=session.enemies().stream().filter(e->e.alive()&&e.definition.boss()).findFirst().orElse(null);
        String ai="";
        if(boss!=null) {
            var cooldowns=session.factory.patterns(boss.definition.id()).stream()
                .map(a->a.id()+" "+String.format(Locale.ROOT,"%.1fs",boss.readyIn(a.id(),session.time()))).toList();
            ai="\nBoss "+boss.definition.name()+" · "+boss.state()+" · pha "+boss.stage()+
                "\n"+boss.decision()+" · đứng "+String.format(Locale.ROOT,"%.1fs",boss.idleSeconds())+
                "\nĐích "+coords(boss.target())+" · "+cooldowns;
        }
        return "Phím "+keys+" · "+window.input.event()+"\nTrạng thái "+p.state()+" · "+session.mode()+
            "\nFocus "+window.focusName()+" · khóa "+window.inputOwner()+
            "\nHướng "+window.input.movement()+" · v tối đa "+p.hero().speed()+"\nVận tốc "+session.motion()+
            "\nTick bị chặn "+session.blocked()+angle+ai;
    }
    private String combatSummary() {
        var stats=session.combat.stats();
        return String.format(Locale.ROOT,"Đánh %d · Trúng %d · Hụt %d%nGây %.1f · Nhận %.1f · DPS %.2f%nĐòn cuối %.1f · Chí mạng %d (%.1f)%nHiệu ứng %d · TTK %.2fs",
            stats.attacks,stats.hits,stats.misses,stats.dealt,stats.received,stats.dealt/Math.max(1,session.time()),stats.last,
            stats.critical,stats.criticalDamage,stats.status,stats.ttk);
    }
    private static String arg(String[] a,int index) {return index<a.length?a[index]:"";}
    private static boolean toggle(String s) {
        if(!Set.of("on","off").contains(s)) throw new IllegalArgumentException("Dùng on hoặc off");
        return s.equals("on");
    }
    private static double decimal(String s,double min,double max) {
        double v=Double.parseDouble(s);if(!Double.isFinite(v)||v<min||v>max) throw new IllegalArgumentException("Giá trị ngoài khoảng "+min+"–"+max);
        return v;
    }
    private static int whole(String s,int min,int max) {
        double v=decimal(s,min,max);
        if(v!=(int)v) throw new IllegalArgumentException("Cần số nguyên");
        return (int)v;
    }
}
