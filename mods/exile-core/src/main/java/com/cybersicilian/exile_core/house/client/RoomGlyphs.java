package com.cybersicilian.exile_core.house.client;

import com.cybersicilian.exile_core.ExileCore;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;

/**
 * The room card's icons. A fact names an item ({@code RoomCard.Fact#icon}); a drawn 16 px glyph at
 * {@code assets/exile_core/textures/gui/room_glyph/<item namespace>/<item path>.png} stands in its place when there is
 * one (docs/sprite-style.md), else the item itself is drawn. So the sprite pass only drops PNGs in, keyed by the stand-in
 * item each fact already names ({@code minecraft/light_blue_dye.png} for cool), and no fact source changes.
 */
final class RoomGlyphs {
    private static final Map<ResourceLocation, Optional<ResourceLocation>> GLYPHS = new HashMap<>();
    private static final Map<ResourceLocation, ItemStack> ITEMS = new HashMap<>();
    private static final Map<String, Optional<ResourceLocation>> EMBLEMS = new HashMap<>();

    /**
     * Each room type's emblem until the sprite pass draws {@code textures/gui/room_emblem/<type>.png}: the item it is
     * drawn as. A type missing here, and the untyped room, draws an empty slot.
     */
    private static final Map<String, String> EMBLEM_ITEMS = Map.ofEntries(
            Map.entry("bedroom", "red_bed"), Map.entry("kitchen", "smoker"), Map.entry("tavern", "honey_bottle"),
            Map.entry("workshop", "crafting_table"), Map.entry("farmhouse", "composter"), Map.entry("storehouse", "barrel"),
            Map.entry("shop", "gold_nugget"), Map.entry("study", "lectern"), Map.entry("shrine", "candle"),
            Map.entry("clinic", "golden_apple"), Map.entry("guardhouse", "iron_sword"), Map.entry("town_hall", "bell"),
            Map.entry("grave", "skeleton_skull"), Map.entry("tomb", "skeleton_skull"), Map.entry("command_post", "spyglass"),
            Map.entry("market_hall", "emerald"), Map.entry("museum", "item_frame"), Map.entry("cell", "iron_bars"),
            Map.entry("smithy", "anvil"), Map.entry("joinery", "iron_axe"), Map.entry("apothecary", "brewing_stand"),
            Map.entry("laboratory", "glass_bottle"), Map.entry("weaving_room", "white_wool"), Map.entry("greenhouse", "wheat"),
            Map.entry("clean_room", "iron_trapdoor"), Map.entry("apiary", "honeycomb"), Map.entry("cold_store", "packed_ice"),
            Map.entry("dining_room", "bowl"), Map.entry("library", "bookshelf"), Map.entry("bathroom", "water_bucket"),
            Map.entry("stable", "saddle"), Map.entry("mine", "iron_pickaxe"));

    private RoomGlyphs() {}

    /** Forgets what it looked up when resource packs reload, so a new glyph shows without a restart. */
    static void init(IEventBus modBus) {
        modBus.addListener((RegisterClientReloadListenersEvent e) -> e.registerReloadListener(
                (ResourceManagerReloadListener) rm -> {
                    GLYPHS.clear();
                    EMBLEMS.clear();
                })));
    }

    /** Draws a room type's emblem {@code size} wide: its drawn emblem, else its stand-in item. False when it has neither. */
    static boolean emblem(GuiGraphics g, String type, int x, int y, int size) {
        Optional<ResourceLocation> drawn = EMBLEMS.computeIfAbsent(type, t -> {
            ResourceLocation tex = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "textures/gui/room_emblem/" + t + ".png");
            return Minecraft.getInstance().getResourceManager().getResource(tex).map(r -> tex);
        });
        if (drawn.isPresent()) {
            g.blit(drawn.get(), x, y, size, size, 0, 0, 16, 16, 16, 16);
            return true;
        }
        String item = EMBLEM_ITEMS.get(type);
        if (item == null) return false;
        draw(g, ResourceLocation.withDefaultNamespace(item), x, y, size);
        return true;
    }

    /** Draws {@code id}'s glyph or item {@code size} wide at {@code x, y}; nothing for an unknown item without a glyph. */
    static void draw(GuiGraphics g, ResourceLocation id, int x, int y, int size) {
        Optional<ResourceLocation> glyph = GLYPHS.computeIfAbsent(id, RoomGlyphs::find);
        if (glyph.isPresent()) {
            g.blit(glyph.get(), x, y, size, size, 0, 0, 16, 16, 16, 16);
            return;
        }
        ItemStack stack = ITEMS.computeIfAbsent(id, i -> new ItemStack(BuiltInRegistries.ITEM.get(i)));
        if (stack.isEmpty()) return;
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(size / 16f, size / 16f, 1f);
        g.renderItem(stack, 0, 0);
        g.pose().popPose();
    }

    private static Optional<ResourceLocation> find(ResourceLocation item) {
        ResourceLocation tex = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID,
                "textures/gui/room_glyph/" + item.getNamespace() + "/" + item.getPath() + ".png");
        return Minecraft.getInstance().getResourceManager().getResource(tex).map(r -> tex);
    }
}
