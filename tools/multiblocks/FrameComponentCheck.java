package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.multiblock.BlockInfo;
import com.cybersicilian.exile.rules.multiblock.BlockMatcher;
import com.cybersicilian.exile.rules.multiblock.plan.BlockPlan;
import com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeStats;
import com.cybersicilian.exile_core.multiblock.MultiblockDefinition;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;

/** Offline check of the server palette, matcher, empty-inventory plan and tuning math. */
public final class FrameComponentCheck {
    private static void require(boolean pass, Object message) {
        if (!pass) throw new AssertionError(message);
    }

    private static JsonObject read(Path source) throws Exception {
        return JsonParser.parseString(Files.readString(source)).getAsJsonObject();
    }

    private static void verifyMaterials(JsonObject keys) {
        for (var entry : keys.entrySet()) {
            var choices = BlockChoices.parse(entry.getValue());
            require(!choices.accepts(null), "unloaded block");
            require(!choices.accepts(ResourceLocation.parse("test:unrelated")), entry);
            require(!decorative(choices.options().getFirst().getPath()), entry);
            for (var id : choices.options()) require(choices.accepts(id), id);
        }
    }

    private static void checkDefaults(JsonObject frame) {
        for (var entry : frame.getAsJsonObject("keys").entrySet()) {
            var value = entry.getValue();
            var first = value.isJsonArray() ? value.getAsJsonArray().get(0) : value;
            String id = first.getAsString();
            boolean carvedHeart = id.equals("minecraft:chiseled_stone_bricks")
                    && entry.getKey().equals(frame.get("controller").getAsString())
                    && frame.getAsJsonObject("keys").has("A")
                    && frame.getAsJsonObject("keys").get("A").isJsonPrimitive()
                    && frame.getAsJsonObject("keys").get("A").getAsString().equals("exile_core:heartblood_altar");
            boolean masonry = carvedHeart || id.equals("tfmg:fireproof_bricks") || id.equals("tconstruct:seared_bricks")
                    || (id.equals("minecraft:stone_bricks") && frame.has("properties")
                        && frame.getAsJsonObject("properties").has("fortification"));
            require(masonry || !decorative(id), entry);
        }
    }

    private static boolean decorative(String path) {
        return path.endsWith("_bricks") || path.endsWith("_tiles") || path.endsWith("bloodstone_brick");
    }

    public static void main(String[] args) throws Exception {
        Path root = Path.of(args[0]).getParent();
        var rows = read(Path.of(args[0]));
        int extensions = 0;
        for (var yard : read(root.resolve("service_yards/structures.json")).entrySet()) {
            verifyMaterials(yard.getValue().getAsJsonObject().getAsJsonObject("keys"));
            extensions++;
        }
        try (var entries = Files.list(root.resolve("bays"))) {
            for (var file : entries.filter(p -> p.toString().endsWith(".json")).toList()) {
                for (var bay : read(file).entrySet()) {
                    verifyMaterials(bay.getValue().getAsJsonObject().getAsJsonObject("keys"));
                    extensions++;
                }
            }
        }
        require(extensions > 0, "no extension materials");
        System.out.println(extensions + " extensions accept old and new stock");
        int seen = 0, exact = 0, required = 0;
        for (int i = 1; i < args.length; i++) {
            Path path = Path.of(args[i]);
            Path folder = path.getParent();
            while (!folder.getFileName().toString().equals("multiblocks")) folder = folder.getParent();
            var id = ResourceLocation.fromNamespaceAndPath(folder.getParent().getParent().getFileName().toString(),
                    folder.relativize(path).toString().replace('\\', '/').replace(".json", ""));
            var base = read(path);
            var row = FrameComponentTable.profile(rows, id, base);
            if (row == null) {
                checkDefaults(base);
                continue;
            }
            if (rows.has(id.toString())) exact++;
            var custom = base.deepCopy();
            String key = row.getAsJsonObject("slots").keySet().iterator().next();
            custom.getAsJsonObject("keys").addProperty(key, "other:material");
            var before = custom.deepCopy();
            require(!FrameComponentTable.apply(custom, row) && before.equals(custom), id);
            require(FrameComponentTable.apply(base, row), id);
            checkDefaults(base);
            var pattern = MultiblockDefinition.parse(id, base).pattern();
            var plan = BlockPlan.of(pattern, Optional.empty(), k -> List.of(), s -> true, s -> 0);
            for (var slot : row.getAsJsonObject("slots").entrySet()) {
                char letter = slot.getKey().charAt(0);
                var options = pattern.keys().get(letter);
                if (options.size() != 2 || !options.getLast().value().startsWith("exile_core:tuned_")) continue;
                for (var option : options)
                    require(BlockMatcher.anyMatches(options, BlockInfo.of(option.value())), option);
                require(!BlockMatcher.anyMatches(options, BlockInfo.of("minecraft:stone")), id);
                long count = plan.cells().stream().filter(c -> c.key() == letter
                        && c.block().equals(options.getFirst().value())).count();
                require(count > 0, id);
                for (int turn = 0; turn < 4; turn++)
                    require(pattern.cells(turn).stream().filter(c -> c.key() == letter).count() == count, id);
                required += (int)count;
            }
            seen++;
        }
        require(exact == rows.keySet().stream().filter(k -> !k.endsWith("/")).count() && required > 0, seen);
        var base = UpgradeStats.NONE;
        require(FrameComponentTable.tune(base, FrameComponent.Function.SPEED, .25).ticks(100) == 80, "speed");
        require(FrameComponentTable.tune(base, FrameComponent.Function.CAPACITY, .125).scaled(80) == 90, "capacity");
        require(FrameComponentTable.tune(base, FrameComponent.Function.EFFICIENCY, .25).fuel() == .8, "fuel");
        var fitted = new UpgradeStats(.5, 1.5, 2, 2, .25, 3);
        var adjusted = FrameComponentTable.tune(fitted, FrameComponent.Function.EFFICIENCY, .25);
        require(adjusted.equals(new UpgradeStats(.5, 1.25, 2, 2, .25, 3)), "external effects");
        System.out.printf("%d palettes, %d required positions, four turns and three stat paths passed%n", seen, required);
    }
}
