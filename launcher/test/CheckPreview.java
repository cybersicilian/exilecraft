package exile;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import javax.imageio.ImageIO;
import javax.swing.*;

public final class CheckPreview {
    static void layout(Component c) {
        if (c instanceof Container parent) {
            parent.doLayout();
            for (Component child:parent.getComponents()) layout(child);
        }
    }
    static void paint(JComponent c,int w,int h,Path file) throws Exception {
        c.setSize(w,h);
        layout(c);
        layout(c);
        var image=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
        Graphics2D g=image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        c.printAll(g);
        g.dispose();
        ImageIO.write(image,"png",file.toFile());
    }
    public static void main(String[] args) throws Exception {
        Path dir=Path.of(args[0]);
        UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
        Theme.use();
        Target t=Check.official(dir.resolve("demo"));
        Delivery d=Delivery.bundled();
        SwingUtilities.invokeAndWait(()->{
            try {
                var ui=new Launcher(java.util.List.of(t),"",new Reports(dir), d,true);
                var f=Launcher.class.getDeclaredField("release");
                f.setAccessible(true);
                var v=Changes.data.entries().stream().filter(entry -> entry.manifest()!=null).findFirst().orElseThrow();
                f.set(ui,new Release(v.versionId(),java.net.URI.create("https://example.invalid/"),v.manifest()));
                var ch=Launcher.class.getDeclaredField("channels");
                ch.setAccessible(true);
                var channels=(JComboBox<?>)ch.get(ui);
                for (var a:channels.getActionListeners()) channels.removeActionListener(a);
                channels.setSelectedIndex(3);
                var sync=Launcher.class.getDeclaredMethod("sync");
                sync.setAccessible(true);
                sync.invoke(ui);
                var msg=Launcher.class.getDeclaredMethod("message",String.class);
                msg.setAccessible(true);
                msg.invoke(ui,"Ready to install");
                paint(ui.pane,960,620,dir.resolve("preview.png"));
                var b=Launcher.class.getDeclaredField("builds");
                b.setAccessible(true);
                @SuppressWarnings("unchecked") var installed=(JComboBox<Instances.Installed>)b.get(ui);
                installed.addItem(new Instances.Installed(dir,"Exilecraft "+v.versionId(),v.manifest()));
                msg.invoke(ui,"Up to date");
                paint(ui.pane,890,540,dir.resolve("installed.png"));
                installed.removeAllItems();
                installed.addItem(new Instances.Installed(dir,"Exilecraft 0.1.0","0".repeat(64)));
                sync.invoke(ui);
                msg.invoke(ui,"Pack update available");
                paint(ui.pane,890,540,dir.resolve("update.png"));
                paint(Changes.page(()->{}),610,570,dir.resolve("changes.png"));
            } catch (Exception e) { throw new RuntimeException(e); }
        });
    }
}
