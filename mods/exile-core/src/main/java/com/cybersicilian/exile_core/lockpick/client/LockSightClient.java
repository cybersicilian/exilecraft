package com.cybersicilian.exile_core.lockpick.client;

import com.cybersicilian.exile.rules.lockpick.LockRules;
import com.cybersicilian.exile_core.lockpick.LockItems;
import com.cybersicilian.exile_core.lockpick.LockNet;
import com.cybersicilian.exile_core.lockpick.LockSight;
import com.cybersicilian.exile_core.lockpick.Locks;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The locks this client knows (#1449, item 2): what each door or container it has looked at is to this player, as the
 * server told it ({@link LockNet}). The door or container under the crosshair is asked about, and asked again every
 * ten seconds while looked at. A use on a lock known to keep this player out is refused here, so the door doesn't
 * swing open for a tick before the server shuts it; the server is still asked and still decides. Kept per level,
 * forgotten past {@value #FORGET} blocks; {@link PadlockRenderer} draws them.
 */
public final class LockSightClient {
    /** How long a told lock stays fresh, and how soon an unanswered ask is repeated, in ticks. */
    static final long REFRESH = 200, RETRY = 40;
    /** Locks farther than this are forgotten. */
    static final double FORGET = 48;
    /** The most locks kept at once. */
    static final int MAX = 128;

    /** A lock as last told ({@code sight} null: none there), and when it was told and last asked (-1: never). */
    record Entry(@Nullable LockSight sight, long told, long asked) {}

    static final Map<Long, Entry> KNOWN = new HashMap<>();
    @Nullable
    private static Level seenIn;

    private LockSightClient() {}

    static void init() {
        LockNet.onTold = LockSightClient::told;
        NeoForge.EVENT_BUS.addListener(LockSightClient::tick);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, LockSightClient::onUse);
    }

    /** The lock on {@code pos} as last told, or null when none is known. */
    @Nullable
    static LockSight at(BlockPos pos) {
        Entry e = KNOWN.get(pos.asLong());
        return e == null ? null : e.sight();
    }

    private static void told(LockNet.Told t) {
        Level level = Minecraft.getInstance().level;
        if (level == null) return;
        sameLevel(level);
        Entry was = KNOWN.get(t.pos().asLong());
        KNOWN.put(t.pos().asLong(), new Entry(t.sight().orElse(null), level.getGameTime(), was == null ? -1 : was.asked()));
    }

    private static void tick(ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            KNOWN.clear();
            seenIn = null;
            return;
        }
        sameLevel(mc.level);
        long now = mc.level.getGameTime();
        if (now % 2 == 0 && mc.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
            look(mc.level, hit.getBlockPos(), now);
        }
        if (now % 100 == 0 || KNOWN.size() > MAX) prune(mc.level, mc.player.position());
    }

    /** Asks about the lockable block under the crosshair unless what is known of it is fresh, or an ask is waiting. */
    private static void look(Level level, BlockPos at, long now) {
        if (!Locks.lockable(level, at)) return;
        BlockPos k = Locks.key(level, at);
        Entry e = KNOWN.get(k.asLong());
        if (e != null && e.told() >= 0 && now - e.told() < REFRESH) return;
        if (e != null && e.asked() >= 0 && now - e.asked() < RETRY) return;
        KNOWN.put(k.asLong(), new Entry(e == null ? null : e.sight(), e == null ? -1 : e.told(), now));
        PacketDistributor.sendToServer(new LockNet.Ask(k));
    }

    /** Refuses a use on a lock known to keep this player out: with a pick in hand it still swings, to start the pick. */
    private static void onUse(PlayerInteractEvent.RightClickBlock e) {
        if (!e.getLevel().isClientSide()) return;
        Player p = e.getEntity();
        if (p.isCreative() || p.isSpectator()) return;
        if (p.isShiftKeyDown() && LockItems.tierOf(e.getItemStack()).isPresent()) return;   // fitting a lock: the server's call
        Level level = e.getLevel();
        LockSight sight = at(Locks.key(level, e.getPos()));
        if (sight == null) return;
        LockRules.Access access = sight.access(level.getGameTime(), level.getDayTime());
        if (!access.keepsOut()) return;
        boolean pick = access == LockRules.Access.SHUT
                && (LockItems.isPick(p.getItemInHand(e.getHand())) || LockItems.isPick(p.getOffhandItem()));
        e.setCanceled(true);
        e.setCancellationResult(pick ? InteractionResult.SUCCESS : InteractionResult.FAIL);
    }

    /** Forgets locks far off, gone, or beyond the most kept (the longest-told first). */
    private static void prune(Level level, Vec3 at) {
        KNOWN.entrySet().removeIf(en -> {
            BlockPos pos = BlockPos.of(en.getKey());
            return pos.getCenter().distanceToSqr(at) > FORGET * FORGET || !level.isLoaded(pos) || !Locks.lockable(level, pos);
        });
        while (KNOWN.size() > MAX) {
            KNOWN.entrySet().stream().min(Comparator.comparingLong(en -> en.getValue().told()))
                    .map(Map.Entry::getKey).ifPresent(KNOWN::remove);
        }
    }

    private static void sameLevel(Level level) {
        if (seenIn != level) {
            KNOWN.clear();
            seenIn = level;
        }
    }
}
