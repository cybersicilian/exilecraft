package com.cybersicilian.exile_core.crafting;

import com.cybersicilian.exile.rules.spellcraft.School;
import com.cybersicilian.exile_core.crafting.HeartbloodMessages.Action;
import com.cybersicilian.exile_core.crafting.HeartbloodMessages.Spell;
import com.cybersicilian.exile_core.multiblock.MultiblockDefinition;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Immutable rules cached by reload identity. The server reads complete horizontal courses, never a block count alone. */
record HeartbloodLayout(Focus storm, Focus feather, List<Item> sacrifices, List<Layer> layers) {
    private static MultiblockDefinition source;
    private static HeartbloodLayout current;

    record Focus(School school, RitualRules.Pattern<Item> pattern) {
        Spell spell(int tier) {
            var power = pattern.power(tier);
            return new Spell(school, pattern.wells(), power.seconds(), power.radius(), power.resonance(), power.ticks());
        }
    }

    record Layer(Block field, Block corners) {
        int placed(Level level, BlockPos altar, int radius) {
            int count = 0;
            for (int x=-radius; x<=radius; x++) for (int z=-radius; z<=radius; z++) {
                BlockPos pos = altar.offset(x, -radius, z);
                Block need = RitualRules.corner(x, z, radius) ? corners : field;
                if (level.hasChunkAt(pos) && level.getBlockState(pos).is(need)) count++;
            }
            return count;
        }
    }

    record Courses(int pots, int lower, int bottom) {
        int tier() { return RitualRules.tier(lower, bottom); }
    }

    Courses survey(Level level, BlockPos altar, boolean formed) {
        int pots = 0;
        for (int i=0; i<4; i++) {
            BlockPos pos = altar.offset((i%2)*2-1, 0, (i/2)*2-1);
            if (formed || level.hasChunkAt(pos) && level.getBlockState(pos).is(Blocks.FLOWER_POT)) pots++;
        }
        return new Courses(pots, layers.get(0).placed(level, altar, 2), layers.get(1).placed(level, altar, 3));
    }

    Action identify(BlockEntity block) {
        if (!(block instanceof CraftingStumpBlockEntity tray) || tray.kind() != StationKind.HEARTBLOOD_ALTAR
                || !tray.result().isEmpty()) return Action.NONE;
        var items = new ArrayList<Item>(6);
        for (int i=0; i<6; i++) {
            var stack = tray.item(i/3, i%3);
            if (stack.getCount() != 1) return Action.NONE;
            items.add(stack.getItem());
        }
        if (storm.pattern.matches(items)) return Action.STORM_SIGHT;
        if (feather.pattern.matches(items)) return Action.FEATHERFALL;
        return Action.NONE;
    }

    static HeartbloodLayout rules() {
        var def = MultiblockTable.INSTANCE.get(HeartbloodCircle.ID).orElse(null);
        if (def == source) return current;
        source = def;
        current = null;
        if (def == null) return null;
        try {
            var sacrifices = new ArrayList<Item>();
            for (var e : def.properties().getAsJsonArray("sacrifices")) sacrifices.add(item(e.getAsString()));
            var layers = new ArrayList<Layer>();
            for (var e : def.properties().getAsJsonArray("foundations")) {
                var o = e.getAsJsonObject();
                layers.add(new Layer(block(o, "field"), block(o, "corners")));
            }
            var a = focus(def, "storm_sight");
            var b = focus(def, "featherfall");
            if (layers.size()!=2 || sacrifices.isEmpty() || a.pattern.wells().equals(b.pattern.wells())
                    || a.spell(1).radius() == 0) throw new IllegalArgumentException("Invalid circle");
            current = new HeartbloodLayout(a, b, List.copyOf(sacrifices), List.copyOf(layers));
        } catch (RuntimeException bad) {
            com.cybersicilian.exile_core.ExileCore.LOGGER.error("Invalid Heartblood definition", bad);
        }
        return current;
    }

    private static Item item(String id) {
        Item it = BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(id)).orElseThrow();
        if (it == net.minecraft.world.item.Items.AIR) throw new IllegalArgumentException(id);
        return it;
    }

    private static Block block(JsonObject layer, String key) {
        Block b = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(layer.get(key).getAsString())).orElseThrow();
        if (b == Blocks.AIR) throw new IllegalArgumentException(key);
        return b;
    }

    private static Focus focus(MultiblockDefinition def, String name) {
        var o = def.section("rites").getAsJsonObject(name);
        var keys = def.section("focus");
        var wells = new ArrayList<Item>();
        for (var row : o.getAsJsonArray("pattern")) {
            var line = row.getAsString();
            if (line.length() != 3) throw new IllegalArgumentException(name);
            for (char c : line.toCharArray()) wells.add(item(keys.get(String.valueOf(c)).getAsString()));
        }
        var base = new RitualRules.Power(o.get("seconds").getAsInt(), o.get("radius").getAsInt(),
                o.get("resonance").getAsInt(), o.get("ticks").getAsInt());
        var pattern = new RitualRules.Pattern<>(wells, base, o.get("extra_seconds").getAsInt(), o.get("extra_radius").getAsInt());
        pattern.power(3);
        return new Focus(School.byId(o.get("school").getAsString()).orElseThrow(), pattern);
    }
}
