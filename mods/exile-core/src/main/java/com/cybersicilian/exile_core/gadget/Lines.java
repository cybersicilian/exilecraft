package com.cybersicilian.exile_core.gadget;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.agility.AgilityRules;
import com.cybersicilian.exile.rules.gadget.Hooks;
import com.cybersicilian.exile_core.data.ExileXp;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * Grappling lines, the server's side ({@link Hooks}). A thrown hook holds at once where the thrower looks, within the
 * hook's reach for their Agility: a block, a creature for the barbed hook, open air for the void anchor. The server
 * keeps each player's one line, breaks it when what it holds is gone or the hook is put away, and tells everyone who
 * can see the thrower ({@link Sync}), so each client draws the line and the thrower's own moves them along it
 * ({@code client/LineClient}). A caught creature smaller than the thrower is the one thing the server moves.
 */
public final class Lines {
    /** Ticks between two throws of a hook. */
    static final int COOLDOWN = 8;

    /**
     * A held line.
     *
     * @param hook   the hook that threw it
     * @param anchor where it holds (a caught creature: where it was caught)
     * @param target the caught creature's id, or -1
     * @param length the line's length when it caught
     * @param reach  the most line this thrower has
     * @param draws  whether the line moves the thrower (false when a caught creature comes to them instead)
     * @param block  the block it holds in, or null (a creature, or open air)
     */
    public record Line(Hooks.Hook hook, Vec3 anchor, int target, double length, double reach, boolean draws, BlockPos block) {}

