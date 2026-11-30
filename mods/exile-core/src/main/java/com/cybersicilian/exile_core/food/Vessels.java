package com.cybersicilian.exile_core.food;

import org.jetbrains.annotations.Nullable;
import net.minecraft.core.registries.BuiltInRegistries;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.ExileCore;
import java.util.UUID;
import net.minecraft.Util;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Vessels that cook on their own once loaded: a keg ferments for days after its brewer walks away, a cooking pot simmers
 * its meal while the cook is busy elsewhere. The brewer is the
 * last player to use the vessel (load it, open it, tap it), kept on its block entity; when a batch finishes, a mod hook
 * calls {@link #batchDone} and the brewer, if online, is credited through {@link Cooking#dishCooked} as at any
 * kitchen. Which blocks count is the block tag {@code exile_core:kitchen/vessels}; the hooks live in mixins.
 */
public final class Vessels {
    public static final TagKey<Block> VESSELS =
            TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "kitchen/vessels"));

    @SubscribeEvent
    public void onUse(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player instanceof FakePlayer) return;
        if (!event.getLevel().getBlockState(event.getPos()).is(VESSELS)) return;
        BlockEntity be = event.getLevel().getBlockEntity(event.getPos());
        if (be == null || player.getUUID().equals(be.getData(ExileFood.VESSEL_COOK))) return;
        be.setData(ExileFood.VESSEL_COOK, player.getUUID());
        be.setChanged();
    }

    /** A batch finished in {@code vessel}: {@code result} (a copy is stamped) trains its brewer's Cooking. */
    public static void batchDone(BlockEntity vessel, ItemStack result) { batchDone(vessel, result, null); }

    /** As {@link #batchDone(BlockEntity, ItemStack)}, and also credits the brewer with niche {@code act} (Fermentation). */
    public static void batchDone(BlockEntity vessel, ItemStack result, @Nullable ResourceLocation act) {
        if (!(vessel.getLevel() instanceof ServerLevel level) || result.isEmpty()) return;
        UUID id = vessel.getData(ExileFood.VESSEL_COOK);
        ServerPlayer cook = Util.NIL_UUID.equals(id) ? null : level.getServer().getPlayerList().getPlayer(id);
        if (cook == null) return;
        if (act != null) NicheActs.credit(cook, act, BuiltInRegistries.ITEM.getKey(result.getItem()), 0);
        Cooking.dishCooked(cook, result.copy(), level, null);
    }

    Vessels() {}
}
