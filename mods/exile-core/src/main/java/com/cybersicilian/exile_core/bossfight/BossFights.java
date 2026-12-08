package com.cybersicilian.exile_core.bossfight;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.bossfight.client.RespawnHoldClient;
import com.cybersicilian.exile_core.net.ToClient;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.IntConsumer;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.game.ServerboundClientCommandPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * Deaths and wipes in a boss fight (Ian, 2026-12-03): a player who dies in a boss fight waits to respawn, 15 seconds
 * plus 10 for every death they have already had in that fight (15, 25, 35 ...), and when everyone in the fight is dead
 * at once the boss despawns. A mob fights this way when its type is in {@code #exile_core:boss_fights}; Exile Frontier
 * lists its bosses there.
 * <ul>
 *   <li><b>The fight</b> ({@link BossFight}) starts when the boss takes a player as its target, or a player and the boss
 *       hurt each other. Its roster is everyone who did and every player who comes within {@link #REACH} blocks of the
 *       boss while it lasts (not spectators or creative players). It ends when the boss dies, is unloaded or removed, on
 *       a wipe, or when nobody on the roster has come within reach for {@link #LAPSE} ticks; deaths count again from
 *       nothing in the next fight.</li>
 *   <li><b>The hold</b>: a death on the roster holds that player's respawn ({@link #holdsRespawn}, asked by
 *       {@code mixin/RespawnHoldMixin}), and the death screen's Respawn button counts it down
 *       ({@link RespawnHoldClient}). A press during the hold is kept: the player respawns as it lifts. Every hold of a
 *       fight lifts at once when the fight ends.</li>
 *   <li><b>The wipe</b>: nobody on the roster is standing (online, alive and fighting). The boss goes, with a puff, and
 *       its own {@code remove} clears what it built, as on any discard; a boss in {@link #RESETS} stays and resets
 *       itself instead. Fighting alone, a death is a wipe.</li>
 * </ul>
 * Nothing is saved: a restart ends every fight and hold.
 */
public final class BossFights {
    public static final TagKey<EntityType<?>> BOSSES =
            TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "boss_fights"));
    /**
     * Listed bosses that answer a wipe with their own reset instead of a despawn, because nothing could call them back
     * (Kaplan kneels again, healed, his Span whole, #2078): the fight still ends and its waits lift, but the boss stays.
     */
    public static final TagKey<EntityType<?>> RESETS =
            TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "boss_fights_reset"));
    /** The first death's wait, in seconds. */
    static final int FIRST_WAIT = 15;
    /** Seconds added for each earlier death in the same fight. */
    static final int WAIT_STEP = 10;
    /** A player this near the boss while its fight is on is in the fight. */
    static final double REACH = 32.0;
    /** Two minutes with nobody of the roster within reach and the fight lapses. */
    static final int LAPSE = 2400;
    private static final int CHECK_EVERY = 10;

    private static final Map<UUID, BossFight> FIGHTS = new HashMap<>();
    private static final Map<UUID, Hold> HOLDS = new HashMap<>();
    /** Set by the client at setup; does nothing on a dedicated server. */
    private static IntConsumer onClient = ticks -> {};

    /** A held respawn: when it ends (server ticks), the fights that hold it, and whether the player asked to respawn. */
    private static final class Hold {
        final long until;
        final Set<UUID> fights;
        boolean asked;

        Hold(long until, Set<UUID> fights) {
            this.until = until;
            this.fights = fights;
        }
    }

    /** Server to client: the ticks left on this player's hold; 0 lifts it. */
    public record RespawnHold(int ticks) implements CustomPacketPayload {
        public static final Type<RespawnHold> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "respawn_hold"));
        static final StreamCodec<ByteBuf, RespawnHold> CODEC = ByteBufCodecs.VAR_INT.map(RespawnHold::new, RespawnHold::ticks);

        @Override
        public Type<RespawnHold> type() {
            return TYPE;
        }
    }

    private BossFights() {}

    public static void init(IEventBus modBus) {
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1").optional().playToClient(
                RespawnHold.TYPE, RespawnHold.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> onClient.accept(msg.ticks()))));
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, BossFights::targeted);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, BossFights::hurt);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, BossFights::died);
        NeoForge.EVENT_BUS.addListener(BossFights::tick);
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p) resend(p);
        });
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> {
            FIGHTS.clear();
            HOLDS.clear();
        });
        if (FMLEnvironment.dist == Dist.CLIENT) RespawnHoldClient.init();
    }

    /** The client's handler for the ticks left on its hold. */
    public static void onClient(IntConsumer handler) {
        onClient = handler;
    }

    /** Seconds a death waits to respawn, after {@code deathsBefore} deaths in the same fight. */
    public static int waitSeconds(int deathsBefore) {
        return FIRST_WAIT + WAIT_STEP * deathsBefore;
    }

    /** Whether {@code p}'s respawn is held now. The ask is kept: they respawn when the hold lifts. */
    public static boolean holdsRespawn(ServerPlayer p) {
        Hold h = HOLDS.get(p.getUUID());
        if (h == null) return false;
        if (h.until <= p.server.getTickCount()) {
            HOLDS.remove(p.getUUID());
            return false;
        }
        h.asked = true;
        return true;
    }

    /**
     * A fighter: a real player, not a spectator or in creative. A mod's {@link FakePlayer} (a deployer, a GameTest's
     * player) never joins: no player list holds one, so it never counts as standing, and a fight of it alone would wipe
     * the boss at its first check.
     */
    static boolean fighter(ServerPlayer p) {
        return !(p instanceof FakePlayer) && !p.isSpectator() && !p.isCreative();
    }

    /** Standing in a fight: alive and a fighter. */
    static boolean standing(ServerPlayer p) {
        return p.isAlive() && fighter(p);
    }

    private static boolean isBoss(Entity e) {
        return !e.level().isClientSide && e.getType().is(BOSSES);
    }

    /** A listed boss takes a player as its target: the fight starts, with them in it. */
    private static void targeted(LivingChangeTargetEvent e) {
        if (e.getNewAboutToBeSetTarget() instanceof ServerPlayer p && isBoss(e.getEntity())) enlist(e.getEntity(), p);
    }

    /** A player hurts a listed boss, or it hurts them: they are in its fight. */
    private static void hurt(LivingDamageEvent.Post e) {
        LivingEntity victim = e.getEntity();
        Entity by = e.getSource().getEntity();
        if (by instanceof ServerPlayer p && isBoss(victim)) {
            enlist(victim, p);
        } else if (victim instanceof ServerPlayer p && by instanceof LivingEntity boss && isBoss(boss)) {
            enlist(boss, p);
        }
    }

    private static void enlist(LivingEntity boss, ServerPlayer p) {
        if (!fighter(p)) return;
        long now = p.server.getTickCount();
        BossFight f = FIGHTS.get(boss.getUUID());
        if (f == null || f.boss != boss) {
            if (f != null) end(p.server, f); // the same boss reloaded: a new fight
            f = new BossFight(boss, now);
            FIGHTS.put(boss.getUUID(), f);
        }
        f.enlist(p.getUUID(), now);
    }

    /** A player's death: held by every fight they are in, or the wipe of a fight in which nobody else stands. */
    private static void died(LivingDeathEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        if (e.getSource().getEntity() instanceof LivingEntity boss && isBoss(boss)) enlist(boss, p);
        int wait = 0;
        Set<UUID> by = new HashSet<>();
        for (BossFight f : FIGHTS.values()) {
            if (!f.has(p.getUUID()) || !f.present()) continue;
            if (!f.anyoneStanding(p.server, p.getUUID())) {
                f.wiped = true; // sent away on the next check, once this death has played out
                continue;
            }
            wait = Math.max(wait, f.died(p.getUUID()));
            by.add(f.bossId());
        }
        if (by.isEmpty()) return;
        HOLDS.put(p.getUUID(), new Hold(p.server.getTickCount() + wait * 20L, by));
        ToClient.send(p, new RespawnHold(wait * 20));
    }

    private static void tick(ServerTickEvent.Post e) {
        if (FIGHTS.isEmpty() && HOLDS.isEmpty()) return;
        MinecraftServer server = e.getServer();
        long now = server.getTickCount();
        if (now % CHECK_EVERY != 0) return;
        for (BossFight f : List.copyOf(FIGHTS.values())) {
            if (!f.present()) {
                end(server, f);
                continue;
            }
            f.gather(now, REACH);
            if (f.wiped || !f.anyoneStanding(server, null)) {
                wipe(server, f);
            } else if (f.away(now) > LAPSE) {
                end(server, f);
            }
        }
        List<UUID> due = new ArrayList<>();
        HOLDS.forEach((id, h) -> {
            if (h.until <= now) due.add(id);
        });
        due.forEach(id -> lift(server, id));
    }

    /**
     * Nobody on the roster stands: the boss goes in a puff of smoke (no chat line, docs/feedback.md), and its fight ends.
     * A boss in {@link #RESETS} stays and resets itself.
     */
    private static void wipe(MinecraftServer server, BossFight f) {
        LivingEntity boss = f.boss;
        if (!boss.getType().is(RESETS)) {
            boss.level().broadcastEntityEvent(boss, EntityEvent.POOF);
            boss.discard();
        }
        end(server, f);
    }

    /** The fight is over: every hold that only it kept lifts. */
    private static void end(MinecraftServer server, BossFight f) {
        FIGHTS.remove(f.bossId(), f);
        List<UUID> free = new ArrayList<>();
        HOLDS.forEach((id, h) -> {
            if (h.fights.remove(f.bossId()) && h.fights.isEmpty()) free.add(id);
        });
        free.forEach(id -> lift(server, id));
    }

    /** Lifts a player's hold; if they asked to respawn while it held, they respawn now. */
    private static void lift(MinecraftServer server, UUID id) {
        Hold h = HOLDS.remove(id);
        ServerPlayer p = server.getPlayerList().getPlayer(id);
        if (h == null || p == null || p instanceof FakePlayer) return;
        ToClient.send(p, new RespawnHold(0));
        if (h.asked && p.isDeadOrDying()) {
            p.connection.handleClientCommand(new ServerboundClientCommandPacket(ServerboundClientCommandPacket.Action.PERFORM_RESPAWN));
        }
    }

    /** A player back online mid-hold sees what is left of it. */
    private static void resend(ServerPlayer p) {
        Hold h = HOLDS.get(p.getUUID());
        if (h != null) ToClient.send(p, new RespawnHold((int) Math.max(0, h.until - p.server.getTickCount())));
    }
}
