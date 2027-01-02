package com.cybersicilian.exile_core.food;

import com.cybersicilian.exile_core.skills.Teaching;
import org.jetbrains.annotations.Nullable;
import net.minecraft.core.registries.BuiltInRegistries;
import com.cybersicilian.exile_core.character.Characters;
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
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.core.BlockPos;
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

    /**
     * Vessels used by hand in the world instead of through their menus (docs/kitchen-by-hand.md, the vessel rule): what
     * they hold floats over them ({@code VesselRenderer}) and, on the fire, an empty hand stirs them (#1097).
     */
    public static final TagKey<Block> IN_WORLD =
            TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "kitchen/in_world_vessels"));
    private static final TagKey<Block> HEAT = fd("heat_sources"), CONDUCTS = fd("heat_conductors");

    /**
     * True when an empty hand on {@code pos} stirs it: an in-world vessel with heat under it, read as Farmer's Delight
     * reads it (a lit heat source below, or one under a heat conductor).
     */
    public static boolean stirs(Level level, BlockPos pos) {
        if (!level.getBlockState(pos).is(IN_WORLD)) return false;
        BlockState below = level.getBlockState(pos.below());
        if (below.is(CONDUCTS)) below = level.getBlockState(pos.below(2));
        return below.is(HEAT) && below.getOptionalValue(BlockStateProperties.LIT).orElse(true);
    }

    private static TagKey<Block> fd(String path) {
        return TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("farmersdelight", path));
    }

    @SubscribeEvent
    public void onUse(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player instanceof FakePlayer) return;
        if (!event.getLevel().getBlockState(event.getPos()).is(VESSELS)) return;
        BlockEntity be = event.getLevel().getBlockEntity(event.getPos());
        UUID cook = Characters.id(player);
        if (be == null || cook.equals(be.getData(ExileFood.VESSEL_COOK))) return;
        be.setData(ExileFood.VESSEL_COOK, cook);
        be.setChanged();
    }

    /** A batch finished in {@code vessel}: {@code result} (a copy is stamped) trains its brewer's Cooking. */
    public static void batchDone(BlockEntity vessel, ItemStack result) { batchDone(vessel, result, null); }

    /** As {@link #batchDone(BlockEntity, ItemStack)}, and also credits the brewer with niche {@code act} (Fermentation). */
    public static void batchDone(BlockEntity vessel, ItemStack result, @Nullable ResourceLocation act) {
        if (!(vessel.getLevel() instanceof ServerLevel level) || result.isEmpty()) return;
        ServerPlayer cook = brewer(vessel, level);
        if (cook == null) return;
        if (act != null) NicheActs.credit(cook, act, BuiltInRegistries.ITEM.getKey(result.getItem()), 0);
        Cooking.dishCooked(cook, result.copy(), level, null);
        Teaching.finish(cook);
    }

    /** The player cooking at {@code vessel} (the last who used it), when awake and online; null otherwise. */
    @Nullable
    public static ServerPlayer cookOf(BlockEntity vessel) {
        return vessel.getLevel() instanceof ServerLevel level ? brewer(vessel, level) : null;
    }

    @Nullable
    private static ServerPlayer brewer(BlockEntity vessel, ServerLevel level) {
        UUID id = vessel.getData(ExileFood.VESSEL_COOK);
        return Util.NIL_UUID.equals(id) ? null : Characters.awake(level.getServer(), id);   // a sleeper brews nothing
    }

    Vessels() {}
}
