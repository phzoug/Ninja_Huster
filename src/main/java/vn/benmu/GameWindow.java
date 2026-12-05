package vn.benmu;

import java.awt.*;
import java.awt.event.*;
import java.nio.file.Path;
import java.util.*;
import java.util.List;
import javax.swing.*;
import javax.swing.text.JTextComponent;
import vn.benmu.model.Vec;
import static java.awt.event.KeyEvent.*;

final class GameWindow {
    private static final double STEP=1/120.0;
    private final JFrame frame=new JFrame("Ninja Bến Mù — Ấn Tam Triều · Java");
    private final JPanel body=new JPanel(new BorderLayout());
    private final JPanel footer=new JPanel(new BorderLayout(12,5));
    private final JLabel state=new JLabel();
    private final JLabel hints=new JLabel();
    private final JLabel guidance=new JLabel();
    private NavigationSystem.Mode guidanceMode=NavigationSystem.Mode.FULL;
    private NavigationSystem.Mode lastGuidance=NavigationSystem.Mode.FULL;
    private final GameCanvas canvas;
    private final SaveStore saves;
    private final boolean developer;
    private final Assets.Audio audio=new Assets.Audio();
    final InputState input=new InputState();
    final Content content;
    final Assets assets;
    final PixelSkin skin;
    private final UiGate uiGate=new UiGate();
    private GameSession active;
    private DeveloperLab lab;
    private boolean title=true,faulted;
    private double slowWarning;
    private final Set<Integer> physicalKeys=new HashSet<>();
    private boolean shopShowing,dialogShowing;
    private double elapsed;
    private long last=System.nanoTime();
    private double frameMs;

