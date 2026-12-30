package com.cybersicilian.exile_core.lumber;

import com.cybersicilian.exile.rules.FurnitureSpec;
import com.cybersicilian.exile_core.data.FurnitureTable;
import com.cybersicilian.exile_core.paint.Paint;
import com.cybersicilian.exile_core.paint.Paints;
import com.cybersicilian.exile_core.skills.LoggingPerks;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/** A cut belongs to the material, even after a trade. The chunk's existing finish follows moving furniture. */
public final class Joinery {
    private Joinery() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener((PlayerInteractEvent.RightClickBlock e) -> {
            if (e.getUseBlock() == TriState.DEFAULT && e.getItemStack().is(Sawing.SAWS)
                    && e.getEntity().isSecondaryUseActive() && e.getLevel().getBlockState(e.getPos()).is(LumberRegistry.SAWHORSE.get()))
                e.setUseBlock(TriState.TRUE);
        });
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, (BlockEvent.EntityPlaceEvent e) -> {
            if (!(e.getLevel() instanceof ServerLevel level) || !(e.getEntity() instanceof net.minecraft.world.entity.player.Player p)) return;
            for (var stack : p.getHandSlots()) {
                if (!(stack.getItem() instanceof BlockItem item) || item.getBlock() != e.getPlacedBlock().getBlock()) continue;
                if (!stack.has(DataComponents.CUSTOM_DATA)) continue;
                int finish = Paints.get(level, e.getPos());
                if (LoggingPerks.isFineGrain(stack)) finish |= Paint.FINE;
                if (LoggingPerks.isQuarterSawn(stack)) finish = Paint.recolour(finish | Paint.QUARTER, Paint.colour(0xFFD599));
                if (LoggingPerks.isCurvedBeam(stack)) finish = Paint.seal(finish);
                if (finish != Paint.NONE) Paints.set(level, e.getPos(), finish);
                break;
            }
        });
        NeoForge.EVENT_BUS.addListener((PlayerInteractEvent.EntityInteract e) -> {
            if (!(e.getTarget() instanceof Boat boat) || !e.getEntity().isSecondaryUseActive()
                    || boat.getDamage() <= 0 || e.getEntity().isSpectator()) return;
            var held = e.getItemStack();
            boolean rib = LoggingPerks.isCurvedBeam(held);
            if (!rib && !coating(held)) return;
            if (!e.getLevel().isClientSide) {
                boat.setDamage(Math.max(0, boat.getDamage() - (rib ? 30 : 15)));
                held.consume(1, e.getEntity());
                boat.playSound(net.minecraft.sounds.SoundEvents.WOOD_PLACE, 1, .85f);
            }
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.sidedSuccess(e.getLevel().isClientSide));
        });
    }

    public static boolean coating(ItemStack stack) {
        return stack.is(LumberRegistry.WOOD_TAR.get()) || LoggingPerks.isPitch(stack);
    }

    public static void finish(ItemStack out, List<ItemStack> consumed) {
        if (!(out.getItem() instanceof BlockItem item) || out.is(ItemTags.PLANKS)) return;
        boolean fine = false, quarter = false;
        for (var input : consumed) {
            if (!input.has(DataComponents.CUSTOM_DATA)) continue;
            fine |= LoggingPerks.isFineGrain(input);
            quarter |= LoggingPerks.isQuarterSawn(input);
        }
        if ((!fine && !quarter) || FurnitureTable.INSTANCE.forBlock(item.getBlock().defaultBlockState()) == null) return;
        if (fine) stamp(out, LoggingPerks.FINE_GRAIN_KEY, "exile_core.logging.fine_grain");
        if (quarter) stamp(out, LoggingPerks.QUARTER_SAWN_KEY, "exile_core.logging.quarter_sawn");
    }

    private static void stamp(ItemStack stack, String key, String line) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putBoolean(key, true));
        var lore = stack.getOrDefault(DataComponents.LORE, ItemLore.EMPTY);
        if (lore.lines().size() < 256) stack.set(DataComponents.LORE, lore.withLineAdded(Component.translatable(line)));
    }

    public static FurnitureSpec grade(Level level, BlockPos pos, FurnitureSpec base) {
        int paint = Paints.get(level, pos);
        boolean fine = (paint & Paint.FINE) != 0, quarter = (paint & Paint.QUARTER) != 0;
        if (!fine && !quarter) return base;
        return new FurnitureSpec(quarter ? base.id() + "_quarter_sawn" : base.id(), base.category(),
                base.value() + (fine ? 1 : 0), base.roomHint(), base.act());
    }
}
