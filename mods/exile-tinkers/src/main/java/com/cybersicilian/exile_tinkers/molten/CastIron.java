package com.cybersicilian.exile_tinkers.molten;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import slimeknights.tconstruct.library.tools.part.IMaterialItem;

/**
 * Remembers the first time a player takes cast iron off a Tinkers casting table or basin: an iron ingot, nugget or
 * block, or a part cast in iron, sitting in the casting's output slot when they reach for it. The town smith's
 * "Iron from your own smeltery?" line (docs/dialogue/act-01-tolling-ring.md, #3320) waits for it, since iron in hand
 * proves nothing (loot, trade, the bloomery and the anvil all make it) and neither does placing the casting table.
 *
 * <p>The mark is a boolean, {@link #KEY}, in the player's {@link Player#PERSISTED_NBT_TAG} compound so it survives
 * death; Exile Commons reads it by that name without depending on this mod.
 */
public final class CastIron {
    /** The flag's name in the player's persisted data. Exile Commons' {@code TownChatter} reads the same key. */
    public static final String KEY = "exile_cast_iron";

    private static final ResourceLocation TABLE = ResourceLocation.fromNamespaceAndPath("tconstruct", "casting_table");
    private static final ResourceLocation BASIN = ResourceLocation.fromNamespaceAndPath("tconstruct", "casting_basin");
    /** Tinkers' casting inventory: slot 0 holds the cast, slot 1 what was poured. */
    private static final int OUTPUT = 1;
    private static final String IRON_MATERIAL = "tconstruct:iron";
    private static final TagKey<Item> INGOTS = tag("ingots/iron");
    private static final TagKey<Item> NUGGETS = tag("nuggets/iron");
    private static final TagKey<Item> BLOCKS = tag("storage_blocks/iron");

    private CastIron() {}

    public static void register(IEventBus game) {
        game.addListener(CastIron::onRightClick);
    }

    private static void onRightClick(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer player) || has(player)) return;
        ResourceLocation block = BuiltInRegistries.BLOCK.getKey(e.getLevel().getBlockState(e.getPos()).getBlock());
        if (!TABLE.equals(block) && !BASIN.equals(block)) return;
        if (!(e.getLevel().getBlockEntity(e.getPos()) instanceof Container casting) || casting.getContainerSize() <= OUTPUT) return;
        if (isIron(casting.getItem(OUTPUT))) mark(player);
    }

    /** True for iron the smeltery pours: an ingot, nugget or block of iron, or a Tinkers part made of iron. */
    static boolean isIron(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (stack.is(INGOTS) || stack.is(NUGGETS) || stack.is(BLOCKS)) return true;
        return stack.getItem() instanceof IMaterialItem
                && IRON_MATERIAL.equals(IMaterialItem.getMaterialFromStack(stack).toString());
    }

    public static boolean has(Player player) {
        return player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getBoolean(KEY);
    }

    public static void mark(Player player) {
        CompoundTag root = player.getPersistentData();
        CompoundTag kept = root.getCompound(Player.PERSISTED_NBT_TAG);
        kept.putBoolean(KEY, true);
        root.put(Player.PERSISTED_NBT_TAG, kept);
    }

    private static TagKey<Item> tag(String path) {
        return TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", path));
    }
}
