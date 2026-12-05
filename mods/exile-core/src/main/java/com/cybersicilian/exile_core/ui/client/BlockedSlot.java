package com.cybersicilian.exile_core.ui.client;

import com.cybersicilian.exile_core.ExileCore;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.inventory.InventoryMenu;

/**
 * A slot you don't have yet, shown in its place and blocked out: the well filled level with the panel and a
 * dot left in it, so every slot you can grow into is visible and none reads as usable. One look for the inventory's pack
 * rows, its accessory places, your own grid's other cells, and locked rows in any screen. An armour place your body
 * takes nothing in is blocked the same way and struck out over its outline ({@link #strike}). The sprite is drawn by
 * {@code tools/gui/dusk_textures.py}.
 */
public final class BlockedSlot {
    public static final ResourceLocation SPRITE = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "inventory/blocked");

    private static final int STRIKE = 0xFFC8402E, STRIKE_SHADE = 0xFF4A1610;
    private static final Map<EquipmentSlot, ResourceLocation> OUTLINES = Map.of(
            EquipmentSlot.HEAD, InventoryMenu.EMPTY_ARMOR_SLOT_HELMET, EquipmentSlot.CHEST, InventoryMenu.EMPTY_ARMOR_SLOT_CHESTPLATE,
            EquipmentSlot.LEGS, InventoryMenu.EMPTY_ARMOR_SLOT_LEGGINGS, EquipmentSlot.FEET, InventoryMenu.EMPTY_ARMOR_SLOT_BOOTS);

    private BlockedSlot() {}

    /** Blocks out the slot whose item sits at x, y (its well is one pixel further out on each side). */
    public static void draw(GuiGraphics g, int x, int y) {
        g.blitSprite(SPRITE, x - 1, y - 1, 18, 18);
    }

    /** The hover text keys of armour places a species' body refuses (BareBody), each followed by its EquipmentSlot name. */
    public static final String BARE = "exile_core.inventory.bare.";

    /** Whether a blocked place's hover text is a body's refusal: never yours, unlike the places you grow into. */
    public static boolean bare(String why) { return why.startsWith(BARE); }

    /**
     * Strikes out the slot whose item sits at x, y: a red bar corner to corner over its outline, for a place your body
     * takes nothing in. Drawn over the slot's own picture.
     */
    public static void strike(GuiGraphics g, int x, int y) {
        g.pose().pushPose();
        g.pose().translate(0, 0, 200);
        for (int i = 1; i < 15; i++) {
            g.fill(x + i, y + 15 - i, x + i + 2, y + 16 - i, STRIKE);
            g.fill(x + i, y + 16 - i, x + i + 2, y + 17 - i, STRIKE_SHADE);
        }
        g.pose().popPose();
    }

    /** An armour place's outline (InventoryMenu's empty-slot pictures), struck out: what the creation sheet shows. */
    public static void struck(GuiGraphics g, int x, int y, EquipmentSlot slot) {
        g.blit(x, y, 0, 16, 16, Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(OUTLINES.get(slot)));
        strike(g, x, y);
    }

    /** Whether the point is over the slot whose item sits at x, y. */
    public static boolean over(int x, int y, double px, double py) {
        return px >= x - 1 && px < x + 17 && py >= y - 1 && py < y + 17;
    }
}