    /** Server to clients: {@code holder}'s line, or (with an empty hook id) that it is gone. */
    public record Sync(int holder, String hook, Vec3 anchor, int target, double length, double reach, boolean draws)
            implements CustomPacketPayload {
        public static final Type<Sync> TYPE = new Type<>(Gadgets.id("line"));
        public static final StreamCodec<FriendlyByteBuf, Sync> CODEC = StreamCodec.of((buf, s) -> {
            buf.writeVarInt(s.holder);
            buf.writeUtf(s.hook);
            buf.writeVec3(s.anchor);
            buf.writeVarInt(s.target);
            buf.writeDouble(s.length);
            buf.writeDouble(s.reach);
            buf.writeBoolean(s.draws);
        }, buf -> new Sync(buf.readVarInt(), buf.readUtf(), buf.readVec3(), buf.readVarInt(), buf.readDouble(),
                buf.readDouble(), buf.readBoolean()));

        static Sync of(Player holder, Line line) {
            return line == null ? new Sync(holder.getId(), "", Vec3.ZERO, -1, 0, 0, false)
                    : new Sync(holder.getId(), line.hook().id(), line.anchor(), line.target(), line.length(), line.reach(), line.draws());
        }

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Client to server: the thrower let go (jump, or the sling's own release). */
    public record Release() implements CustomPacketPayload {
        public static final Type<Release> TYPE = new Type<>(Gadgets.id("line_release"));
        public static final StreamCodec<FriendlyByteBuf, Release> CODEC = StreamCodec.unit(new Release());

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    private static final Map<UUID, Line> LINES = new ConcurrentHashMap<>();

    private Lines() {}

    static void init(IEventBus modBus) {
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1")
                .playToClient(Sync.TYPE, Sync.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> ClientLines.set(msg)))
                .playToServer(Release.TYPE, Release.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer p) release(p);
                })));
        IEventBus game = NeoForge.EVENT_BUS;
        game.addListener(Lines::tick);
        game.addListener((PlayerEvent.StartTracking e) -> {
            if (e.getTarget() instanceof ServerPlayer holder && e.getEntity() instanceof ServerPlayer watcher) {
                Line line = LINES.get(holder.getUUID());
                if (line != null) PacketDistributor.sendToPlayer(watcher, Sync.of(holder, line));
            }
        });
        game.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> LINES.remove(e.getEntity().getUUID()));
        game.addListener((PlayerEvent.PlayerChangedDimensionEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p) release(p);
        });
        game.addListener((ServerStoppedEvent e) -> LINES.clear());
    }

    /** The player's line, or null. */
    public static Line of(Player p) { return LINES.get(p.getUUID()); }

    /** The hook's use key: lets go of a held line, or throws one. */
    static void use(ServerPlayer p, HookItem item) {
        if (LINES.containsKey(p.getUUID())) {
            release(p);
            return;
        }
        if (p.getCooldowns().isOnCooldown(item)) return;
        p.getCooldowns().addCooldown(item, COOLDOWN);
        Line line = cast(p, item.hook());
        if (line == null) {
            p.level().playSound(null, p.blockPosition(), SoundEvents.FISHING_BOBBER_THROW, SoundSource.PLAYERS, 0.5f, 0.6f);
            return;
        }
        LINES.put(p.getUUID(), line);
        p.level().playSound(null, BlockPos.containing(line.anchor()), SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 0.8f, 1.3f);
        send(p, line);
    }

    /** How much line this thrower has for this hook: more with Agility (#824). */
    public static double reach(ServerPlayer p, Hooks.Hook hook) {
        int agility = p instanceof FakePlayer ? 50 : ExileXp.of(p).level(Skill.AGILITY);
        return AgilityRules.grappleReach(hook.reach(), agility);
    }

    /** Where a hook thrown now would hold, or null when it would find nothing. */
    public static Line cast(ServerPlayer p, Hooks.Hook hook) {
        double reach = reach(p, hook);
        Vec3 eye = p.getEyePosition();
        Vec3 end = eye.add(p.getLookAngle().scale(reach));
        BlockHitResult block = p.level().clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        Vec3 stop = block.getType() == HitResult.Type.MISS ? end : block.getLocation();
        if (hook.verb() == Hooks.Verb.CATCH) {
            EntityHitResult hit = ProjectileUtil.getEntityHitResult(p.level(), p, eye, stop, new AABB(eye, stop).inflate(1.0),
                    e -> e instanceof LivingEntity && e.isAlive() && !e.isSpectator() && e.isPickable());
            if (hit != null) {
                Entity caught = hit.getEntity();
                boolean comes = Hooks.comes(caught.getBbWidth(), caught.getBbHeight(), p.getBbWidth(), p.getBbHeight());
                Vec3 at = caught.position().add(0, caught.getBbHeight() / 2, 0);
                return new Line(hook, at, caught.getId(), tie(p).distanceTo(at), reach, !comes, null);
            }
        }
        if (block.getType() != HitResult.Type.MISS) {
            return new Line(hook, stop, -1, tie(p).distanceTo(stop), reach, true, block.getBlockPos());
        }
        return hook.verb() == Hooks.Verb.AIR ? new Line(hook, end, -1, tie(p).distanceTo(end), reach, true, null) : null;
    }

    /** Where the line ties to its thrower: the middle of the body. Either side. */
    public static Vec3 tie(Entity holder) { return holder.position().add(0, holder.getBbHeight() * 0.6, 0); }

    /** Lets go of the player's line, if they hold one. */
    public static void release(ServerPlayer p) {
        if (LINES.remove(p.getUUID()) != null) send(p, null);
    }

    private static void send(ServerPlayer p, Line line) {
        if (p instanceof FakePlayer) return;
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, Sync.of(p, line));
    }

    private static void tick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        Line line = LINES.get(p.getUUID());
        if (line != null && !hold(p, line)) release(p);
    }

    /** One tick of a held line: false when it breaks. A caught creature that comes is drawn in here. */
    static boolean hold(ServerPlayer p, Line line) {
        if (!p.isAlive() || p.isSpectator() || !holds(p, line.hook())) return false;
        Vec3 anchor = line.anchor();
        if (line.block() != null && p.level().getBlockState(line.block()).getCollisionShape(p.level(), line.block()).isEmpty()) return false;
        if (line.target() >= 0) {
            Entity caught = p.level().getEntity(line.target());
            if (caught == null || !caught.isAlive()) return false;
            anchor = caught.position().add(0, caught.getBbHeight() / 2, 0);
            if (!line.draws()) {
                Vec3 to = tie(p).subtract(anchor);
                if (to.length() < 2.0) return false;   // it has come: the hook lets it go at your feet
                caught.setDeltaMovement(to.normalize().scale(line.hook().speed()));
                caught.hurtMarked = true;
                caught.resetFallDistance();
            }
        }
        if (tie(p).distanceTo(anchor) > line.reach() * Hooks.BREAK) return false;
        p.resetFallDistance();
        return true;
    }

    /** Whether the player has this hook in a hand. */
    static boolean holds(Player p, Hooks.Hook hook) {
        return p.getMainHandItem().getItem() instanceof HookItem a && a.hook() == hook
                || p.getOffhandItem().getItem() instanceof HookItem b && b.hook() == hook;
    }
}
