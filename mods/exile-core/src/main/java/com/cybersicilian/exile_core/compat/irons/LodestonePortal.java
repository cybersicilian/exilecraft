package com.cybersicilian.exile_core.compat.irons;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.compat.resonance.ResonancePool;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.hints.ExileHints;
import io.redspace.ironsspellbooks.block.portal_frame.PortalFrameBlock;
import io.redspace.ironsspellbooks.block.portal_frame.PortalFrameBlockEntity;
import io.redspace.ironsspellbooks.capabilities.magic.PortalManager;
import io.redspace.ironsspellbooks.entity.spells.portal.PortalData;
import io.redspace.ironsspellbooks.entity.spells.portal.PortalPos;
import io.redspace.ironsspellbooks.registries.BlockRegistry;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.component.LodestoneTracker;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import org.jetbrains.annotations.Nullable;

/**
 * The Moon's magic road (#1291, docs/progression/moon-roads.md road 2): an Iron's portal frame bound by a lodestone
 * compass (sneak-use) to a lodestone in another dimension. The link is Iron's own {@link PortalData}, so Iron's frame
 * glows, persists and teleports as for a spell-linked pair; its far end is the block beside the lodestone instead of a
 * second frame, under a made-up portal id ({@link #anchorId}) that marks the link as ours. The binding's lodestone is
 * kept in the lower frame's persistent data.
 *
 * <p>Each crossing ({@link #mayCross}, asked by {@code mixin.compat.irons.PortalFrameCrossingMixin} just before Iron's
 * moves anyone) needs a player carrying nothing but what they hold and wear, the lodestone still standing (read the way
 * vanilla's lodestone tracker reads it), and {@link #COST} R from their own pool. A missing lodestone darkens the
 * frame (the link is broken), and nothing is spent on a refusal. Loaded only when Iron's Spells is.
 */
public final class LodestonePortal {
    /** R each crossing takes from the traveller's pool; a default to tune in play (design-calls-sweep-1130.md). */
    public static final int COST = 100;
    static final String ANCHOR = ExileCore.MODID + ":lodestone_anchor";
    /** The hint trigger a refusal fires (subject: same_world, anchor_gone, short); lines in exile/hints/lodestone_portal.json. */
    static final String HINT = ExileCore.MODID + ":lodestone_portal";

    private LodestonePortal() {}

    public static void init(IEventBus game) {
        game.addListener(LodestonePortal::onUse);
    }

    /** Sneak-use of a lodestone compass on a portal frame binds it (both sides cancel, so the compass does nothing else). */
    private static void onUse(PlayerInteractEvent.RightClickBlock e) {
        if (!e.getEntity().isShiftKeyDown() || !e.getLevel().getBlockState(e.getPos()).is(BlockRegistry.PORTAL_FRAME.get())) return;
        LodestoneTracker tracker = e.getItemStack().get(DataComponents.LODESTONE_TRACKER);
        if (tracker == null || tracker.target().isEmpty()) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        if (!(e.getEntity() instanceof ServerPlayer player)) return;
        GlobalPos lodestone = tracker.target().get();
        if (lodestone.dimension().equals(e.getLevel().dimension())) {
            Cue.no(player, e.getPos(), Why.PLACE);
            ExileHints.fire(player, HINT, "same_world");   // the why, once, in the Ledger's Notes
            return;
        }
        if (e.getLevel().getBlockEntity(e.getPos()) instanceof PortalFrameBlockEntity frame && e.getLevel() instanceof ServerLevel level) {
            bind(frame, lodestone);
            Cue.burst(level, Vec3.atCenterOf(e.getPos()), SoundEvents.LODESTONE_COMPASS_LOCK, 1f, 0.8f, ParticleTypes.REVERSE_PORTAL, 24);
        }
    }

    /** Binds the frame (either half) to {@code lodestone}, replacing any link it had. */
    public static void bind(PortalFrameBlockEntity frameHalf, GlobalPos lodestone) {
        PortalFrameBlockEntity frame = lower(frameHalf);
        if (frame == null || frame.getLevel() == null) return;
        frame.breakPortalConnection();
        UUID id = frame.getUUID();
        PortalData link = new PortalData();
        link.isBlock = true;
        float facing = frame.getBlockState().getValue(PortalFrameBlock.FACING).toYRot();
        link.firstPortal(id, PortalPos.of(frame.getLevel().dimension(), frame.getPortalLocation(), facing));
        link.secondPortal(anchorId(id), PortalPos.of(lodestone.dimension(), Vec3.atBottomCenterOf(lodestone.pos().above()), facing));
        PortalManager.INSTANCE.addPortalData(id, link);
        GlobalPos.CODEC.encodeStart(NbtOps.INSTANCE, lodestone).result()
                .ifPresent(tag -> frame.getPersistentData().put(ANCHOR, tag));
        frame.setChanged();
    }

