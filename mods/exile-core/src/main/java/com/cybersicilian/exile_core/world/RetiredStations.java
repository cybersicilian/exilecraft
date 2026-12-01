package com.cybersicilian.exile_core.world;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.alchemy.AlchemyRegistry;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.pottery.PotteryRegistry;
import com.cybersicilian.exile_core.smelting.SmeltingRegistry;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Vanilla workstations the pack cuts but the world still places: village and ruin furnaces
 * (docs/progression/vanilla-rework.md s1-2) and the brewing stands of churches, igloos and End ships (brewing is
 * Exile Core alchemy). Placed ones stay as decor and job sites, but they never open (this), never work
 * ({@code mixin.RetiredFurnaceMixin}, {@code mixin.RetiredBrewingStandMixin}, so a funnel can't feed one either), and
 * using one shows where the work went. A station is retired by its block tag, so another mod's variant joins by tag.
 */
public final class RetiredStations {
    /** Brewing stands that never brew again. */
    public static final TagKey<Block> BREWING = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "retired_brewing_stands"));

    /** A retired kind: its blocks, and the stations that do its work now (shown as a cue). */
    private record Retired(TagKey<Block> blocks, Supplier<List<ItemLike>> where) {}

    private static final List<Retired> ALL = List.of(
            new Retired(SmeltingRegistry.RETIRED,
                    () -> List.of(PotteryRegistry.KILN_HATCH.get(), SmeltingRegistry.BLAST_FURNACE.get())),
            new Retired(BREWING, () -> List.of(AlchemyRegistry.BENCH.get(), AlchemyRegistry.CAULDRON.get())));

    private RetiredStations() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(RetiredStations::onUse);
    }

    private static void onUse(PlayerInteractEvent.RightClickBlock e) {
        BlockState state = e.getLevel().getBlockState(e.getPos());
        Retired kind = kindOf(state);
        if (kind == null) return;
        if (e.getEntity().isShiftKeyDown() && !e.getItemStack().isEmpty()) return; // placing a block against it
        if (e.getEntity() instanceof ServerPlayer player) {
            Cue.want(player, e.getPos(), kind.where().get().toArray(ItemLike[]::new));
        }
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
    }

    private static Retired kindOf(BlockState state) {
        for (Retired r : ALL) if (state.is(r.blocks())) return r;
        return null;
    }

    /** Whether a station's block entity in this state may work (the mixins' question). */
    public static boolean retired(BlockState state) {
        return kindOf(state) != null;
    }
}
