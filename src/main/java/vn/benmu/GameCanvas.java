package vn.benmu;

import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import javax.swing.*;
import vn.benmu.model.Vec;

final class GameCanvas extends JPanel {
    private final GameWindow window;
    private final WorldRenderer renderer;
    private final NavigationRenderer navigation;
    private final BufferedImage frame=new BufferedImage(WorldRenderer.WIDTH,WorldRenderer.HEIGHT,BufferedImage.TYPE_INT_RGB);
    private final GameHud hud;
    GameCanvas(GameWindow window,Assets assets) {
        this.window=window;renderer=new WorldRenderer(assets);navigation=new NavigationRenderer(assets);hud=new GameHud(window.skin,assets);
        setBackground(new Color(11,19,21));setFocusable(true);
        setPreferredSize(new Dimension(768,500));
        var mouse=new MouseAdapter() {
            @Override public void mousePressed(MouseEvent e) {
                if(!SwingUtilities.isLeftMouseButton(e)||!picture().contains(e.getPoint())) return;
                requestFocusInWindow();
                var session=window.session();
                if(session.mode()==GameSession.Mode.DIALOG) {
                    if(hud.dialogueBounds(picture(),session).contains(e.getPoint())) session.nextDialogue();
                    return;
                }
                if(window.onTitle()||session.mode()!=GameSession.Mode.PLAY) return;
                Vec point=world(e.getPoint());
                if(window.lab()!=null&&window.lab().pick(point)) return;
                window.input.click(point);
            }
            @Override public void mouseReleased(MouseEvent e) { window.input.releaseMouse(); }
            @Override public void mouseMoved(MouseEvent e) { if(picture().contains(e.getPoint())) window.input.point(world(e.getPoint())); }
            @Override public void mouseDragged(MouseEvent e) { mouseMoved(e); }
        };
        addMouseListener(mouse);addMouseMotionListener(mouse);
    }
    Rectangle picture() {
        int scale=Math.max(1,Math.min(getWidth()/WorldRenderer.WIDTH,getHeight()/WorldRenderer.HEIGHT));
        int w=WorldRenderer.WIDTH*scale,h=WorldRenderer.HEIGHT*scale;
        return new Rectangle((getWidth()-w)/2,(getHeight()-h)/2,w,h);
    }
    private Vec world(Point p) {
        var bounds=picture();var camera=renderer.camera();
        return new Vec((p.x-bounds.x)*WorldRenderer.WIDTH/(double)bounds.width+camera.x(),
            (p.y-bounds.y)*WorldRenderer.HEIGHT/(double)bounds.height+camera.y());
    }
    @Override protected void paintComponent(Graphics p) {
        super.paintComponent(p);
        var game=window.session();
        if(game==null) return;
        long started=System.nanoTime();
        var off=frame.createGraphics();
        var g=(Graphics2D)p.create();
        try {
            renderer.draw(off,game,window.lab()==null?null:window.lab().debug());
            if(!window.onTitle()&&game.mode()==GameSession.Mode.PLAY)
                navigation.draw(off,game,renderer.camera(),window.guidanceMode(),window.lab()!=null&&window.lab().navigationDebug());
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
            var b=picture();
            g.drawImage(frame,b.x,b.y,b.width,b.height,null);
            hud.draw(g,b,game,window.onTitle());
        } catch(RuntimeException ex) {
            window.renderFailed(ex);
            g.setColor(PixelSkin.INK);
            g.drawString("Gặp lỗi hiển thị · Xem nhật ký",18,32);
        } finally {
            off.dispose();g.dispose();
            game.trace.renderNanos=System.nanoTime()-started;
        }
    }
}
