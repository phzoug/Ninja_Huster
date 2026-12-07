package vn.benmu;

import java.awt.*;
import java.util.*;
import java.util.List;
import javax.swing.*;

/** Schematic map. Locked, unseen regions are drawn without their names or hidden content. */
final class WorldMapView extends JComponent {
    private static final Color BACK=new Color(18,31,31), OPEN=new Color(62,104,83);
    private static final Color SAND=new Color(247,222,162), FOG=new Color(52,65,65);
    private static final Map<String,Point> NODES=new LinkedHashMap<>();
    static {
        node("quay",62,222); node("grove",177,222); node("marsh",291,222); node("tower",405,222);
        node("coast",520,222); node("cave",520,298); node("peak",412,298);
        node("archive",230,130); node("garden",76,70); node("ruins",183,54); node("falls",298,54);
        node("works",412,54); node("kiln",522,74); node("crypt",522,140); node("sky",75,139);
    }
    private static void node(String id,int x,int y) { NODES.put(id,new Point(x,y)); }
    private final GameSession game;
    private final Font labels;
    WorldMapView(GameSession game,Font labels) {
        this.game=game;this.labels=labels;setPreferredSize(new Dimension(584,365));
    }
    @Override protected void paintComponent(Graphics canvas) {
        var g=(Graphics2D)canvas.create();
        g.setColor(BACK);g.fillRect(0,0,getWidth(),getHeight());
        g.scale(getWidth()/584.0,getHeight()/365.0);
        g.setFont(labels.deriveFont(11f));
        var guide=game.navigation.current();
        List<WorldGraph.Gate> route=guide==null||guide.route()==null?List.of():guide.route().gates();
        Set<String> reachable=game.data.navigationGraph().reachableMaps(game);
        for(String id:NODES.keySet()) for(var edge:game.data.navigationGraph().exits(id)) {
            if(edge.from().equals(edge.to())||!NODES.containsKey(edge.to())||!game.progress().allows(edge.site().hidden())) continue;
            boolean open=game.data.navigationGraph().open(game,edge);
            if(!known(id,reachable)&&!known(edge.to(),reachable)) continue;
            if(!open&&edge.from().equals("archive")&&!known(edge.to(),reachable)) continue;
            Point from=NODES.get(id),to=NODES.get(edge.to());
            g.setColor(open?new Color(83,116,101):new Color(85,75,71));
            int shift=edge.from().compareTo(edge.to())<0?2:-2;
            g.drawLine(from.x,from.y+shift,to.x,to.y+shift);
        }
        g.setStroke(new BasicStroke(2));
        for(var gate:route) {
            Point a=NODES.get(gate.from()),b=NODES.get(gate.to());
            if(a!=null&&b!=null) { g.setColor(SAND);g.drawLine(a.x,a.y,b.x,b.y); }
        }
        g.setStroke(new BasicStroke(1));
        for(var node:NODES.entrySet()) {
            String id=node.getKey();var p=node.getValue();
            boolean seen=game.progress().visited().contains(id),available=known(id,reachable);
            boolean open=reachable.contains(id);
            boolean target=guide!=null&&id.equals(guide.effective().map())&&(available||!route.isEmpty());
            boolean player=id.equals(game.map().id);
            g.setColor(open?OPEN:FOG);g.fillRect(p.x-51,p.y-12,102,24);
            g.setColor(player?Color.WHITE:target?SAND:seen?new Color(135,181,144):new Color(87,114,105));
            g.drawRect(p.x-51,p.y-12,102,24);
            String label=available?game.data.maps.get(id).title:"Chưa mở";
            int width=g.getFontMetrics().stringWidth(label);
            g.setColor(available?new Color(241,239,219):new Color(160,173,166));
            g.drawString(label,p.x-width/2,p.y+4);
        }
        g.setColor(SAND);g.drawString("Vàng: tuyến đề xuất / mục tiêu",18,345);
        g.setColor(Color.WHITE);g.drawString("Trắng: vị trí hiện tại",230,345);
        g.setColor(new Color(135,181,144));g.drawString("Viền xanh: đã ghé",400,345);
        g.dispose();
    }
    private boolean known(String id,Set<String> reachable) {
        return game.progress().visited().contains(id)||reachable.contains(id);
    }
}