    /** The lodestone the frame is bound to, or null when Iron's link isn't ours (unbound, or linked by the Portal spell). */
    @Nullable
    public static GlobalPos anchor(PortalFrameBlockEntity frameHalf) {
        PortalFrameBlockEntity frame = lower(frameHalf);
        if (frame == null) return null;
        UUID id = frame.getUUID();
        PortalData link = id == null ? null : PortalManager.INSTANCE.getPortalData(id);
        if (link == null || !anchorId(id).equals(link.portalEntityId2)) return null;
        CompoundTag data = frame.getPersistentData();
        return data.contains(ANCHOR) ? GlobalPos.CODEC.parse(NbtOps.INSTANCE, data.get(ANCHOR)).result().orElse(null) : null;
    }

    /**
     * Whether Iron's may move {@code entity} through this frame now; Iron's has already checked its own cooldown. Not a
     * lodestone link: always (stock Iron's). Otherwise only a player with nothing riding them, while the lodestone
     * stands, for {@link #COST} R (spent here); the far end is then reset to the free spot beside the lodestone.
     */
    public static boolean mayCross(PortalFrameBlockEntity frameHalf, Entity entity) {
        GlobalPos anchor = anchor(frameHalf);
        PortalFrameBlockEntity frame = lower(frameHalf);
        if (anchor == null || frame == null || !(frame.getLevel() instanceof ServerLevel here)) return true;
        if (!(entity instanceof ServerPlayer player) || player.isVehicle()) return refuse(frame, entity, null);
        ServerLevel there = here.getServer().getLevel(anchor.dimension());
        if (there == null || !there.getBlockState(anchor.pos()).is(Blocks.LODESTONE)) {
            frame.breakPortalConnection();
            frame.getPersistentData().remove(ANCHOR);
            return refuse(frame, player, "anchor_gone");
        }
        if (!ResonancePool.spend(player, COST)) return refuse(frame, player, "short");
        PortalManager.INSTANCE.getPortalData(frame.getUUID()).globalPos2 =
                PortalPos.of(anchor.dimension(), arrival(there, anchor.pos()), player.getYRot());
        return true;
    }

    /**
     * Holds the entity on this frame's cooldown while it stands in it, so a player is refused once per entry: the knock
     * at the frame, and for a short pool a dial of the crossing's cost they hold; the why goes to the Notes once.
     */
    private static boolean refuse(PortalFrameBlockEntity frame, Entity entity, @Nullable String why) {
        PortalManager.INSTANCE.addDirectPortalCooldown(entity, frame.getUUID());
        if (why == null || !(entity instanceof ServerPlayer player)) return false;
        BlockPos at = frame.getBlockPos().above();
        Cue.no(player, at, why.equals("short") ? Why.EMPTY : Why.PLACE);
        if (why.equals("short")) Cue.glance(player, at, Cue.Gauge.FUEL, ResonancePool.amount(player) / (double) COST);
        ExileHints.fire(player, HINT, why);
        return false;
    }

    /** The free two-block-high spot beside the lodestone (its four sides, then its top); its top if none is free. */
    static Vec3 arrival(Level level, BlockPos lodestone) {
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos at = lodestone.relative(side);
            if (free(level, at) && free(level, at.above())) return Vec3.atBottomCenterOf(at);
        }
        return Vec3.atBottomCenterOf(lodestone.above());
    }

    private static boolean free(Level level, BlockPos pos) {
        return level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
    }

    /** The made-up far-end id of a lodestone link from frame {@code id}: marks Iron's link as ours. */
    static UUID anchorId(UUID id) {
        return UUID.nameUUIDFromBytes((ANCHOR + "/" + id).getBytes(StandardCharsets.UTF_8));
    }

    /** The frame's lower half, which holds Iron's id and the binding. */
    @Nullable
    static PortalFrameBlockEntity lower(PortalFrameBlockEntity half) {
        if (half.getBlockState().getValue(PortalFrameBlock.HALF) == DoubleBlockHalf.LOWER) return half;
        return half.getLevel() != null && half.getLevel().getBlockEntity(half.getBlockPos().below()) instanceof PortalFrameBlockEntity f ? f : null;
    }
}
