package vn.benmu;

import java.awt.Font;
import java.awt.image.BufferedImage;
import java.io.*;
import java.util.*;
import javax.imageio.ImageIO;
import javax.sound.sampled.*;
import vn.benmu.world.Tables;

/** Decodes each sprite once; audio failures do not stop the game on devices without a mixer. */
final class Assets {
    private final Content data;
    private final Map<String,BufferedImage> images=new HashMap<>();
    private Font baseFont;
    private final List<String> errors=new ArrayList<>();
    Assets(Content data) { this.data=data; }
    boolean hasImage(String name) { return data.assets.has(name)&&data.assets.get(name).endsWith(".png"); }
    BufferedImage image(String name) {
        return images.computeIfAbsent(name,id->{
            try(var in=Tables.open(data.assets.get(id))) {
                var value=ImageIO.read(in);
                if(value==null) throw new IOException("Định dạng ảnh không hợp lệ");
                return value;
            } catch(IOException|IllegalArgumentException e) {
                errors.add(id+": "+e.getMessage());
                throw new IllegalStateException("Không đọc được ảnh "+id,e);
            }
        });
    }
    void preload() {
        for(String id:data.assets.ids()) if(hasImage(id)) image(id);
        font(13);
    }
    Font font(float size) {
        if(baseFont==null) {
            baseFont=new Font(Font.SANS_SERIF,Font.PLAIN,13);
            try(var in=Tables.open("assets/font.ttf")) {
                Font original=Font.createFont(Font.TRUETYPE_FONT,in);
                if(original.canDisplayUpTo("Ấn Tam Triều · Đã mở khóa")<0) baseFont=original;
            } catch(Exception e) { errors.add("Font: "+e.getMessage()); }
        }
        return baseFont.deriveFont(size);
    }
    List<String> errors() { return List.copyOf(errors); }

    static final class Audio implements AutoCloseable {
        private final java.util.concurrent.ExecutorService thread=java.util.concurrent.Executors.newSingleThreadExecutor(r->{
            var t=new Thread(r,"ben-mu-audio");t.setDaemon(true);return t;
        });
        private final Map<String,Clip> effects=new LinkedHashMap<>();
        private volatile String requested="";
        private volatile boolean muted;
        private volatile String problem="";
        private Clip music;
        private String playing="";
        void mute(boolean value) {
            muted=value;
            thread.execute(()->{ if(music!=null) { if(value) music.stop();else music.loop(Clip.LOOP_CONTINUOUSLY); } });
        }
        boolean muted() { return muted; }
        String problem() { return problem; }
        void music(String track) {
            if(track.equals(requested)) return;
            requested=track;
            thread.execute(()-> {
                if(!requested.equals(track)||track.equals(playing)) return;
                if(music!=null) { music.close();music=null; }
                playing=track;
                try { music=open("m_"+track,.42);if(!muted) music.loop(Clip.LOOP_CONTINUOUSLY); }
                catch(Exception e) { problem=e.toString(); }
            });
        }
        void effect(String id) {
            if(muted) return;
            thread.execute(()->{
                if(muted) return;
                try {
                    Clip clip=effects.get(id);
                    if(clip==null) {
                        if(effects.size()>=12) {
                            var iterator=effects.values().iterator();iterator.next().close();iterator.remove();
                        }
                        clip=open(id,.49); effects.put(id,clip);
                    }
                    if(!clip.isRunning()) { clip.setFramePosition(0);clip.start(); }
                } catch(Exception e) { problem=e.toString(); }
            });
        }
        static AudioInputStream decode(String id) throws IOException,UnsupportedAudioFileException {
            var raw=new BufferedInputStream(Tables.open("audio/"+id+".au"));
            try {
                var source=AudioSystem.getAudioInputStream(raw);
                var f=source.getFormat();
                return AudioSystem.getAudioInputStream(new AudioFormat(f.getSampleRate(),16,f.getChannels(),true,false),source);
            } catch(IOException|UnsupportedAudioFileException|IllegalArgumentException e) { raw.close();throw e; }
        }
        private Clip open(String id,double volume) throws Exception {
            try(var decoded=decode(id)) {
                Clip clip=AudioSystem.getClip();
                try {
                    clip.open(decoded);
                    if(clip.isControlSupported(FloatControl.Type.MASTER_GAIN)) {
                        var gain=(FloatControl)clip.getControl(FloatControl.Type.MASTER_GAIN);
                        gain.setValue((float)Math.max(gain.getMinimum(),20*Math.log10(volume)));
                    }
                    return clip;
                } catch(Exception e) { clip.close();throw e; }
            }
        }
        @Override public void close() {
            thread.execute(()->{ if(music!=null) music.close();effects.values().forEach(Clip::close); });
            thread.shutdown();
        }
    }
}
