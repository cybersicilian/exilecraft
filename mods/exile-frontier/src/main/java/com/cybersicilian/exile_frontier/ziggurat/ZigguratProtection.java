package com.cybersicilian.exile_frontier.ziggurat;

import com.cybersicilian.exile.rules.ziggurat.ZigguratPlan;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.EntityMobGriefingEvent;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.entity.living.LivingDestroyBlockEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.level.PistonEvent;

/**
 * While a ziggurat stands unfinished (dormant, gathering or climbed), nothing in its bounds can be broken or placed
 * by anyone but a creative builder: not by hand, item, bucket, explosion, griefing mob, piston or spreading fluid.
 * Teleports (pearls, chorus fruit, endermen) never cross its walls or floors: the gate and the stairs are the only
 * ways through. Once it is abandoned the ruin is anyone's to quarry.
 */
public final class ZigguratProtection {
    /** How far around its bounds a bucket can't be emptied or filled. */
    private static final int BUCKET_MARGIN = 6;

    private ZigguratProtection() {
    }

    /** The standing, unfinished ziggurat whose bounds (grown by {@code margin}) hold this position, if any. */
    static Ziggurat guarding(LevelAccessor level, BlockPos p, int margin) {
        if (!(level instanceof ServerLevel server) || server.dimension() != Level.OVERWORLD) {
            return null;
        }
        for (Ziggurat zg : ZigguratData.get(server.getServer()).all()) {
            if (zg.run.isProtected() && near(zg, p, margin)) {
                return zg;
            }
        }
        return null;
    }

    private static boolean near(Ziggurat zg, BlockPos p, int margin) {
        int h = ZigguratPlan.plinthHalf() + margin;
        int dy = p.getY() - zg.baseY;
        return zg.built && Math.abs(p.getX() - zg.x) <= h && Math.abs(p.getZ() - zg.z) <= h
                && dy >= -Ziggurat.PLINTH_DEPTH - margin && dy <= ZigguratPlan.roofY() + Ziggurat.SHRINE_HEIGHT + margin;
    }

    private static boolean guarded(LevelAccessor level, BlockPos p) {
        return guarding(level, p, 0) != null;
    }

    private static boolean builder(Entity e) {
        return e instanceof Player p && p.isCreative();
    }

    @SubscribeEvent
    public static void broken(BlockEvent.BreakEvent event) {
        if (!builder(event.getPlayer()) && guarded(event.getLevel(), event.getPos())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void placed(BlockEvent.EntityPlaceEvent event) {
        if (!builder(event.getEntity()) && guarded(event.getLevel(), event.getPos())) {
            event.setCanceled(true);
        }
    }

    /** No item does anything to its blocks: placing, igniting, stripping, spawn eggs. Chests and the Egress still open. */
    @SubscribeEvent
    public static void used(PlayerInteractEvent.RightClickBlock event) {
        BlockPos p = event.getPos();
        if (!builder(event.getEntity()) && (guarded(event.getLevel(), p) || guarded(event.getLevel(), p.relative(event.getFace())))) {
            event.setUseItem(TriState.FALSE);
        }
    }

    /** Buckets act through the item, not the block, so they are stopped near the bounds. */
    @SubscribeEvent
    public static void bucket(PlayerInteractEvent.RightClickItem event) {
        if (event.getItemStack().getItem() instanceof BucketItem && !builder(event.getEntity())
                && guarding(event.getLevel(), event.getEntity().blockPosition(), BUCKET_MARGIN) != null) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void exploded(ExplosionEvent.Detonate event) {
        event.getAffectedBlocks().removeIf(p -> guarded(event.getLevel(), p));
    }

    @SubscribeEvent
    public static void grief(EntityMobGriefingEvent event) {
        if (guarded(event.getEntity().level(), event.getEntity().blockPosition())) {
            event.setCanGrief(false);
        }
    }

    @SubscribeEvent
    public static void destroyed(LivingDestroyBlockEvent event) {
        if (guarded(event.getEntity().level(), event.getPos())) {
            event.setCanceled(true);
        }
    }

    /** A piston anywhere in line (push limit and one) with its blocks can't move them. */
    @SubscribeEvent
    public static void piston(PistonEvent.Pre event) {
        for (int i = 0; i <= 13; i++) {
            if (guarded(event.getLevel(), event.getPos().relative(event.getDirection(), i))) {
                event.setCanceled(true);
                return;
            }
        }
    }

    @SubscribeEvent
    public static void fluid(BlockEvent.FluidPlaceBlockEvent event) {
        if (guarded(event.getLevel(), event.getPos())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void pearl(EntityTeleportEvent.EnderPearl event) {
        wall(event);
    }

    @SubscribeEvent
    public static void chorus(EntityTeleportEvent.ChorusFruit event) {
        wall(event);
    }

    @SubscribeEvent
    public static void ender(EntityTeleportEvent.EnderEntity event) {
        wall(event);
    }

    /** Cancels a teleport that would cross a standing ziggurat's walls or floors. */
    private static void wall(EntityTeleportEvent event) {
        Level level = event.getEntity().level();
        BlockPos from = BlockPos.containing(event.getPrev()), to = BlockPos.containing(event.getTarget());
        Ziggurat a = guarding(level, from, 0), b = guarding(level, to, 0);
        if ((a != null || b != null) && (a != b || storey(a, from) != storey(b, to))) {
            event.setCanceled(true);
        }
    }

    /** The floor a position is on inside the walls (slabs count with the floor above), or 0 outside them. */
    static int storey(Ziggurat zg, BlockPos p) {
        if (zg == null || !zg.within(p)) {
            return 0;
        }
        return Math.max(1, (p.getY() - zg.baseY - 1) / ZigguratPlan.FLOOR_HEIGHT + 1);
    }
}
