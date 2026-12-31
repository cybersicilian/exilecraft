import com.cybersicilian.exile.rules.units.EnergyUnits;
import com.cybersicilian.exile.rules.units.PhysicalUnits;
import com.cybersicilian.exile_core.compat.MeasuredLabels;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Set;
import java.util.TreeSet;
import net.createmod.catnip.lang.LangBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.analysis.Analyzer;
import org.objectweb.asm.tree.analysis.BasicVerifier;

/** The two phases run in separate JVMs. The second actually uses the transformed Minecraft classes. */
public final class CheckReadouts {
    private static final String[] CONFIGS = {"readout-core.json", "readout-mods.json"};

    private static byte[] bytes(String name) throws Exception {
        try (var in = CheckReadouts.class.getResourceAsStream("/" + name.replace('.', '/') + ".class")) {
            if (in == null) throw new IllegalStateException("Missing pinned class " + name);
            return in.readAllBytes();
        }
    }

    private static ClassNode read(byte[] bytes) {
        var node = new ClassNode();
        new ClassReader(bytes).accept(node, 0);
        return node;
    }

    private static Set<String> targets(String mixin) throws Exception {
        var values = read(bytes(mixin)).invisibleAnnotations.stream()
                .filter(a -> a.desc.endsWith("/Mixin;")).findFirst().orElseThrow().values;
        Set<String> names = new TreeSet<>();
        for (int i = 0; i < values.size(); i += 2) {
            if (!Set.of("targets", "value").contains(values.get(i))) continue;
            for (Object v : (Iterable<?>) values.get(i + 1)) names.add(v instanceof Type t ? t.getClassName() : (String) v);
        }
        if (names.isEmpty()) throw new IllegalStateException("Missing targets for " + mixin);
        return names;
    }

    private static void weave() throws Exception {
        var mixins = OfflineMixin.start(CONFIGS);
        Set<String> all = new TreeSet<>(), literal = new TreeSet<>();
        for (String config : CONFIGS) {
            var json = JsonParser.parseString(Files.readString(Path.of(config))).getAsJsonObject();
            for (var hook : json.getAsJsonArray("mixins")) {
                String name = json.get("package").getAsString() + "." + hook.getAsString();
                var targets = targets(name);
                all.addAll(targets);
                if (name.endsWith(".MeasuredLabelsMixin")) literal.addAll(targets);
            }
        }
        int methods = 0, labels = 0;
        for (String name : all) {
            var before = bytes(name);
            var after = mixins.transformClassBytes(name, name, before);
            if (Arrays.equals(before, after)) throw new AssertionError("No mixin applied to " + name);
            var type = read(after);
            if (literal.contains(name)) {
                // Same post-apply hook as CompatMixinPlugin, with the whole pinned pack available.
                int n = MeasuredLabels.apply(type);
                if (n == 0) throw new AssertionError("Review changed measurement in " + name);
                labels += n;
                var writer = new ClassWriter(0);
                type.accept(writer);
                after = writer.toByteArray();
                type = read(after);
            }
            for (var method : type.methods) {
                if (method.instructions.size() == 0) continue;
                if (name.startsWith("com.crist.celestech.")) {
                    for (var op : method.instructions) {
                        if (op instanceof LdcInsnNode l && Set.of("FE/t", "FE", " K", "su").contains(l.cst))
                            throw new AssertionError("Unpaired caption in " + name + "." + method.name);
                    }
                }
                new Analyzer<>(new BasicVerifier()).analyze(type.name, method);
                methods++;
            }
            Path dest = Path.of("woven", type.name + ".class");
            Files.createDirectories(dest.getParent());
            Files.write(dest, after);
        }
        System.out.printf("Verified %d classes, %d methods and %d literal measurements%n", all.size(), methods, labels);
    }

    private static void check(String key, String template, String expected, Object... args) {
        var nativeArgs = args.clone();
        var component = Component.translatableWithFallback(key, template, nativeArgs);
        String result = component.getString();
        if (!result.equals(expected) || !component.copy().getString().equals(expected) || !Arrays.equals(args, nativeArgs))
            throw new AssertionError(key + " gave " + result + ", expected " + expected);
    }

    /** Compare the generated guide, exact dials and the two implementations of compact energy labels. */
    private static void compareScales() throws Exception {
        int count = 0;
        for (var row : Files.readAllLines(Path.of("scales.tsv"))) {
            int split = row.indexOf('\t');
            long n = Long.parseLong(row.substring(0, split));
            var expected = row.substring(split + 1);
            var actual = String.join("\t", PhysicalUnits.stored(n), PhysicalUnits.output(n), PhysicalUnits.shaftPower(n),
                    PhysicalUnits.FLUID_RATE.show(n), PhysicalUnits.ITEM_RATE.show(n), PhysicalUnits.duration(n));
            if (!actual.equals(expected)) throw new AssertionError("Guide " + row + " vs dials " + actual);
            if (!EnergyUnits.joules(n).equals(rearth.oritech.util.EnergyUnits.joules(n))
                    || !EnergyUnits.watts(n).equals(rearth.oritech.util.EnergyUnits.watts(n)))
                throw new AssertionError("Oritech and pack energy formats differ at " + n);
            count++;
        }
        if (count == 0) throw new AssertionError("No scale checks");
        System.out.println("Verified guide, dial and Oritech scales for " + count + " inputs");
    }

    private static void display() throws Exception {
        compareScales();
        check("gui.celestech.energy", "%s / %s FE (%s%%)", "1 / 2 MJ (50%)",
                Component.literal("10,000").withStyle(ChatFormatting.YELLOW), 20000, 50);
        check("title.oritech.machine_energy_production", "%s RF/t", "8 kW", 4);
        check("title.oritech.steam_production", "%s su/t", "240 mB/s", 12);
        check("title.oritech.steam_consumption", "%s su/t", "240 mB/s", 240);
        check("wiki.celestech.receta.fundicion", "%s K", "26.85 °C", 300);
        check("tooltip.oritech.progress_indicator", "%s / %s ticks (base %s ticks)", "0.05 / 1 s (base 2 s)", 1, 20, 40);
        check("gui.neovitae.routing.rate_max", "Max: %s FE", "Max: 0.1 kJ", 1);
        check("module.draconicevolution.energy_link.operation.value", "Min: %s, Max: %s OP/t", "Min: 2, Max: 8 kW", 1, 4);
        check("gui.complicated_bees.energy_cell", "%skFE / %skFE", "250 kJ / 800 kJ", "2.5", 8);
        check("pack.someone.player", "%s FE", "1200 FE", 1200);
        check("gui.celestech.energy", "%s FE", "? FE", "?");
        var shaft = new LangBuilder("create").text("256").space().translate("generic.unit.stress").component().getString();
        if (!"2.56 kW".equals(shaft)) throw new AssertionError("Shaft power " + shaft);
        System.out.println("Verified component display, copies, input preservation and Create's language builder");
    }

    public static void main(String[] args) throws Exception {
        if (args[0].equals("weave")) weave();
        else display();
    }
}
