package com.cybersicilian.exile_core.body;

import com.cybersicilian.exile.rules.body.Herbalism.Herb;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** Use harvested items, never a seed, crop block or arbitrary flower tag. Optional plants need no class links. */
public final class HerbalPlants {
    private static final Map<ResourceLocation, Herb> INPUTS = new HashMap<>();
    private static final Map<Herb, ResourceLocation> PAGES = new EnumMap<>(Herb.class);
    private static final Map<String, Herb> IDS = new HashMap<>();
    static {
        for (Herb h : Herb.values()) {
            IDS.put(h.id, h);
            String[] ids = switch (h) {
                case YARROW, MEADOWSWEET, CHIME_LILY -> ids("exile_core:" + h.id);
                case RIBWORT, NETTLE -> ids("farm_and_charm:wild_" + h.id);
                case LAVENDER -> ids("herbalbrews:lavender_blossom", "herbalbrews:lavender", "bloomingnature:munstead");
                case HYSSOP -> ids("bloomingnature:hyssop");
                case GINGER, LEMONGRASS, GARLIC -> ids("ubesdelight:" + h.id);
                case MINT -> ids("culturaldelights:mint");
                case GOLDENROD -> ids("bloomingnature:golden_rod");
                case ALOE, ELDERBERRY -> ids("pamhc2crops:" + h.id + "item");
                case HIBISCUS -> ids("herbalbrews:hibiscus");
                case JUNIPER -> ids("pamhc2crops:juniperberryitem");
                case ROOIBOS -> ids("herbalbrews:rooibos_leaf");
                case SUNWORT, NIGHTLACE, RAINLEAF, FROSTSPINE, GRAVEBELL, CINDERBLOOM, STORMBLOOM, FLICKERROOT ->
                        ids("exile_core:" + h.id + "_bloom");
                case WEEPWORT, STARWORT -> ids("exile_wilderness:" + h.id);
                case SPIRIT_BLOOM, GHOST_FERN, MANDRAKE -> ids("hexalia:" + h.id);
                case WOLFSBANE -> ids("werewolves:wolfsbane");
                case SNOW_GENTIAN -> ids("alpinewhispers:snow_gentian");
                case FOXGLOVE -> ids("bloomingnature:foxglove_pink", "bloomingnature:foxglove_white");
                case HENBANE -> ids("goety:henbane", "goety:henbane_flower");
                case DEADLY_NIGHTSHADE -> ids("goety:deadly_nightshade", "goety:nightshade_blossom");
            };
            for (String id : ids) INPUTS.put(ResourceLocation.parse(id), h);
            PAGES.put(h, ResourceLocation.parse(switch (h) {
                case YARROW -> "minecraft:oxeye_daisy";
                case MEADOWSWEET -> "minecraft:lily_of_the_valley";
                default -> ids[0];
            }));
        }
    }

    private HerbalPlants() {}
    private static String[] ids(String... ids) { return ids; }
    static Herb byId(String id) { return IDS.get(id); }

    static Herb raw(ItemStack s) {
        return s.isEmpty() ? null : INPUTS.get(BuiltInRegistries.ITEM.getKey(s.getItem()));
    }

    static ItemStack specimen(Herb h) { return new ItemStack(BuiltInRegistries.ITEM.get(PAGES.get(h))); }

    public static Herb page(List<String> items) {
        for (String id : items) {
            if (id.equals("minecraft:oxeye_daisy")) return Herb.YARROW;
            if (id.equals("minecraft:lily_of_the_valley")) return Herb.MEADOWSWEET;
            Herb h = INPUTS.get(ResourceLocation.tryParse(id));
            if (h != null) return h;
        }
        return null;
    }
}
