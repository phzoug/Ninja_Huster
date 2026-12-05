package vn.benmu;

import java.awt.*;
import java.awt.image.BufferedImage;
import javax.swing.*;
import javax.swing.border.AbstractBorder;
import javax.swing.text.JTextComponent;

/** Shared chrome sourced from the pack's Theme Wood. Text uses the Vietnamese-safe asset fallback. */
final class PixelSkin {
    static final Color INK=new Color(244,231,199),GOLD=new Color(241,207,142),
        FOREST=new Color(22,40,32),DEEP=new Color(13,27,22),MUTED=new Color(177,199,172);
    private final Assets assets;
    private final Font body;

    PixelSkin(Assets assets) { this.assets=assets;body=assets.font(13); }
    Font font() { return body; }
    boolean hasSprite(String key) { return assets.hasImage(key); }
    void box(Graphics2D g,String art,int x,int y,int w,int h) {
        nineSlice(g,assets.image(art),x,y,w,h);
    }
    private static void nineSlice(Graphics2D target,BufferedImage source,int x,int y,int w,int h) {
        if(w<2||h<2) return;
        var g=(Graphics2D)target.create();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        int sw=source.getWidth(),sh=source.getHeight(),sx=Math.min(4,sw/3),sy=Math.min(4,sh/3);
        int dx=Math.min(sx*2,w/2),dy=Math.min(sy*2,h/2);
        int[] ax={0,sx,sw-sx,sw},ay={0,sy,sh-sy,sh},bx={x,x+dx,x+w-dx,x+w},by={y,y+dy,y+h-dy,y+h};
        for(int j=0;j<3;j++) for(int i=0;i<3;i++)
            g.drawImage(source,bx[i],by[j],bx[i+1],by[j+1],ax[i],ay[j],ax[i+1],ay[j+1],null);
        g.dispose();
    }
    void icon(Graphics2D target,String key,int x,int y,int limit) {
        if(!assets.hasImage(key)) return;
        BufferedImage img=assets.image(key);
        int factor=Math.max(1,limit/Math.max(img.getWidth(),img.getHeight()));
        int w=img.getWidth()*factor,h=img.getHeight()*factor;
        if(w>limit||h>limit) {
            double ratio=limit/(double)Math.max(w,h);
            w=Math.max(1,(int)(w*ratio));h=Math.max(1,(int)(h*ratio));
        }
        var g=(Graphics2D)target.create();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        g.drawImage(img,x+(limit-w)/2,y+(limit-h)/2,w,h,null);g.dispose();
    }
    Icon slotIcon(String art,int size) {
        return new Icon(){
            public int getIconWidth(){return size;}
            public int getIconHeight(){return size;}
            public void paintIcon(Component c,Graphics g,int x,int y){
                box((Graphics2D)g,"uiSlot",x,y,size,size);
                icon((Graphics2D)g,art,x+4,y+4,size-8);
            }
        };
    }
    JButton button(String title,Runnable run) {
        JButton button=new JButton(title);
        decorateButton(button);
        button.addActionListener(e->run.run());
        return button;
    }
    private void decorateButton(JButton button) {
        button.setFont(body);button.setForeground(INK);button.setBackground(FOREST);
        button.setContentAreaFilled(false);button.setRolloverEnabled(true);button.setOpaque(false);
        button.setBorder(new AbstractBorder() {
            @Override public Insets getBorderInsets(Component c) {return new Insets(8,12,8,12);}
            @Override public void paintBorder(Component c,Graphics graphics,int x,int y,int w,int h) {
                String art=button.getModel().isPressed()?"uiPressed":button.getModel().isRollover()?"uiHover":"uiButton";
                Graphics2D g=(Graphics2D)graphics.create();
                g.clip(new Rectangle(x,y,w,h));
                var rim=new java.awt.geom.Area(new Rectangle(x,y,w,h));
                rim.subtract(new java.awt.geom.Area(new Rectangle(x+7,y+6,Math.max(0,w-14),Math.max(0,h-12))));
                g.clip(rim);
                box(g,art,x,y,w,h);
                if(button.hasFocus()) { g.setColor(GOLD);g.drawRect(x+3,y+3,w-7,h-7); }
                g.dispose();
            }
        });
        // Strip the default painted background, then fill the center behind the label using the skin's palette.
        button.setContentAreaFilled(true);button.setOpaque(true);
    }
    void style(Component c) {
        if(c instanceof JComponent item) {
            if(item instanceof JButton b) decorateButton(b);
            else {
                item.setFont(body);
                item.setForeground(INK);
                item.setBackground(item instanceof JTextComponent?DEEP:FOREST);
                if(item instanceof JPanel||item instanceof JLabel||item instanceof JViewport) item.setOpaque(true);
                if(item instanceof JTextComponent field) {
                    field.setCaretColor(INK);field.setSelectionColor(new Color(87,101,69));field.setSelectedTextColor(INK);
                }
                if(item instanceof JList<?> list) { list.setSelectionBackground(new Color(81,97,65));list.setSelectionForeground(INK); }
                if(item instanceof JLabel label&&label.getText()!=null&&label.getText().startsWith("<html>")) label.setOpaque(false);
            }
        }
        if(c instanceof Container parent) for(Component child:parent.getComponents()) style(child);
    }
    int option(JFrame owner,Object bodyValue,String title,Object[] options,int initial) {
        JDialog dialog=new JDialog(owner,title,Dialog.ModalityType.APPLICATION_MODAL);
        dialog.setUndecorated(true);
        int[] choice={-1};
        JPanel display=new JPanel(new BorderLayout(8,9));
        JComponent content=bodyValue instanceof JComponent child?child:new JLabel(bodyValue.toString());
        display.add(content,BorderLayout.CENTER);
        JPanel actions=new JPanel(new FlowLayout(FlowLayout.RIGHT,6,0));
        JButton[] buttons=new JButton[options.length];
        for(int i=0;i<options.length;i++) {
            final int index=i;
            buttons[i]=button(options[i].toString(),()->{choice[0]=index;dialog.setVisible(false);});
            actions.add(buttons[i]);
        }
        display.add(actions,BorderLayout.SOUTH);
        style(display);
        dialog.setContentPane(card(title,display));
        dialog.getRootPane().setDefaultButton(buttons[Math.clamp(initial,0,buttons.length-1)]);
        dialog.getRootPane().registerKeyboardAction(e->dialog.setVisible(false),
            KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_ESCAPE,0),JComponent.WHEN_IN_FOCUSED_WINDOW);
        dialog.pack();
        dialog.setLocationRelativeTo(owner);
        try { dialog.setVisible(true); }
        finally { dialog.dispose(); }
        return choice[0];
    }
    JPanel card(String title,JComponent inside) {
        JPanel card=new JPanel(new BorderLayout(6,8)) {
            @Override protected void paintComponent(Graphics graphics) {
                Graphics2D g=(Graphics2D)graphics;
                g.setColor(FOREST);g.fillRect(0,0,getWidth(),getHeight());
                box(g,"uiPanel",0,0,getWidth(),getHeight());
                g.setColor(FOREST);g.fillRect(10,10,Math.max(0,getWidth()-20),Math.max(0,getHeight()-20));
            }
        };
        card.setBorder(BorderFactory.createEmptyBorder(15,18,14,18));
        var headline=new JLabel(title,slotIcon("stamp",24),SwingConstants.LEADING);
        headline.setForeground(GOLD);headline.setFont(body.deriveFont(Font.BOLD,18f));
        card.add(headline,BorderLayout.NORTH);card.add(inside,BorderLayout.CENTER);
        return card;
    }
}
