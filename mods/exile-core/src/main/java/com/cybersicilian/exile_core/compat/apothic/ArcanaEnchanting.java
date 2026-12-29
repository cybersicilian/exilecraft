package com.cybersicilian.exile_core.compat.apothic;

import com.cybersicilian.exile_core.crafting.CraftingRegistry;
import com.cybersicilian.exile_core.crafting.StationKind;
import dev.shadowsoffire.apothic_enchanting.table.ApothEnchantmentMenu;
import dev.shadowsoffire.apothic_enchanting.table.EnchantmentTableItemHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Enchanting at the Arcana bench (#2416; Ian's card, docs/progression/design-calls-upgrades.md: the vanilla enchanting
 * table is cut and the bench opens Apothic's screen). Use the bench with lapis in the main hand: the lapis is what enchanting
 * spends, and no bench recipe takes it, so the grid keeps every other click. Bookshelf power is gathered around the
 * bench, as around a table; Resonance pays and Enchanting trains through the menu as before
 * ({@code resonance_paid.json}, {@code EnchantActMixin}). The lapis slot is the bench's own (Apothic's item handler
 * attached to its block entity), so lapis left in it stays with the bench.
 */
public final class ArcanaEnchanting {
    private ArcanaEnchanting() {}

    public static void init(IEventBus game) {
        game.addListener(net.neoforged.bus.api.EventPriority.HIGHEST, ArcanaEnchanting::use);
    }

    /** Whether the block at {@code pos} is an Arcana bench (also read by the menu's stillValid mixin). */
    public static boolean isBench(Level level, BlockPos pos) {
        return level.getBlockState(pos).is(CraftingRegistry.STATIONS.get(StationKind.ARCANA_BENCH).get());
    }

    private static void use(PlayerInteractEvent.RightClickBlock e) {
        if (e.getHand() != net.minecraft.world.InteractionHand.MAIN_HAND
                || !e.getItemStack().is(Tags.Items.GEMS_LAPIS) || !isBench(e.getLevel(), e.getPos())) return;
        BlockEntity bench = e.getLevel().getBlockEntity(e.getPos());
        if (bench == null) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.sidedSuccess(e.getLevel().isClientSide));
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        BlockPos pos = e.getPos();
        EnchantmentTableItemHandler lapis = bench.getData(EnchantmentTableItemHandler.TYPE);
        p.openMenu(new SimpleMenuProvider((id, inv, who) -> new ApothEnchantmentMenu(id, inv,
                ContainerLevelAccess.create(e.getLevel(), pos), lapis, pos),
                Component.translatable("container.enchant")), pos);
    }
}
