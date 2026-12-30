package com.cybersicilian.exile_core.skills;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import static com.cybersicilian.exile_core.skills.PerkAction.*;

/** A pot has four faces. One comes out of the original dig and the remaining faces share a single burial. */
public final class BuriedPots {
    private static final String KEY = "exile_pot", SITE = "exile_pot_site", DIM = "exile_pot_dimension";
    private BuriedPots() {}

    public static void excavate(ServerPlayer p, BlockPos dig, ItemStack first) {
        if (first.isEmpty() || !name(first).endsWith("_pottery_sherd") || tag(first).hasUUID(KEY)) return;
        var level = p.serverLevel();
        for (var b : BlockPos.withinManhattan(dig,6,2,6)) {
            if (b.distSqr(dig)<4 || !level.hasChunkAt(b)) continue;
            var soil = level.getBlockState(b);
            if (soil.hasBlockEntity() || !(soil.is(BlockTags.SAND) || soil.is(Blocks.GRAVEL) || soil.is(BlockTags.DIRT))) continue;
            if (!FieldSites.mark(p,b,"potRemains")) continue;
            UUID key = UUID.randomUUID();
            CustomData.update(DataComponents.CUSTOM_DATA,first,t -> {
                t.putUUID(KEY,key);
                t.putLong(SITE,b.asLong());
                t.putString(DIM,level.dimension().location().toString());
            });
            var row = FieldMarks.get(level).sites.get(b.asLong());
            row.putUUID(KEY,key);
            row.put("faces",first.copyWithCount(3).save(level.registryAccess()));
            return;
        }
    }

    private static BlockPos match(ServerPlayer p, ItemStack sherd) {
        var d = tag(sherd);
        if (!d.hasUUID(KEY) || !d.getString(DIM).equals(p.level().dimension().location().toString())) return null;
        var b = BlockPos.of(d.getLong(SITE));
        var site = FieldMarks.get(p.serverLevel()).sites.get(b.asLong());
        return site != null && site.hasUUID(KEY) && d.getUUID(KEY).equals(site.getUUID(KEY)) ? b : null;
    }

    static boolean read(PerkAction c) {
        var at = match(c.p,c.h);
        if (at == null) return false;
        NavigationPerks.lead(c.p,at,400);
        return c.say(at.toShortString());
    }

    static void brush(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand()!=InteractionHand.MAIN_HAND || !(event.getEntity() instanceof ServerPlayer p)
                || !event.getItemStack().is(Items.BRUSH) || !has(p,OddJobsWaveNinePerks.SHERD_READER)) return;
        var b = match(p,p.getOffhandItem());
        if (b == null || !b.equals(event.getPos()) || !allowed(p,b)
                || com.cybersicilian.exile_core.lockpick.Locks.keepsOut(p.serverLevel(),b,p)) return;
        var sites = FieldMarks.get(p.serverLevel());
        var site = sites.sites.get(b.asLong());
        if (!name(p.level().getBlockState(b)).equals(site.getString("block"))) return;
        var faces = ItemStack.parseOptional(p.registryAccess(),site.getCompound("faces"));
        if (faces.isEmpty()) return;
        sites.sites.remove(b.asLong());
        sites.setDirty();
        give(p,faces);
        event.getItemStack().hurtAndBreak(1,p,net.minecraft.world.entity.EquipmentSlot.MAINHAND);
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
    }
}
