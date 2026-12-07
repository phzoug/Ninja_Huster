package vn.benmu;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

/** Pixel HUD and dialogue card, independent of native windows for render regression tests. */
final class GameHud {
    private final PixelSkin skin;
    private final Assets assets;
    GameHud(PixelSkin skin,Assets assets) { this.skin=skin;this.assets=assets; }

    Rectangle dialogueBounds(Rectangle view,GameSession game) {
        int margin=Math.max(8,view.width/22);
        int height=95;
        var story=game.dialogue();
        if(story!=null&&game.page()<story.lines().size()) {
            var probe=new BufferedImage(1,1,BufferedImage.TYPE_INT_ARGB).createGraphics();
            try {
                probe.setFont(skin.font());
                int lines=wrap(probe,story.lines().get(game.page()),view.width-2*margin-91).size();
                height=Math.min(Math.max(96,view.height-62),Math.max(94,64+(lines-1)*probe.getFontMetrics().getHeight()));
            } finally { probe.dispose(); }
        }
        return new Rectangle(view.x+margin,view.y+view.height-height-9,view.width-2*margin,height);
    }
    void draw(Graphics2D g,Rectangle view,GameSession game,boolean title) {
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        g.setFont(skin.font());
        if(title) { title(g,view);return; }
        var p=game.player();
        int hudX=view.x+9,hudY=view.y+9,hudWidth=Math.min(192,view.width/2);
        pad(g,hudX,hudY,hudWidth,52);
        skin.icon(g,p.hero().icon(),hudX+5,hudY+8,35);
        g.setColor(PixelSkin.GOLD);
        g.drawString(p.hero().name()+"  ·  "+clip(g,game.map().title,hudWidth-76),hudX+43,hudY+19);
        hearts(g,hudX+43,hudY+25,hudWidth-50,p.health(),p.maxHealth());
        if(game.mode()==GameSession.Mode.DIALOG) {
            dialogue(g,view,game);return;
        }
        if(game.mode()==GameSession.Mode.DEAD) {
            intro(g,view,"Đã gục","NINJA BẾN MÙ","Enter để trở về đèn trạm");return;
        }
        int h=31,y=view.y+view.height-h-8;
        String selected=game.items().weapon();
        var weapon=game.data.weapons.get(selected).definition();
        int width=Math.min(view.width-16,Math.max(250,g.getFontMetrics().stringWidth(weapon.name())+190));
        pad(g,view.x+8,y,width,h);
        skin.icon(g,weapon.icon(),view.x+12,y+5,19);
        g.setColor(PixelSkin.INK);g.drawString(clip(g,weapon.name(),width-183),view.x+34,y+19);
        int counter=view.x+width-141;
        skin.icon(g,"coin",counter,y+8,13);g.drawString(""+game.items().coins(),counter+15,y+19);
        skin.icon(g,"rice",counter+40,y+7,14);g.drawString(""+game.items().rations(),counter+56,y+19);
        skin.icon(g,"bell",counter+76,y+6,16);
        String skill=game.combat.powerRemaining()>0?String.format(java.util.Locale.ROOT,"X %.1f",game.combat.powerRemaining()):"X sẵn";
        g.setColor(game.combat.powerRemaining()>0?PixelSkin.MUTED:PixelSkin.GOLD);
        g.drawString(skill,counter+96,y+19);
        var boss=game.enemies().stream().filter(e->e.alive()&&e.engaged()&&e.definition.boss()).findFirst().orElse(null);
        if(boss!=null) boss(g,view,boss);
        else if(!game.notice().isEmpty()) message(g,view,game.notice(),view.y+73);
        if(game.mode()==GameSession.Mode.PLAY)
            game.quests.nearest().ifPresent(s->message(g,view,"E  ·  "+s.title(),y-26));
    }
    private void hearts(Graphics2D g,int x,int y,int width,double health,double max) {
        BufferedImage img=assets.image("heart");
        int count=Math.max(1,(int)Math.ceil(max));
        int spacing=Math.max(10,Math.min(15,width/count));
        int allowed=Math.max(1,width/spacing);
        for(int i=0;i<(count<=allowed?count:0);i++) {
            int frame=(int)Math.round(Math.clamp(health-i,0,1)*4);
            g.drawImage(img,x+i*spacing,y,x+i*spacing+14,y+14,frame*16,0,frame*16+16,16,null);
        }
        if(count>allowed) {
            g.setColor(PixelSkin.INK);g.drawString(String.format(java.util.Locale.ROOT,"%.0f / %.0f",health,max),x,y+13);
        }
    }
    private void boss(Graphics2D g,Rectangle view,Enemy boss) {
        int w=Math.min(252,view.width-22),x=view.x+(view.width-w)/2,y=view.y+62;
        pad(g,x,y,w,36);
        skin.icon(g,boss.definition.id()+"Faceset",x+4,y+5,22);
        g.setColor(PixelSkin.GOLD);g.drawString(clip(g,boss.definition.name()+" · Pha "+boss.stage(),w-42),x+30,y+15);
        g.setColor(new Color(57,34,32));g.fillRect(x+29,y+21,w-37,6);
        g.setColor(new Color(237,134,98));g.fillRect(x+29,y+21,(int)((w-37)*Math.clamp(boss.health()/boss.maxHealth(),0,1)),6);
    }
    private void dialogue(Graphics2D g,Rectangle view,GameSession game) {
        var story=game.dialogue();
        if(story==null||story.lines().isEmpty()) return;
        Rectangle b=dialogueBounds(view,game);
        pad(g,b.x,b.y,b.width,b.height);
        String portrait=skin.hasSprite(story.face())?story.face():"letter";
        skin.box(g,"uiSlot",b.x+10,b.y+13,56,56);
        skin.icon(g,portrait,b.x+14,b.y+17,48);
        g.setColor(PixelSkin.GOLD);g.setFont(skin.font().deriveFont(Font.BOLD,15f));
        g.drawString(clip(g,story.title(),b.width-90),b.x+75,b.y+23);
        g.setFont(skin.font());g.setColor(PixelSkin.INK);
        String text=story.lines().get(game.page());
        List<String> lines=wrap(g,text,b.width-91);
        int limit=b.y+b.height-26,baseline=b.y+43;
        while(lines.size()*g.getFontMetrics().getHeight()>limit-baseline+14&&g.getFont().getSize()>10) {
            g.setFont(g.getFont().deriveFont(g.getFont().getSize2D()-1));lines=wrap(g,text,b.width-91);
        }
        for(String line:lines) {
            if(baseline>limit) break;
            g.drawString(line,b.x+75,baseline);baseline+=g.getFontMetrics().getHeight();
        }
        String next=(game.page()+1)+"/"+story.lines().size()+"  ·  E / nhấp để tiếp tục";
        g.setColor(PixelSkin.GOLD);
        skin.icon(g,"uiArrow",b.x+b.width-21,b.y+b.height-19,12);
        g.drawString(next,b.x+b.width-g.getFontMetrics().stringWidth(next)-26,b.y+b.height-9);
    }
    private void title(Graphics2D g,Rectangle view) {
        intro(g,view,"Ninja_Huster","","Enter để lên đường");
    }
    private void intro(Graphics2D g,Rectangle view,String title,String subtitle,String hint) {
        g.setColor(new Color(13,27,22,151));g.fillRect(view.x,view.y,view.width,view.height);
        int w=Math.min(410,view.width-34),h=Math.min(139,view.height-24),x=view.x+(view.width-w)/2,y=view.y+(view.height-h)/2;
        pad(g,x,y,w,h);
        skin.icon(g,"stamp",x+w/2-14,y+8,28);
        g.setFont(skin.font().deriveFont(Font.BOLD,w<300?23f:30f));g.setColor(PixelSkin.GOLD);
        center(g,title,x,w,y+64);
        g.setFont(skin.font());g.setColor(PixelSkin.INK);
        center(g,subtitle,x,w,y+86);
        g.setColor(PixelSkin.MUTED);center(g,hint,x,w,y+111);
    }
    private void pad(Graphics2D g,int x,int y,int w,int h) {
        g.setColor(new Color(12,24,19,171));g.fillRect(x+2,y+3,w,h);
        skin.box(g,"uiPanel",x,y,w,h);
        g.setColor(new Color(24,41,32,242));g.fillRect(x+6,y+6,Math.max(0,w-12),Math.max(0,h-12));
    }
    private void message(Graphics2D g,Rectangle view,String text,int y) {
        String safe=clip(g,text,view.width-34);
        int w=g.getFontMetrics().stringWidth(safe)+20,x=view.x+(view.width-w)/2;
        pad(g,x,y,w,22);g.setColor(PixelSkin.INK);g.drawString(safe,x+10,y+15);
    }
    private static String clip(Graphics2D g,String text,int width) {
        if(g.getFontMetrics().stringWidth(text)<=width) return text;
        while(!text.isEmpty()&&g.getFontMetrics().stringWidth(text+"…")>width)
            text=text.substring(0,text.offsetByCodePoints(text.length(),-1));
        return text+"…";
    }
    static List<String> wrap(Graphics2D g,String paragraph,int width) {
        List<String> lines=new ArrayList<>();
        String line="";
        for(String word:paragraph.split("\\s+")) {
            String merged=line.isEmpty()?word:line+" "+word;
            if(!line.isEmpty()&&g.getFontMetrics().stringWidth(merged)>width) { lines.add(line);line=word; }
            else line=merged;
        }
        if(!line.isEmpty()) lines.add(line);
        return lines;
    }
    private static void center(Graphics2D g,String text,int x,int width,int y) {
        g.drawString(text,x+(width-g.getFontMetrics().stringWidth(text))/2,y);
    }
}
