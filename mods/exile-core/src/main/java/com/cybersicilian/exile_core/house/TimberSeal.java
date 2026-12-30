package com.cybersicilian.exile_core.house;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.paint.Paint;
import com.cybersicilian.exile_core.paint.PaintUse;
import com.cybersicilian.exile_core.paint.Paints;
import com.cybersicilian.exile_core.world.LoadedBlockGrid;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** A clear coat carried with paint, including through pistons and repaints. Soap strips it like the other coats. */
public final class TimberSeal {
    private static final TagKey<Item> OIL = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "timber_oil_buckets"));

    private TimberSeal() {}

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void use(PlayerInteractEvent.RightClickBlock e) {
        if (e.getUseItem() == TriState.FALSE) return;
        ItemStack held = e.getItemStack();
        boolean oil = held.is(OIL);
        if (!oil && !held.is(Items.HONEYCOMB) && !com.cybersicilian.exile_core.lumber.Joinery.coating(held)) return;
        var player = e.getEntity();
        BlockPos at = e.getPos();
        Direction face = e.getFace();
        if (face == null || player.isSpectator() || !RoomWeathering.timber(e.getLevel().getBlockState(at))) return;
        if (!player.mayUseItemAt(at, face, held) || !e.getLevel().mayInteract(player, at)) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.sidedSuccess(e.getLevel().isClientSide()));
        if (!(e.getLevel() instanceof ServerLevel level)) return;

        int count = 0;
        for (BlockPos pos : oil ? PaintUse.roller(at, face) : List.of(at)) {
            if (!LoadedBlockGrid.ready(level, pos) || !player.canInteractWithBlock(pos, 0.0)
                    || !level.mayInteract(player, pos) || !player.mayUseItemAt(pos, face, held)) continue;
            if (!seal(level, pos)) continue;
            count++;
            Cue.motes(level, Vec3.atCenterOf(pos), ParticleTypes.WAX_ON, 7, 0.35);
        }
        if (count == 0) {
            if (player instanceof ServerPlayer serverPlayer) Cue.no(serverPlayer, at, Why.DONE);
            return;
        }
        if (!player.hasInfiniteMaterials()) {
            held.shrink(1);
            if (oil) {
                ItemStack empty = new ItemStack(Items.BUCKET);
                if (held.isEmpty()) player.setItemInHand(e.getHand(), empty);
                else if (!player.getInventory().add(empty)) player.drop(empty, false);
            }
        }
        level.playSound(null, at, SoundEvents.HONEYCOMB_WAX_ON, SoundSource.BLOCKS, 1, 1);
    }

    static boolean seal(ServerLevel level, BlockPos pos) {
        if (!RoomWeathering.timber(level.getBlockState(pos))) return false;
        if (!Paints.set(level, pos, Paint.seal(Paints.get(level, pos)))) return false;
        RoomWeathering.clearDamp(level.getChunkAt(pos), pos);
        return true;
    }
}
