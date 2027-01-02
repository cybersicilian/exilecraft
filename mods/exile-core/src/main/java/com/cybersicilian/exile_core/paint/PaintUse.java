package com.cybersicilian.exile_core.paint;

import com.cybersicilian.exile_core.anim.Beats;
import com.cybersicilian.exile_core.anim.WorkBeat;
import com.cybersicilian.exile_core.body.Grime;
import com.cybersicilian.exile_core.cue.Cue;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import org.joml.Vector3f;

/**
 * Paint's verbs (design call 16, fewer clicks): the pot paints a block, the roller (sneak-use) the nine in the clicked
 * face, the sprayer (a pot in the off hand) each block you place, and soap ({@code #exile_core:hygiene/soaps}, Supplementaries')
 * scrapes a block clean. Each painted block takes one use; a pot that runs dry leaves its bottle. A soft splash of the
 * paint's colour where it lands; nothing in chat.
 */
public final class PaintUse {
    private PaintUse() {}

    /** The clicked block and its eight neighbours in the plane of the clicked face, the clicked one first. */
    public static List<BlockPos> roller(BlockPos centre, Direction face) {
        Direction.Axis normal = face.getAxis();
        Direction a = Direction.fromAxisAndDirection(normal == Direction.Axis.X ? Direction.Axis.Y : Direction.Axis.X, Direction.AxisDirection.POSITIVE);
        Direction b = Direction.fromAxisAndDirection(normal == Direction.Axis.Z ? Direction.Axis.Y : Direction.Axis.Z, Direction.AxisDirection.POSITIVE);
        List<BlockPos> out = new ArrayList<>(9);
        out.add(centre);
        for (int i = -1; i <= 1; i++) {
            for (int j = -1; j <= 1; j++) if (i != 0 || j != 0) out.add(centre.relative(a, i).relative(b, j));
        }
        return out;
    }

    /**
     * Paints each of {@code targets} that is a block and not already that paint with the pot in {@code hand}, one use
     * each, stopping when the pot runs dry. Returns how many were painted.
     */
    public static int paint(ServerLevel level, List<BlockPos> targets, PaintKind kind, Player player, InteractionHand hand) {
        int painted = 0;
        for (BlockPos pos : targets) {
            ItemStack pot = player.getItemInHand(hand);
            if (!pot.is(Paints.PAINT.get())) break;
            if (level.getBlockState(pos).isAir()) continue;
            if (!Paints.set(level, pos, kind.applyTo(Paints.get(level, pos)))) continue;
            painted++;
            splash(level, pos, kind);
            spend(player, hand, pot);
        }
        if (painted > 0) Beats.beat(player, WorkBeat.BRUSH, "field");
        return painted;
    }

    /**
     * One use from the pot; a pot that runs dry leaves its glass bottle in the hand. Counted here, not through
     * {@code hurtAndBreak}, which keeps worn-out gear as broken gear ({@code BrokenGear}) instead of using it up.
     */
    private static void spend(Player player, InteractionHand hand, ItemStack pot) {
        if (player.hasInfiniteMaterials()) return;
        int used = pot.getDamageValue() + 1;
        if (used < pot.getMaxDamage()) pot.setDamageValue(used);
        else player.setItemInHand(hand, new ItemStack(Items.GLASS_BOTTLE));
    }

    private static void splash(ServerLevel level, BlockPos pos, PaintKind kind) {
        int c = kind.liquid();
        Vector3f rgb = new Vector3f((c >> 16 & 0xFF) / 255f, (c >> 8 & 0xFF) / 255f, (c & 0xFF) / 255f);
        Cue.burst(level, Vec3.atCenterOf(pos), SoundEvents.HONEY_BLOCK_PLACE, 0.5f, 1.4f, new DustParticleOptions(rgb, 0.8f), 5);
    }

    /** The sprayer: a pot in the placer's off hand paints each block they place (after anything that might undo it). */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void placed(BlockEvent.EntityPlaceEvent e) {
        if (!(e.getEntity() instanceof Player player) || !(e.getLevel() instanceof ServerLevel level)) return;
        PaintKind kind = PaintItem.kind(player.getOffhandItem());
        if (kind == null || !player.getOffhandItem().is(Paints.PAINT.get())) return;
        List<BlockPos> placed = e instanceof BlockEvent.EntityMultiPlaceEvent multi
                ? multi.getReplacedBlockSnapshots().stream().map(BlockSnapshot::getPos).toList() : List.of(e.getPos());
        paint(level, placed, kind, player, InteractionHand.OFF_HAND);
    }

    /** The scraper: soap used on a painted block washes off its paint and coats and is used up, as soap is on anything. */
    @SubscribeEvent
    public static void soaped(PlayerInteractEvent.RightClickBlock e) {
        ItemStack soap = e.getItemStack();
        if (!soap.is(Grime.SOAPS) || Paints.get(e.getLevel(), e.getPos()) == Paint.NONE) return;
        if (e.getLevel() instanceof ServerLevel level) scrape(level, e.getPos(), e.getEntity(), soap);
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.sidedSuccess(e.getLevel().isClientSide()));
    }

    /** Clears the paint at {@code pos} with one of {@code soap}; true if there was paint. */
    public static boolean scrape(ServerLevel level, BlockPos pos, Player player, ItemStack soap) {
        if (!Paints.set(level, pos, Paint.NONE)) return false;
        Beats.beat(player, WorkBeat.BRUSH, "field");
        soap.consume(1, player);
        Cue.burst(level, Vec3.atCenterOf(pos), SoundEvents.BUBBLE_COLUMN_BUBBLE_POP, 0.7f, 1.2f, ParticleTypes.BUBBLE_POP, 8);
        return true;
    }
}
