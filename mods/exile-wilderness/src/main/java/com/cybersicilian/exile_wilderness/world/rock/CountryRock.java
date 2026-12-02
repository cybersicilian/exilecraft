package com.cybersicilian.exile_wilderness.world.rock;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.world.rings.RingCells;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Which rock each region stands on (#1775): one per ecoregion, the clumps the biomes already share
 * ({@link RingCells#ecoregionOf}), drawn by weight from the ring data's {@code country_rock}. A rock whose mod isn't
 * loaded keeps its weight and leaves its regions plain stone, so the others never move. Pure on the seed and the list.
 */
public final class CountryRock {
    /** No country rock: every region is plain stone. */
    public static final CountryRock NONE = new CountryRock(List.of(), Integer.MAX_VALUE, Integer.MAX_VALUE);
    private static final int SALT = 0x524F;

    /** One rock: its id, its draw weight, and its block (plain stone when the id isn't registered). */
    public record Rock(ResourceLocation id, int weight, BlockState state) {
        boolean plain() {
            return state.is(Blocks.STONE);
        }
    }

    private final List<Rock> rocks;
    private final int total;
    private final int floor;
    private final int since;

    CountryRock(List<Rock> rocks, int floor, int since) {
        this.rocks = List.copyOf(rocks);
        this.total = rocks.stream().mapToInt(Rock::weight).sum();
        this.floor = floor;
        this.since = since;
    }

    /** Reads {@code {"floor": 32, "since": 2, "rocks": {"minecraft:granite": 3, ...}}}. */
    public static CountryRock parse(JsonObject json) {
        List<Rock> out = new ArrayList<>();
        for (var e : json.getAsJsonObject("rocks").entrySet()) {
            ResourceLocation id = ResourceLocation.parse(e.getKey());
            JsonElement weight = e.getValue();
            Block block = BuiltInRegistries.BLOCK.getOptional(id).orElse(Blocks.STONE);
            if (block == Blocks.STONE && !id.equals(BuiltInRegistries.BLOCK.getKey(Blocks.STONE))) {
                ExileWilderness.LOGGER.info("Country rock: {} isn't loaded; its regions keep plain stone.", id);
            }
            out.add(new Rock(id, weight.getAsInt(), block.defaultBlockState()));
        }
        return new CountryRock(out, json.get("floor").getAsInt(), json.get("since").getAsInt());
    }

    public boolean on() {
        return total > 0;
    }

    /** Every rock, in the order it is drawn. */
    public List<Rock> rocks() {
        return rocks;
    }

    /** The height the rock lies down to; the stone and deepslate under it stay. */
    public int floor() {
        return floor;
    }

    /** The world update that brought it: a chunk stamped older is old land (the feature feathers the seam). */
    public int since() {
        return since;
    }

    /** The rock of the region a cell belongs to. */
    public Rock of(RingCells cells, long cell) {
        return rocks.get(index(cells.ecoPick(cell, total, SALT)));
    }

    private int index(int draw) {
        int i = 0;
        while (draw >= rocks.get(i).weight()) {
            draw -= rocks.get(i++).weight();
        }
        return i;
    }
}
