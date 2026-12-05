package vn.benmu;

import java.awt.event.KeyEvent;
import java.util.*;
import vn.benmu.model.Vec;
import static java.awt.event.KeyEvent.*;

/** Held keys and one-shot edges are separate, so OS repeat cannot change game movement. */
final class InputState {
    private final Set<Integer> held=new HashSet<>(),pressed=new HashSet<>();
    private Vec cursor=Vec.ZERO;
    private boolean aiming,mouseButton,click;
    private String event="—";
    void keyDown(int code) { if(held.add(code)) { pressed.add(code);event="↓ "+KeyEvent.getKeyText(code); } }
    void keyUp(int code) { held.remove(code);event="↑ "+KeyEvent.getKeyText(code); }
    void click(Vec world) { point(world);mouseButton=true;click=true; }
    void point(Vec world) { cursor=world;aiming=true; }
    void clearMouse() { mouseButton=false;click=false; }
    void releaseMouse() { mouseButton=false; }
    void reset() { held.clear();pressed.clear();mouseButton=false;click=false;aiming=false;event="Mất focus / đã xóa phím"; }
    boolean edge(int code) { return pressed.remove(code); }
    Set<Integer> held() { return Set.copyOf(held); }
    String event() { return event; }
    Vec movement() {
        return new Vec(on(VK_D,VK_RIGHT)-on(VK_A,VK_LEFT),on(VK_S,VK_DOWN)-on(VK_W,VK_UP));
    }
    private int on(int a,int b) { return held.contains(a)||held.contains(b)?1:0; }
    private int pulse(int a,int b) { return on(a,b)!=0||pressed.contains(a)||pressed.contains(b)?1:0; }
    GameSession.Input sample(Vec player) {
        Vec dir=new Vec(pulse(VK_D,VK_RIGHT)-pulse(VK_A,VK_LEFT),
            pulse(VK_S,VK_DOWN)-pulse(VK_W,VK_UP));
        Vec aim=aiming?cursor.sub(player):Vec.ZERO;
        var sample=new GameSession.Input(dir,aim,mouseButton||click||held.contains(VK_J)||edge(VK_J),
            edge(VK_SPACE),edge(VK_E)||edge(VK_ENTER),edge(VK_F),edge(VK_X),edge(VK_Q),held.contains(VK_C),edge(VK_V));
        pressed.clear();click=false;return sample;
    }
}
