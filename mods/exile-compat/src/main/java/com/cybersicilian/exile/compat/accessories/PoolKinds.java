package com.cybersicilian.exile.compat.accessories;

import com.cybersicilian.exile.rules.Accessories;
import com.cybersicilian.exile_core.accessory.AccessoryPool;
import io.wispforest.accessories.api.AccessoriesAPI;
import io.wispforest.accessories.api.slot.SlotType;
import io.wispforest.accessories.data.SlotTypeLoader;
import io.wispforest.accessories.menu.ArmorSlotTypes;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.fml.util.thread.EffectiveSide;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

/**
 * The pool's second source (Ian, 2026-11-30: the generic slots take "any non wing, non ammo, non-shield"): an item fits
 * the pool when Accessories says it is made for any slot kind the pool takes ({@link Accessories#otherKind}), by
 * whatever rule that kind's mod gave. That covers what no Curios tag names: the Aether's gloves, pendants, rings, capes
 * and shield of repulsion (its own unique slots, cut from the player by {@link PlayerSlots}), and items tagged only for
 * Accessories' own kinds (Artifacts, Let's Do, Simple Hats). The kinds themselves are asked, so a later mod's join too.
 */
public final class PoolKinds {
    /** Set while asking, so the pool's own rule, reached through another kind's, answers no rather than recursing. */
    private static final ThreadLocal<Boolean> ASKING = ThreadLocal.withInitial(() -> false);

    private PoolKinds() {}

    public static void install() {
        AccessoryPool.provideMore(PoolKinds::madeForOther);
    }

    static boolean madeForOther(ItemStack stack) {
        if (stack.isEmpty() || ASKING.get()) return false;
        boolean client = EffectiveSide.get().isClient();
        Level level = client ? ClientLevel.get() : serverLevel();
        ASKING.set(true);
        try {
            for (SlotType slot : SlotTypeLoader.INSTANCE.getSlotTypes(client).values()) {
                // The loader also exposes vanilla equipment. Its boot and chest predicates accept armour and wings.
                String name = slot.name();
                if (ArmorSlotTypes.isArmorType(name) || name.equals(ArmorSlotTypes.animalBody().slotName())) continue;
                if (Accessories.otherKind(name) && fits(slot, level, stack)) return true;
            }
            return false;
        } finally {
            ASKING.set(false);
        }
    }

    /** A kind's rule; one that needs a world we don't have, or fails, counts as no. */
    private static boolean fits(SlotType slot, @Nullable Level level, ItemStack stack) {
        try {
            return AccessoriesAPI.getPredicateResults(slot.validators(), level, slot, 0, stack);
        } catch (RuntimeException e) {
            return false;
        }
    }

    @Nullable
    private static Level serverLevel() {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        return server == null ? null : server.overworld();
    }

    /** Loaded only on the client's side of the game. */
    private static final class ClientLevel {
        @Nullable
        static Level get() {
            return Minecraft.getInstance().level;
        }
    }
}
