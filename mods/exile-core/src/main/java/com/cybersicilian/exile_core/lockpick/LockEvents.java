package com.cybersicilian.exile_core.lockpick;

import com.cybersicilian.exile.rules.crime.CrimeKind;
import com.cybersicilian.exile.rules.lockpick.LockTier;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.pickpocket.ThiefHints;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * The world side of locks (#1431): sneak-use a lock to fit it; a lock that keeps you out rattles and won't open; a
 * lockpick on it starts the pick ({@link LockPicking}); a player's lock can only be broken by its team, which gets the
 * lock back; breaking into a building locked against you, or breaking what someone else owns, is a crime
 * ({@link BuildingBreaks}); and stepping through a picked door is a {@link CrimeKind#TRESPASS}. Every use of a locked
 * block tells the user's client what the lock is to them ({@link LockNet}), and the first refusal writes a Diary hint.
 *
 * <p>Hoppers and pipes still reach a locked container: a lock keeps people out, not machines (docs/crime/thief.md,
 * #1449 item 3).
 */
public final class LockEvents {
    /** The side from which this visitor picked the door, available through the trespass report. */
    public static Optional<Vec3> approach(ServerPlayer p,BlockPos door) {
        var w=WATCHES.get(p.getUUID());
        return w!=null && w.level==p.level() && w.door.equals(door) ? Optional.of(w.from) : Optional.empty();
    }

    /** After a door pick: report trespass once the picker is this far through it, on its other side. */
    private static final double THROUGH = 0.6, NEAR = 4;

    private record Watch(ServerLevel level, BlockPos door, UUID owner, Vec3 from, long until) {}

    private static final Map<UUID, Watch> WATCHES = new ConcurrentHashMap<>();

    private LockEvents() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, LockEvents::onUse);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, LockEvents::onBreak);
        NeoForge.EVENT_BUS.addListener(LockEvents::onTick);
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> {
            UUID id = e.getEntity().getUUID();
            WATCHES.remove(id);
            LockPicking.forget(id);
            BuildingBreaks.forget(id);
            Locks.forget(id);
            LockNet.forget(id);
        });
    }

    private static void onUse(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !(p.level() instanceof ServerLevel level)) return;
        BlockPos pos = e.getPos();
        ItemStack held = e.getItemStack();
        Optional<LockTier> fitting = LockItems.tierOf(held);
        if (fitting.isPresent() && p.isShiftKeyDown() && Locks.lockable(level, pos)) {
            fit(level, pos, p, held, fitting.get());
            deny(e, InteractionResult.SUCCESS);
            LockNet.tell(p, pos);
            return;
        }
        Optional<LockRecord> lock = Locks.at(level, pos);
        if (lock.isEmpty()) return;
        if(!Characters.is(p,lock.get().owner())&&Characters.awake(p.server,lock.get().owner()) instanceof ServerPlayer owner)
            com.cybersicilian.exile_core.skills.FeatTools.awaken(owner);
        LockNet.tell(p, pos, lock);   // the client's view of it, fresh on every use
        if (!p.isCreative() && LockFrost.frozen(level, pos, lock.get())) {
            if (held.isEmpty() && com.cybersicilian.exile_core.skills.FeatKit.feat(p, "warm_hands")
                    && level.mayInteract(p, pos) && LockFrost.thaw(level, pos)) {
                deny(e, InteractionResult.SUCCESS);
                return;
            }
            p.displayClientMessage(net.minecraft.network.chat.Component.literal("❄ Frozen lock · Warm with a torch or clear the ice"), true);
            deny(e, InteractionResult.FAIL);
            return;
        }
        if (!Locks.keepsOut(level, pos, lock.get(), p)) return;
        deny(e, InteractionResult.FAIL);
        var state = level.getBlockState(pos);
        var open = net.minecraft.world.level.block.state.properties.BlockStateProperties.OPEN;
        if (!lock.get().player() && e.getHand() == InteractionHand.MAIN_HAND
                && !(state.hasProperty(open) && state.getValue(open))
                && com.cybersicilian.exile_core.skills.SkinPerks.etch(p,pos)) {
            LockPicking.admit(p, level, Locks.key(level,pos), lock.get(), e.getHitVec(), level.getGameTime()+Locks.PASS_TICKS);
            e.setCancellationResult(InteractionResult.SUCCESS);
            return;
        }
        InteractionHand pickHand = LockItems.isPick(p.getItemInHand(e.getHand())) ? e.getHand()
                : LockItems.isPick(p.getOffhandItem()) ? InteractionHand.OFF_HAND : null;
        if (pickHand != null && !lock.get().player() && LockPicking.start(p, pos, lock.get(), e.getHitVec(), pickHand)) {
            e.setCancellationResult(InteractionResult.SUCCESS);
            return;
        }
        level.playSound(null, pos, SoundEvents.CHEST_LOCKED, SoundSource.BLOCKS, 0.8f, lock.get().player() ? 0.7f : 1f);
        ThiefHints.locked(p, lock.get().player(), pos);
    }

    private static void deny(PlayerInteractEvent.RightClickBlock e, InteractionResult result) {
        e.setCanceled(true);
        e.setCancellationResult(result);
    }

    /** Fits {@code tier} keyed to {@code p}, unless the block is someone else's. */
    private static void fit(ServerLevel level, BlockPos pos, ServerPlayer p, ItemStack held, LockTier tier) {
        Optional<LockRecord> there = Locks.at(level, pos);
        Optional<UUID> lawOwner = ExileServices.crimes().ownerOf(level, Locks.key(level, pos));
        boolean theirs = there.isPresent() && !Locks.keyHolder(level, there.get(), p)
                || lawOwner.isPresent() && !Characters.is(p, lawOwner.get());
        if (theirs || com.cybersicilian.exile_core.skills.FeatTravel.blocked(level,pos)) {
            level.playSound(null, pos, SoundEvents.CHEST_LOCKED, SoundSource.BLOCKS, 0.8f, 0.7f);
            return;
        }
        Locks.fit(level, pos, new LockRecord(Characters.id(p), tier, true, false, level.random.nextLong()))
                .filter(LockRecord::player)
                .ifPresent(old -> Block.popResource(level, pos, new ItemStack(LockItems.lock(old.tier()))));
        if (!p.isCreative()) held.shrink(1);
        level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.6f, 1.6f);
    }

    private static void onBreak(BlockEvent.BreakEvent e) {
        if (!(e.getPlayer() instanceof ServerPlayer p) || !(e.getLevel() instanceof ServerLevel level)) return;
        BlockPos pos = e.getPos();
        Optional<LockRecord> lock = Locks.at(level, pos);
        if (lock.isPresent() && lock.get().player()) {
            if (!Locks.keyHolder(level, lock.get(), p) && !p.isCreative()) {
                e.setCanceled(true);
                level.playSound(null, pos, SoundEvents.CHEST_LOCKED, SoundSource.BLOCKS, 0.8f, 0.7f);
                return;
            }
            Locks.remove(level, pos).ifPresent(r -> Block.popResource(level, pos, new ItemStack(LockItems.lock(r.tier()))));
            return;
        }
        BuildingBreaks.broken(level, pos, p, lock);
        if (lock.isPresent()) Locks.remove(level, pos);
    }

    /** Watches a picker who just opened a door for stepping through it. */
    static void watchTrespass(ServerPlayer p, BlockPos door, UUID owner, long until) {
        WATCHES.put(p.getUUID(), new Watch(p.serverLevel(), door, owner, p.position().subtract(door.getBottomCenter()), until));
    }

    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % 10 != 0) return;
        Watch w = WATCHES.get(p.getUUID());
        if (w == null) return;
        if (p.level() != w.level || w.level.getGameTime() > w.until) {
            WATCHES.remove(p.getUUID());
            return;
        }
        if (through(p, w)) {
            try {
                LockPicking.report(w.level, w.door, p, CrimeKind.TRESPASS, w.owner);
            } finally {
                WATCHES.remove(p.getUUID(),w);
            }
        }
    }

    /** On the far side of the picked door, or standing where the law says the owner's room is. */
    static boolean through(ServerPlayer p, Watch w) {
        Vec3 now = p.position().subtract(w.door.getBottomCenter());
        boolean crossed = now.length() < NEAR && now.dot(w.from.normalize()) < -THROUGH * 0.5;
        if (crossed) return true;
        return ExileServices.crimes().ownerOf(w.level, p.blockPosition()).filter(w.owner::equals).isPresent();
    }

    /** Whether the player has crossed a picked door and not yet been reported (for tests). */
    static boolean watching(ServerPlayer p) {
        return WATCHES.containsKey(p.getUUID());
    }

    /** Runs the trespass check now, as the tick would (for tests). */
    static void checkNow(ServerPlayer p) {
        Watch w = WATCHES.get(p.getUUID());
        if (w != null && through(p, w)) {
            WATCHES.remove(p.getUUID());
            LockPicking.report(w.level, w.door, p, CrimeKind.TRESPASS, w.owner);
        }
    }
}
