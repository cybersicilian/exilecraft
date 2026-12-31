package com.cybersicilian.exile_core.crafting;

import com.cybersicilian.exile.rules.spellcraft.School;
import com.cybersicilian.exile_core.crafting.HeartbloodMessages.Action;
import com.cybersicilian.exile_core.crafting.HeartbloodMessages.Spell;
import com.cybersicilian.exile_core.multiblock.MultiblockDefinition;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.google.gson.JsonElement;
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
record HeartbloodLayout(List<Focus> rites, List<Item> sacrifices, List<Layer> layers) {
    private static MultiblockDefinition source;
    private static HeartbloodLayout current;

    record Focus(Action action, School school, RitualRules.Pattern<Item> pattern, int minimum, int blood,
                 Item offering, int count) {
        Focus {
            if (minimum < 1 || minimum > 5 || blood < Math.min(4, minimum) || blood > 4 || count < minimum-1
                    || count > offering.getDefaultMaxStackSize() || (offering == net.minecraft.world.item.Items.AIR) != (count == 0))
                throw new IllegalArgumentException("Invalid sacrifice for " + action);
        }
        Spell spell(int tier) { return spell(tier,0); }
        Spell spell(int tier, int links) { return spell(tier, links, 0); }
        Spell spell(int tier, int links, int reduction) {
            var power = pattern.power(Math.max(tier, minimum) - minimum + 1);
            int channel = RitualRules.channelTicks(power.ticks(),links);
            return new Spell(action, school, pattern.wells(), power.seconds(),
                    action.star() ? new RitualRules.Aura(Math.max(tier, minimum)).radius() : power.radius(), power.resonance(),
                    Math.max(10, (channel * (100 - reduction) + 50) / 100),
                    minimum, blood, offering, count);
        }
    }

    record Layer(Block field, Block corners) {
        Block material(int x, int z, int radius) {
            return RitualRules.corner(x,z,radius) ? corners : field;
        }

        int placed(Level level, BlockPos altar, int radius) {
            int count = 0;
            for (int x=-radius; x<=radius; x++) for (int z=-radius; z<=radius; z++) {
                BlockPos pos = altar.offset(x, -radius, z);
                Block need = material(x,z,radius);
                if (level.hasChunkAt(pos) && level.getBlockState(pos).is(need)) count++;
            }
            return count;
        }
    }

    record Courses(int pots, List<HeartbloodMessages.Course> rows) {
        int tier() { return RitualRules.tier(rows.stream().map(HeartbloodMessages.Course::placed).toList()); }
    }

    /** Background fittings need only the uninterrupted tier. Reserve partial counts for the book. */
    int tier(Level level, BlockPos altar) {
        int tier=1;
        for (Layer layer : layers) {
            if (layer.placed(level,altar,tier+1)!=RitualRules.area(tier+1)) break;
            tier++;
        }
        return tier;
    }

    Courses survey(Level level, BlockPos altar, boolean formed) {
        int pots = 0;
        for (int i=0; i<4; i++) {
            BlockPos pos = altar.offset((i%2)*2-1, 0, (i/2)*2-1);
            if (formed || level.hasChunkAt(pos) && level.getBlockState(pos).is(Blocks.FLOWER_POT)) pots++;
        }
        var rows = new ArrayList<HeartbloodMessages.Course>(layers.size());
        for (Layer layer : layers) rows.add(new HeartbloodMessages.Course(layer.placed(level, altar, rows.size()+2),
                layer.field().asItem(),layer.corners().asItem()));
        return new Courses(pots, List.copyOf(rows));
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
        for (Focus focus : rites) if (focus.pattern.matches(items)) return focus.action;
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
            var rites = HeartbloodMessages.RITES.stream().map(action -> focus(def,action)).toList();
            // The folio fits up to seven rows per course and six on the Star leaf.
            if (rites.stream().filter(r -> r.action().star()).count()!=6)
                throw new IllegalArgumentException("Expected six star rites");
            for (int tier=1; tier<=5; tier++) {
                int count=0;
                for (Focus rite : rites) if (!rite.action().star() && rite.minimum()==tier) count++;
                if (count<1 || count>7) throw new IllegalArgumentException("Course needs one to seven rites");
            }
            if (layers.size()!=4 || sacrifices.isEmpty() ||
                    rites.stream().map(r -> r.pattern.wells()).distinct().count() != rites.size())
                throw new IllegalArgumentException("Invalid foundations, sacrifices or duplicate rite");
            current = new HeartbloodLayout(rites, List.copyOf(sacrifices), List.copyOf(layers));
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

    // Resolve once, before matching or quoting a price. A missing integration can never
    // make a second, cheaper recipe available alongside the pack recipe.
    private static Item ingredient(JsonElement value) {
        if (value.isJsonPrimitive()) return item(value.getAsString());
        var choice = value.getAsJsonObject();
        var fallback = item(choice.get("fallback").getAsString());
        var id = ResourceLocation.parse(choice.get("item").getAsString());
        return BuiltInRegistries.ITEM.getOptional(id)
                .filter(it -> it != net.minecraft.world.item.Items.AIR).orElse(fallback);
    }

    private static Block block(JsonObject layer, String key) {
        Block b = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(layer.get(key).getAsString())).orElseThrow();
        if (b == Blocks.AIR) throw new IllegalArgumentException(key);
        return b;
    }

    private static Focus focus(MultiblockDefinition def, Action action) {
        String name = action.key();
        var o = def.section("rites").getAsJsonObject(name);
        var keys = def.section("focus");
        var wells = new ArrayList<Item>();
        for (var row : o.getAsJsonArray("pattern")) {
            var line = row.getAsString();
            if (line.length() != 3) throw new IllegalArgumentException(name);
            for (char c : line.toCharArray()) wells.add(ingredient(keys.get(String.valueOf(c))));
        }
        var base = new RitualRules.Power(o.get("seconds").getAsInt(), o.get("radius").getAsInt(),
                o.get("resonance").getAsInt(), o.get("ticks").getAsInt());
        var pattern = new RitualRules.Pattern<>(wells, base, o.get("extra_seconds").getAsInt(), o.get("extra_radius").getAsInt());
        boolean field = action == Action.STORM_SIGHT || action == Action.RIME_BIND || action == Action.HOLLOW_BELL || action.aid() || action.spawns();
        if (action.star() && (base.seconds()<=5 || pattern.extraSeconds()!=0 || pattern.extraRadius()!=0))
            throw new IllegalArgumentException("Star effects must outlast the five-second pulse and use the shared range");
        if (field != (base.radius()>0)) throw new IllegalArgumentException(name);
        var result = new Focus(action, School.byId(o.get("school").getAsString()).orElseThrow(), pattern,
                o.get("tier").getAsInt(), o.get("blood").getAsInt(),
                o.has("offering") ? ingredient(o.get("offering")) : net.minecraft.world.item.Items.AIR,
                o.has("count") ? o.get("count").getAsInt() : 0);
        result.spell(5);
        return result;
    }
}
