import com.cybersicilian.exile_core.ui.client.dusk.DuskInk;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import javax.imageio.ImageIO;

/**
 * Contact sheets of the dusk ink over real jars, without the game: every GUI texture it would ink, before or after.
 *
 *   D=mods/exile-core/src/main/java/com/cybersicilian/exile_core/ui/client/dusk
 *   javac -d /some/dir $D/Dusk.java $D/DuskInk.java tools/gui/DuskSheet.java
 *   java -cp /some/dir DuskSheet out-prefix [--before] [--sprites] [--dir gui/] [--only text] jar...
 */
public final class DuskSheet {
    private static final int W = 2000, H = 2000;

    public static void main(String[] args) throws Exception {
        boolean before = false, sprites = false;
        String only = "", dir = "gui/";
        List<String> jars = new ArrayList<>();
        for (int i = 1; i < args.length; i++) {
            switch (args[i]) {
                case "--before" -> before = true;
                case "--sprites" -> sprites = true;
                case "--dir" -> dir = args[++i];
                case "--only" -> only = args[++i];
                default -> jars.add(args[i]);
            }
        }
        BufferedImage sheet = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
        int x = 0, y = 0, row = 0, page = 0;
        for (String jar : jars) {
            try (ZipFile zip = new ZipFile(jar)) {
                for (Enumeration<? extends ZipEntry> e = zip.entries(); e.hasMoreElements();) {
                    String name = e.nextElement().getName();
                    if (!name.matches("assets/[^/]+/textures/" + dir + ".*\\.png") || !name.contains(only)) continue;
                    if (name.contains("/gui/sprites/") != sprites) continue;
                    BufferedImage im;
                    try (InputStream in = zip.getInputStream(zip.getEntry(name))) {
                        im = ImageIO.read(in);
                    }
                    if (im == null) continue;
                    int w = im.getWidth(), h = im.getHeight();
                    if (w > W || h > H) continue;
                    int[] px = im.getRGB(0, 0, w, h, null, 0, w);
                    if (!DuskInk.isGrey(px, w, h, sprites)) continue;
                    System.out.println(new File(jar).getName() + "\t" + name + "\t" + w + "x" + h);
                    if (x + w > W) {
                        x = 0;
                        y += row + 4;
                        row = 0;
                    }
                    if (y + h > H) {
                        ImageIO.write(sheet, "png", new File(args[0] + "-" + page++ + ".png"));
                        sheet = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
                        x = y = row = 0;
                    }
                    sheet.setRGB(x, y, w, h, before ? px : DuskInk.ink(px, w, h, sprites), 0, w);
                    x += w + 4;
                    row = Math.max(row, h);
                }
            }
        }
        ImageIO.write(sheet, "png", new File(args[0] + "-" + page + ".png"));
    }
}
