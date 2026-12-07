package vn.benmu;

import java.awt.GraphicsEnvironment;
import java.nio.file.Path;
import java.util.Arrays;
import javax.swing.*;

public final class Main {
    public static void main(String[] args) throws Exception {
        var content=new Content();
        if(Arrays.asList(args).contains("--check")) {
            System.out.printf("Đã đọc %d bản đồ, %d vũ khí, %d nhân vật và %d loại địch.%n",
                content.maps.ids().size(),content.weapons.ids().size(),content.heroes.ids().size(),content.enemies.ids().size());
            return;
        }
        if(GraphicsEnvironment.isHeadless()) {
            System.err.println("Game cần phiên đồ họa. Dùng --check để kiểm tra dữ liệu.");
            return;
        }
        boolean dev=Arrays.asList(args).contains("--dev");
        Path save=Path.of(System.getProperty("user.home"),".ninja-ben-mu","java-save.properties");
        var assets=new Assets(content);
        assets.preload();
        SwingUtilities.invokeLater(()->new GameWindow(content,assets,save,dev).show());
    }
}
