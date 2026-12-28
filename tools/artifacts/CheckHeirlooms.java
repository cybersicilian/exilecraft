import com.cybersicilian.exile.rules.artifact.*;
import com.cybersicilian.exile.rules.artifact.ArtifactRequest.Deed;
import com.cybersicilian.exile_legends.heirloom.HeirloomSprite;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.jar.JarFile;

/** Check the packaged compositors against real item masks. No game boot or world access. */
public class CheckHeirlooms {
    static final String PARTS = "assets/exile_legends/textures/artifact/";
    static final String GEAR = "assets/exile_tinkers/textures/item/artefact/";
    static final int ID = 3726;
    static final int CELL = 65;
    static final int COLS = Deed.values().length + 1;
    static final Map<String, int[]> parts = new HashMap<>();
    static final List<Optional<Deed>> histories = new ArrayList<>();

    static Map<String, int[]> load(String jar, String prefix) throws IOException {
        Map<String, int[]> result = new TreeMap<>();
        try (var file = new JarFile(jar)) {
            for (var entry : Collections.list(file.entries())) {
                String path = entry.getName();
                if (!path.startsWith(prefix) || !path.endsWith(".png")) continue;
                try (var in = file.getInputStream(entry)) {
                    var image = ImageIO.read(in);
                    int n = image.getWidth();
                    if (image.getHeight() != n || (prefix.equals(PARTS) && n != 16)) throw new AssertionError(path);
                    int[] pixels = image.getRGB(0, 0, n, n, null, 0, n);
                    if (!HeirloomSprite.hasOpaque(pixels)) throw new AssertionError(path);
                    result.put(path.substring(prefix.length(), path.length() - 4), pixels);
                }
            }
        }
        if (result.isEmpty()) throw new AssertionError(prefix);
        return result;
    }

    static int[] render(int[] base, HeirloomPower.Roll roll) {
        var style = HeirloomStyle.roll(ID, roll);
        var saved = HeirloomPower.decode(roll.encode()).orElseThrow();
        if (!style.equals(HeirloomStyle.roll(ID, saved))) throw new AssertionError(roll);
        int[] pixels = base.clone();
        style.decorate(pixels, (int) Math.sqrt(pixels.length));
        if (Arrays.equals(pixels, base)) throw new AssertionError("Invisible decoration " + roll);
        for (int i = 0; i < pixels.length; i++) {
            if ((pixels[i] >>> 24) != (base[i] >>> 24)) throw new AssertionError("Changed alpha " + roll);
        }
        return pixels;
    }

    static void label(Graphics2D g, String s, int x, int y, int size, int color) {
        g.setFont(new Font("SansSerif", Font.BOLD, size));
        g.setColor(new Color(color));
        g.drawString(s, x, y);
    }

    public static void main(String[] args) throws Exception {
        parts.putAll(load(args[0], PARTS));
        var gear = load(args[1], GEAR);
        histories.add(Optional.empty());
        for (Deed d : Deed.values()) histories.add(Optional.of(d));
        var sheet = new BufferedImage(1920, 1160, BufferedImage.TYPE_INT_RGB);
        var g = sheet.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setColor(new Color(0x201e27));
        g.fillRect(0, 0, sheet.getWidth(), sheet.getHeight());
        label(g, "Heirloom powers", 32, 46, 28, 0xffdb98);
        label(g, "Same item and materials across each row    /    33 powers    /    7 deeds plus no memory", 330, 44, 18, 0xc8bdcc);
        var rolls = new ArrayList<HeirloomPower.Roll>();
        int formIndex = 0;
        for (ArtifactForm form : ArtifactForm.values()) {
            var request = new ArtifactRequest(ID, Optional.of(form), 4, "Sora", "Ever", 510, List.of());
            var art = ArtifactGenerator.generate(request, ArtifactMaterials.all()).art();
            var sprite = ArtSprite.compose(art, id -> Optional.of(Objects.requireNonNull(parts.get(id), id)));
            if (!sprite.whole()) throw new AssertionError(sprite.missing());
            int x = 26 + (formIndex % 3) * 633, y = 76 + (formIndex / 3) * 270;
            label(g, form.noun, x + 2, y + 14, 18, 0xffdb98);
            for (int i = 0; i < histories.size(); i++) {
                String title = histories.get(i).map(d -> d.id()).orElse("none");
                label(g, title, x + 153 + i * 61 - g.getFontMetrics(new Font("SansSerif", Font.BOLD, 10)).stringWidth(title) / 2, y + 14, 10, 0xddd1c6);
            }
            var seen = new ArrayList<int[]>();
            int row = 0;
            for (var power : HeirloomPower.choices(form)) {
                int top = y + 26 + row++ * CELL;
                label(g, power.title, x + 2, top + 31, 11, 0xe6dddd);
                for (int i = 0; i < histories.size(); i++) {
                    var roll = new HeirloomPower.Roll(power, histories.get(i));
                    rolls.add(roll);
                    int[] px = render(sprite.argb(), roll);
                    if (seen.stream().anyMatch(other -> Arrays.equals(other, px))) throw new AssertionError(roll);
                    seen.add(px);
                    var tile = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
                    tile.setRGB(0, 0, 16, 16, px, 0, 16);
                    g.drawImage(tile, x + 129 + i * 61, top + 3, 48, 48, null);
                }
            }
            formIndex++;
        }
        int tested = 0;
        for (var item : gear.entrySet()) {
            for (var roll : rolls) {
                render(item.getValue(), roll);
                tested++;
            }
        }
        if (rolls.size() != 264) throw new AssertionError(rolls.size());
        label(g, "Packaged sprite check", 1300, 950, 20, 0xffdb98);
        label(g, parts.size() + " layers   /   " + rolls.size() + " rendered states", 1300, 988, 17, 0xe6dddd);
        label(g, gear.size() + " gear masks   /   " + tested + " inheritance checks", 1300, 1018, 17, 0xe6dddd);
        g.dispose();
        ImageIO.write(sheet, "png", new File(args[2]));
        System.out.printf("%d parts, %d distinct form states, %d gear masks, %d inherited styles%n",
                parts.size(), rolls.size(), gear.size(), tested);
    }
}