    GameWindow(Content content,Assets assets,Path save,boolean developer) {
        this.content=content;this.developer=developer;this.assets=assets;skin=new PixelSkin(assets);saves=new SaveStore(save);
        active=new GameSession(content,saves,GameSession.fresh("nep","normal"),audio::effect,false);
        canvas=new GameCanvas(this,assets);
        frame.setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
        frame.setMinimumSize(new Dimension(720,570));
        frame.addWindowFocusListener(new WindowAdapter() {
            @Override public void windowLostFocus(WindowEvent e) { input.reset();physicalKeys.clear();active.trace.add("Mất focus · xóa phím và chuột"); }
        });
        frame.addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent e) { audio.close(); }
        });
        Color ink=new Color(22,34,35),cream=new Color(238,226,190);
        JPanel bar=new JPanel(new BorderLayout());bar.setBackground(ink);
        var name=new JLabel("  NINJA BẾN MÙ   /   ẤN TAM TRIỀU",skin.slotIcon("stamp",26),SwingConstants.LEADING);
        name.setForeground(cream);name.setFont(assets.font(15).deriveFont(Font.BOLD));bar.add(name,BorderLayout.WEST);
        var actions=new JPanel(new FlowLayout(FlowLayout.RIGHT,6,6));actions.setOpaque(false);
        add(actions,"Chơi mới",this::newGame);
        add(actions,"Tiếp tục",this::continueGame);
        add(actions,"Túi đồ · I",this::inventory);
        add(actions,"Sổ · R",this::journal);
        add(actions,"Bản đồ · N",this::worldMap);
        add(actions,"Âm thanh · M",()->audio.mute(!audio.muted()));
        if(developer) add(actions,"DEV · F2",this::toggleLab);
        bar.add(actions,BorderLayout.EAST);
        body.add(bar,BorderLayout.NORTH);body.add(canvas,BorderLayout.CENTER);
        footer.setBorder(BorderFactory.createEmptyBorder(7,16,8,16));footer.setBackground(ink);
        state.setForeground(cream);hints.setForeground(new Color(170,198,183));
        footer.add(state,BorderLayout.NORTH);footer.add(hints,BorderLayout.SOUTH);
        body.add(footer,BorderLayout.SOUTH);frame.setContentPane(body);
        KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(this::key);
    }
    void show() {
        frame.pack();frame.setSize(1024,660);frame.setLocationRelativeTo(null);frame.setVisible(true);
        focusGame();
        new javax.swing.Timer(12,e->safeStep()).start();
    }
    GameSession session() { return active; }
    DeveloperLab lab() { return lab; }
    boolean onTitle() { return title; }
    double frameMs() { return frameMs; }
    NavigationSystem.Mode guidanceMode() { return guidanceMode; }
    void focusGame() { canvas.requestFocusInWindow(); }
    void pauseInput() { input.reset(); }
    void replaceLab(GameSession replacement) { active=replacement;input.reset(); }
    Path labSavePath() { return Path.of(System.getProperty("user.home"),".ninja-ben-mu","java-lab.properties"); }
    void report(String message) { active.announce(message); }
    private void add(JPanel panel,String label,Runnable action) {
        JButton button=skin.button(label,action);button.setFocusable(false);panel.add(button);
    }
    String inputOwner() {
        if(faulted) return "Đã dừng sau lỗi";
        if(uiGate.locked()) return uiGate.reason();
        if(active.mode()!=GameSession.Mode.PLAY) return active.mode().name();
        if(lab!=null&&lab.control().paused) return "Tạm dừng bởi lab";
        if(!frame.isActive()) return "Cửa sổ mất focus";
        return "Gameplay";
    }
    String focusName() {
        Component focus=KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
        return focus==null?"Không có":focus.getClass().getSimpleName();
    }
    private int option(Object contents,String title,Object... labels) {
        input.reset();
        active.trace.add("Khóa input · "+title);
        try(var lease=uiGate.hold(title)) { return skin.option(frame,contents,title,labels,0); }
        finally { input.reset();focusGame();active.trace.add("Đóng bảng · "+title); }
    }
    private void safeStep() {
        if(faulted) return;
        long start=System.nanoTime();
        try { frameStep(); }
        catch(RuntimeException ex) { fail("Vòng cập nhật",ex); }
        finally { active.trace.updateNanos=System.nanoTime()-start; }
        if(active.trace.updateNanos>40_000_000&&active.time()>=slowWarning) {
            active.trace.add("Tick chậm · "+active.trace.performance());slowWarning=active.time()+3;
        }
    }
    void renderFailed(RuntimeException ex) { fail("Dựng khung hình",ex); }
    private void fail(String location,RuntimeException ex) {
        if(faulted) return;
        faulted=true;input.reset();physicalKeys.clear();
        active.trace.fault(location,ex);
        try {
            Path log=labSavePath().resolveSibling("java-error.log");
            java.nio.file.Files.createDirectories(log.getParent());
            java.nio.file.Files.writeString(log,String.join("\n",active.trace.recent())+"\n"+active.trace.failure());
        } catch(java.io.IOException io) { ex.addSuppressed(io);ex.printStackTrace(System.err); }
        setLabel(state,"Đã tạm dừng do lỗi · java-error.log");
        setLabel(hints,"Chọn Tiếp tục để nạp lại tiến trình đã lưu.");
        guidance.setVisible(false);
    }
    private boolean key(KeyEvent e) {
        if(!frame.isActive()||uiGate.locked()) return false;
        int code=e.getKeyCode();
        boolean pressed=e.getID()==KEY_PRESSED;
        if(e.getID()!=KEY_PRESSED&&e.getID()!=KEY_RELEASED) return false;
        if(!pressed) {
            physicalKeys.remove(code);input.keyUp(code);return false;
        }
        boolean field=e.getComponent() instanceof JTextComponent||e.getComponent() instanceof JComboBox<?>;
        if(field&&code!=VK_F2) return false;
        if(e.isControlDown()||e.isAltDown()||e.isMetaDown()) return false;
        boolean first=physicalKeys.add(code);
        if(!first) return code!=VK_TAB;
        if(dialogueCommand(active.mode(),code)) {
            active.nextDialogue();
            return true;
        }
        input.keyDown(code);
        switch(code) {
            case VK_F2 -> { if(developer) toggleLab();return developer; }
            case VK_M -> { audio.mute(!audio.muted());return true; }
            case VK_ESCAPE -> {
                input.reset();
                if(active.mode()==GameSession.Mode.SHOP) active.shop(false);
                else if(!title) menu();
                return true;
            }
            case VK_I -> { inventory();return true; }
            case VK_R -> { journal();return true; }
            case VK_N -> { worldMap();return true; }
            case VK_G -> {
                setGuidance(guidanceMode==NavigationSystem.Mode.OFF?lastGuidance:NavigationSystem.Mode.OFF);
                return true;
            }
            case VK_ENTER -> {
                if(title) { if(saves.exists()) continueGame();else newGame();return true; }
                if(active.mode()==GameSession.Mode.DEAD) { input.reset();active.respawn();return true; }
            }
            case VK_1,VK_2,VK_3 -> {
                String weapon=switch(code) {case VK_1 -> "sword";case VK_2 -> "hammer";default -> "bow";};
                if(!title&&active.owns(weapon)) active.equip(weapon);return true;
            }
            default -> { }
        }
        return false;
    }
    static boolean dialogueCommand(GameSession.Mode mode,int code) {
        return mode==GameSession.Mode.DIALOG&&(code==VK_E||code==VK_ENTER);
    }
    private void setGuidance(NavigationSystem.Mode mode) {
        guidanceMode=mode;
        if(mode!=NavigationSystem.Mode.OFF) lastGuidance=mode;
    }
    private void frameStep() {
        long next=System.nanoTime();double delta=Math.min(.075,(next-last)/1e9);last=next;frameMs=delta*1000;
        if(!title&&!uiGate.locked()&&frame.isActive()) {
            var controls=lab==null?null:lab.control();
            boolean stopped=controls!=null&&controls.paused;
            elapsed=stopped?0:Math.min(.10,elapsed+delta*(controls==null?1:controls.scale));
            if(stopped&&controls.step) { elapsed=STEP;controls.step=false; }
            while(elapsed>=STEP) {
                var before=active.mode();
                active.update(STEP,input.sample(active.player().position()));
                if(before!=active.mode()) input.clearMouse();
                elapsed-=STEP;
            }
        } else elapsed=0;
        active.navigation.refresh(next,!title&&!uiGate.locked()&&(guidanceMode!=NavigationSystem.Mode.OFF||lab!=null));
        if(lab!=null) lab.tick();
        if(!uiGate.locked()) audio.music(title?"menu":active.track());
        refresh();
        canvas.repaint();
    }
    private void refresh() {
        if(title) {
            guidance.setVisible(false);
            setLabel(state,"Game hành động phiêu lưu 2D  ·  Ninja Adventure Asset Pack");
            setLabel(hints,"Chọn Chơi mới hoặc Tiếp tục.");
            return;
        }
        var g=active;
        String footerText=g.items().coins()+" xu  ·  "+g.items().rations()+" cơm  ·  "+
            content.weapons.get(g.items().weapon()).definition().name();
        var guide=g.navigation.current();
        boolean showGuide=guidanceMode!=NavigationSystem.Mode.OFF&&g.mode()==GameSession.Mode.PLAY;
        if(guidance.isVisible()!=showGuide) guidance.setVisible(showGuide);
        if(showGuide) setLabel(guidance,guide==null?"Hành trình đã hoàn thành.":guidanceText(guide));
        String hint="WASD đi  ·  Chuột/J đánh  ·  Space né  ·  E nói  ·  F sáo  ·  X chiêu  ·  R sổ  ·  N bản đồ  ·  G chỉ đường";
        if(g.mode()==GameSession.Mode.DIALOG) {
            var story=g.dialogue();
            footerText=story.title()+" · "+(g.page()+1)+"/"+story.lines().size();
            hint="<html>"+story.lines().get(g.page())+" <b>[E]</b></html>";
        } else if(g.mode()==GameSession.Mode.DEAD) hint="Đã gục · Enter để trở lại đèn trạm";
        else if(g.mode()==GameSession.Mode.VERDICT&&!dialogShowing) {
            dialogShowing=true;
            SwingUtilities.invokeLater(()->choice(g));
        } else if(g.mode()==GameSession.Mode.SHOP&&!shopShowing) {
            shopShowing=true;SwingUtilities.invokeLater(()->shop(g));
        }
        setLabel(state,footerText);
        setLabel(hints,hint);
    }
    private String guidanceText(NavigationSystem.Guide guide) {
        var goal=guide.objective();
        if(guidanceMode==NavigationSystem.Mode.BASIC) return goal.title()+" · "+goal.action()+
            (guide.gate()==null?"":" · Qua cổng đến "+content.maps.get(guide.gate().to()).title)+
            (guide.error().isEmpty()?"":" · "+guide.error());
        String step="";
        if(guide.gate()!=null) step="Qua cổng: "+content.maps.get(guide.gate().to()).title;
        else if(guide.exploring()) step="Tìm manh mối trong vùng, chưa có vị trí chính xác.";
        else if(guide.route()!=null&&guide.waypoint()==null) step=switch(guide.markerKind()) {
            case FIGHT -> "Mục tiêu ở gần";
            case OBSERVE -> "Đến gần sinh vật để ghi nhận";
            default -> "Đã đến gần · E để tương tác";
        };
        if(guide.route()!=null&&guide.waypoint()!=null)
            step+=(step.isEmpty()?"":" · ")+Math.max(1,Math.round(guide.route().local().distance()/16.0))+" ô theo đường đi";
        if(!guide.error().isEmpty()) step+=(step.isEmpty()?"":" · ")+guide.error();
        String extra=step.isEmpty()?"":"<br>"+step;
        return "<html><b>"+goal.title()+"</b> · "+goal.progress()+"<br>"+goal.action()+" · "+
            content.maps.get(goal.map()).title+extra+"</html>";
    }
    private static void setLabel(JLabel label,String value) {
        if(!value.equals(label.getText())) label.setText(value);
    }
    private void newGame() {
        if(lab!=null) return;
        input.reset();
        if(saves.exists()&&option("Bắt đầu hành trình mới?","Mật vụ mới","Bắt đầu","Hủy")!=0) return;
        var roster=new vn.benmu.model.Progress();
        try { if(saves.exists()) roster=saves.read().progress(); } catch(Exception ex) { active.trace.add("Đọc nhân vật đã mở · "+ex); }
        final var progress=roster;
        var choices=content.heroes.values().stream().filter(hero->progress.allows(hero.flag())||progress.has("roster-"+hero.id())).toList();
        var hero=new JComboBox<>(choices.stream().map(v->v.name()+" · "+v.power()).toArray(String[]::new));
        var diff=new JComboBox<>(new String[]{"Thường","Khó","Ác mộng"});
        var form=new JPanel(new GridLayout(0,1,4,8));
        var portrait=new JLabel();
        Runnable preview=()->{
            var choice=choices.get(hero.getSelectedIndex());
            portrait.setText(choice.power()+"  ·  "+choice.health()+" sinh lực");
            portrait.setIcon(skin.slotIcon(choice.icon(),48));
        };
        hero.addActionListener(e->preview.run());preview.run();
        form.add(new JLabel("Chọn nhân vật"));form.add(hero);form.add(portrait);form.add(new JLabel("Độ khó"));form.add(diff);
        if(option(form,"Mở mật thư","Bắt đầu","Quay lại")==0)
            {
                var run=GameSession.fresh(choices.get(hero.getSelectedIndex()).id(),new String[]{"normal","hard","nightmare"}[diff.getSelectedIndex()]);
                choices.forEach(option->run.progress().mark("roster-"+option.id()));
                enter(run);
            }
        focusGame();
    }
    private void continueGame() {
        if(lab!=null) return;
        try { if(saves.exists()) enter(saves.read());else newGame(); }
        catch(Exception e) { active.trace.add("Nạp tiến trình · "+e);option(e.getMessage(),"Lỗi nạp tiến trình","Đóng"); }
    }
    private void enter(SaveStore.Run data) {
        active=new GameSession(content,saves,data,audio::effect,false);title=false;faulted=false;slowWarning=0;input.reset();focusGame();
    }
    private void menu() {
        input.reset();
        try {
            int option=option("Mật vụ đang tạm dừng","Tạm dừng","Quay lại","Cài đặt chỉ đường","Về màn hình chính");
            if(option==1) {
                var options=new JComboBox<>(NavigationSystem.Mode.values());
                options.setSelectedItem(guidanceMode);
                if(option(options,"Mức hướng dẫn","Áp dụng","Quay lại")==0)
                    setGuidance((NavigationSystem.Mode)options.getSelectedItem());
            }
            if(option==2) {
                if(lab!=null) toggleLab();
                title=true;input.reset();
            }
        } finally { focusGame(); }
    }
    void inventory() {
        if(title) return;
        input.reset();
        try {
            List<String> ids=content.weapons.ids().stream().filter(active::owns).toList();
            var detail=new JTextArea(6,36);detail.setEditable(false);detail.setLineWrap(true);detail.setWrapStyleWord(true);
            var slots=new JPanel(new GridLayout(0,6,5,5));
            var group=new ButtonGroup();
            String[] selected={active.items().weapon()};
            Runnable change=()->{
                var weapon=content.weapons.get(selected[0]).definition();
                var equipped=content.weapons.get(active.items().weapon()).definition();
                detail.setText(weapon.name()+" · "+(selected[0].equals(active.items().weapon())?"Đang trang bị":"Đang chọn")+
                    "\nSát thương "+weapon.damage()+" · Tầm "+weapon.reach()+" · Hồi "+weapon.cooldown()+" s"+
                    "\nĐang dùng: "+equipped.name()+" · sát thương "+equipped.damage()+" · hồi "+equipped.cooldown()+" s"+
                    "\n"+weapon.help()+"\nKỷ vật: "+(active.items().treasures().isEmpty()?"Chưa có":String.join(", ",active.items().treasures())));
            };
            for(String id:ids) {
                var weapon=content.weapons.get(id).definition();
                var slot=new JToggleButton(skin.slotIcon(weapon.icon(),37));
                slot.setSelected(id.equals(selected[0]));slot.setToolTipText(weapon.name()+" · "+weapon.help());
                slot.getAccessibleContext().setAccessibleName(weapon.name());
                slot.addActionListener(e->{ selected[0]=id;change.run(); });
                group.add(slot);slots.add(slot);
            }
            change.run();
            var panel=new JPanel(new BorderLayout(8,8));
            panel.add(new JScrollPane(slots),BorderLayout.CENTER);panel.add(new JScrollPane(detail),BorderLayout.SOUTH);
            if(option(panel,"Túi đồ · "+active.items().coins()+" xu · "+active.items().rations()+" cơm","Trang bị","Đóng")==0)
                active.equip(selected[0]);
        } finally { focusGame(); }
    }
    void journal() {
        if(title) return;
        input.reset();
        var tabs=new JTabbedPane();
        var tracker=active.navigation.tracker;
        var follow=new JComboBox<>(QuestTracker.TRACKS.toArray(QuestTracker.Track[]::new));
        QuestTracker.TRACKS.stream().filter(t->t.id().equals(tracker.selected())).findFirst().ifPresent(follow::setSelectedItem);
        var summary=new JTextArea(6,44);
        summary.setEditable(false);summary.setLineWrap(true);summary.setWrapStyleWord(true);
        Runnable detail=()->{
            var objective=tracker.objective();
            summary.setText(objective==null?"Hành trình đã hoàn thành.":objective.title()+" · "+objective.progress()+
                "\n"+objective.action()+"\nKhu vực: "+content.maps.get(objective.map()).title+
                "\nG: bật/tắt chỉ đường. N: mở bản đồ thế giới.");
        };
        detail.run();
        follow.addActionListener(e->{
            tracker.select(((QuestTracker.Track)follow.getSelectedItem()).id());detail.run();
            QuestTracker.TRACKS.stream().filter(t->t.id().equals(tracker.selected())).findFirst().ifPresent(t->{
                if(!t.equals(follow.getSelectedItem())) follow.setSelectedItem(t);
            });
            active.navigation.refresh(System.nanoTime(),true);tabs.repaint();
        });
        var quests=new JPanel(new BorderLayout(4,8));
        var select=new JPanel(new FlowLayout(FlowLayout.LEFT));
        select.add(new JLabel("Theo dõi"));select.add(follow);
        quests.add(select,BorderLayout.NORTH);quests.add(new JScrollPane(summary),BorderLayout.CENTER);
        tabs.add("Nhiệm vụ",quests);
        active.navigation.refresh(System.nanoTime(),true);
        tabs.add("Bản đồ",new WorldMapView(active,assets.font(13)));
        StringBuilder clans=new StringBuilder();
        for(var c:content.clans) clans.append(String.join(" · ",c)).append("\n\n");
        tabs.add("Gia tộc",notes(clans.toString()));
        StringBuilder field=new StringBuilder();
        for(var e:content.enemies.values()) if(active.progress().seen().contains(e.id())||active.progress().has(e.flag()))
            field.append(e.name()).append("\n").append(e.lore()).append(" ").append(e.hint()).append("\n\n");
        tabs.add("Sinh vật",notes(field.toString()));
        var choices=new JComboBox<>(content.music.ids().stream().map(content.music::get).toArray(String[]::new));
        var jukebox=new JPanel(new FlowLayout());jukebox.add(choices);
        var ids=List.copyOf(content.music.ids());
        add(jukebox,"Phát",()->{ active.music(ids.get(choices.getSelectedIndex()));audio.music(active.track()); });
        add(jukebox,"Nhạc vùng",()->{ active.music("");audio.music(active.track()); });
        tabs.add("Hộp nhạc",jukebox);
        tabs.setPreferredSize(new Dimension(590,405));
        try { option(tabs,"Sổ thám du","Đóng"); }
        finally { focusGame(); }
    }
    void worldMap() {
        if(title) return;
        input.reset();
        active.navigation.refresh(System.nanoTime(),true);
        try { option(new WorldMapView(active,assets.font(13)),"Bản đồ thế giới","Đóng"); }
        finally { focusGame(); }
    }
    private static JScrollPane notes(String text) {
        var area=new JTextArea(text);area.setEditable(false);area.setLineWrap(true);area.setWrapStyleWord(true);area.setCaretPosition(0);
        return new JScrollPane(area);
    }
    private void choice(GameSession source) {
        input.reset();
        try {
            String[] options={"Công bố tại ba làng","Niêm hồ sơ"};
            int pick=option("Hai chứng cứ đã khớp. Công bố hay bảo vệ nhân chứng?",
                "Phán quyết tại Đài Thiên Ấn",options[0],options[1]);
            if(pick>=0) source.choose(pick==0?"public":"sealed");
            else source.shop(false);
        } finally { dialogShowing=false;focusGame(); }
    }
    private void shop(GameSession source) {
        input.reset();
        try {
            var ids=List.copyOf(content.shop.keySet());
            var choices=new JComboBox<>(ids.stream().map(id->{
                var item=content.shop.get(id);return item.name()+" · "+item.cost()+" xu";
            }).toArray(String[]::new));
            var itemPreview=new JLabel();
            Runnable preview=()->{
                var item=content.shop.get(ids.get(choices.getSelectedIndex()));
                itemPreview.setIcon(skin.slotIcon(item.icon(),44));
                itemPreview.setText(item.name()+" · "+item.cost()+" xu");
            };
            choices.addActionListener(e->preview.run());preview.run();
            var selection=new JPanel(new BorderLayout(8,8));selection.add(choices,BorderLayout.NORTH);selection.add(itemPreview,BorderLayout.CENTER);
            if(option(selection,"Quầy bà Sáu · "+source.items().coins()+" xu","Mua","Rời quầy")==0)
                source.buy(ids.get(choices.getSelectedIndex()));
            source.shop(false);
        } finally { shopShowing=false;focusGame(); }
    }
    private void toggleLab() {
        input.reset();
        if(lab!=null) {
            body.remove(lab.panel());active=lab.original();title=lab.originalTitle();lab=null;
        } else {
            lab=new DeveloperLab(this,active,title,audio::effect);active=lab.session();title=false;
            skin.style(lab.panel());body.add(lab.panel(),BorderLayout.EAST);
        }
        body.revalidate();body.repaint();focusGame();
    }
}
