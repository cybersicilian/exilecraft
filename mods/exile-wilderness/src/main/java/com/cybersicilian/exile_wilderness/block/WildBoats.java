package com.cybersicilian.exile_wilderness.block;

import java.util.function.Supplier;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.neoforged.fml.common.asm.enumextension.EnumProxy;

/**
 * A Boat.Type per {@link WoodSet}, added by META-INF/enumextensions.json (one entry per field here, written by
 * tools/wood/gen_woods.py). The vanilla boat and chest boat entities, renderers and model layers then cover them; their
 * textures are textures/entity/(chest_)boat/<wood>.png.
 */
public final class WildBoats {
    public static final EnumProxy<Boat.Type> REDWOOD = boat("redwood", () -> WildBlocks.REDWOOD);
    public static final EnumProxy<Boat.Type> PEAR = boat("pear", () -> WildBlocks.PEAR);
    public static final EnumProxy<Boat.Type> PEACH = boat("peach", () -> WildBlocks.PEACH);
    public static final EnumProxy<Boat.Type> HAWTHORN = boat("hawthorn", () -> WildBlocks.HAWTHORN);
    public static final EnumProxy<Boat.Type> LYCHEE = boat("lychee", () -> WildBlocks.LYCHEE);
    public static final EnumProxy<Boat.Type> MANGO = boat("mango", () -> WildBlocks.MANGO);
    public static final EnumProxy<Boat.Type> MANGOSTEEN = boat("mangosteen", () -> WildBlocks.MANGOSTEEN);
    public static final EnumProxy<Boat.Type> DURIAN = boat("durian", () -> WildBlocks.DURIAN);
    public static final EnumProxy<Boat.Type> BAYBERRY = boat("bayberry", () -> WildBlocks.BAYBERRY);
    public static final EnumProxy<Boat.Type> FIG = boat("fig", () -> WildBlocks.FIG);
    public static final EnumProxy<Boat.Type> OLIVE = boat("olive", () -> WildBlocks.OLIVE);   // HC2's woods (#2521)
    public static final EnumProxy<Boat.Type> PAWPAW = boat("pawpaw", () -> WildBlocks.PAWPAW);
    public static final EnumProxy<Boat.Type> GUAVA = boat("guava", () -> WildBlocks.GUAVA);
    public static final EnumProxy<Boat.Type> STARFRUIT = boat("starfruit", () -> WildBlocks.STARFRUIT);
    public static final EnumProxy<Boat.Type> WINDSPAR = boat("windspar", () -> WildBlocks.WINDSPAR);   // the Welkin (#3393)

    private static EnumProxy<Boat.Type> boat(String name, Supplier<WoodSet> wood) {
        return new EnumProxy<>(Boat.Type.class,
                (Supplier<Block>) () -> wood.get().planks.get(),
                "exile_wilderness:" + name,
                (Supplier<Item>) () -> wood.get().boat.get(),
                (Supplier<Item>) () -> wood.get().chestBoat.get(),
                (Supplier<Item>) () -> Items.STICK,
                false);
    }

    private WildBoats() {
    }
}
