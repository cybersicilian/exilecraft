package com.cybersicilian.exile_core.world;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.StonecutterMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * The mason table cuts stone (#2411): the vanilla stonecutter is cut, and Chipped's mason table hosts every
 * {@code minecraft:stonecutting} recipe. Its top is Chipped's carving surface, as before; its sides are the saw, and a
 * click there opens the stonecutting menu ({@code mixin.MasonTableStonecutterMixin} keeps it open at the table). A
 * result taken there pays Masonry as the stonecutter's did ({@code event.NicheMakes}). Tables join by block tag.
 */
public final class MasonTable {
    /** Blocks whose sides cut stone: Chipped's mason table. */
    public static final TagKey<Block> TABLES = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "mason_tables"));

    private MasonTable() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(MasonTable::onUse);
    }

    private static void onUse(PlayerInteractEvent.RightClickBlock e) {
        BlockState state = e.getLevel().getBlockState(e.getPos());
        if (!state.is(TABLES) || !e.getHitVec().getDirection().getAxis().isHorizontal()) return;
        if (e.getEntity().isShiftKeyDown() && !e.getItemStack().isEmpty()) return; // placing a block against it
        if (!e.getLevel().isClientSide()) open(e.getLevel(), e.getPos(), state, e.getEntity());
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.sidedSuccess(e.getLevel().isClientSide()));
    }

    private static void open(Level level, BlockPos pos, BlockState state, net.minecraft.world.entity.player.Player player) {
        Component title = Component.translatable(state.getBlock().getDescriptionId());
        player.openMenu(new SimpleMenuProvider((id, inv, p) -> new StonecutterMenu(id, inv, ContainerLevelAccess.create(level, pos)), title));
    }

    /** Whether a stonecutting menu may stay open at this block (the mixin's question). */
    public static boolean hosts(BlockState state) {
        return state.is(TABLES);
    }
}
