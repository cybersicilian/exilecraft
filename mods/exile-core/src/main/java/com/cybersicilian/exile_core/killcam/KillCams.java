package com.cybersicilian.exile_core.killcam;

import com.cybersicilian.exile.rules.killcam.KillShot;
import com.cybersicilian.exile.rules.killcam.KillShot.Blow;
import com.cybersicilian.exile.rules.killcam.KillShot.Feat;
import com.cybersicilian.exile.rules.killcam.KillShot.Verdict;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.net.ToClient;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.commands.Commands;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * Kill shots (Exile Core): the server reads every killing blow a player lands, scores it with {@link KillShot}, and
 * sends the remarkable ones to that player, whose client may show a kill cam ({@code killcam/client}). The blow's
 * facts are taken as it lands ({@link LivingDamageEvent.Pre}, the final damage, the victim's health before it, where
 * a projectile struck) and judged when the victim really dies, so a totem or a cancelled death shows nothing.
 * No kill shot is sent while another mob is still hunting the killer: the cam never takes the view mid-fight, so a
 * streak is shown on the kill that ends it. Other mods can {@link #listen} to kill shots (a chronicle, a title).
 */
public final class KillCams {
    /** A mob this close that is targeting the killer means the fight is not over. */
    static final double DANGER_RANGE = 16.0;

    private static final Map<Integer, Pending> PENDING = new HashMap<>();
    private static final Map<UUID, KillShot.Streak> STREAKS = new HashMap<>();
    private static final List<BiConsumer<ServerPlayer, Shot>> LISTENERS = new ArrayList<>();
    /** Victims whose death plays a scene of its own instead of the cam (a boss's fall), registered by {@link #replaced}. */
    private static final List<Predicate<LivingEntity>> REPLACED = new ArrayList<>();
    /** Set by the client at setup; does nothing on a dedicated server. */
    private static Consumer<Shot> onClient = s -> {};

    private KillCams() {}

    /** The facts of a killing blow, taken before it lands. */
    record Pending(float healthBefore, boolean headshot, boolean airborne) {}

    /**
     * Server to client: a kill shot. {@code feats} is a bit per {@link Feat} ordinal; the position and height frame
     * the victim even after its body is gone.
     */
    public record Shot(int victimId, Vec3 at, float height, int score, Feat headline, int feats, float distance,
            int streak, Component victim, boolean preview) implements CustomPacketPayload {
        public static final Type<Shot> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "kill_shot"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Shot> CODEC = StreamCodec.of(Shot::write, Shot::read);

        public boolean has(Feat f) { return (feats & (1 << f.ordinal())) != 0; }

        /** The verdict this shot carries, rebuilt for {@link KillShot#due}. */
        public Verdict verdict() {
            List<Feat> list = new ArrayList<>();
            list.add(headline);
            for (Feat f : Feat.values()) if (f != headline && has(f)) list.add(f);
            return new Verdict(score, headline, List.copyOf(list));
        }

        private static void write(RegistryFriendlyByteBuf buf, Shot s) {
            buf.writeVarInt(s.victimId);
            buf.writeDouble(s.at.x);
            buf.writeDouble(s.at.y);
            buf.writeDouble(s.at.z);
            buf.writeFloat(s.height);
            buf.writeVarInt(s.score);
            buf.writeEnum(s.headline);
            buf.writeVarInt(s.feats);
            buf.writeFloat(s.distance);
            buf.writeVarInt(s.streak);
            ComponentSerialization.TRUSTED_STREAM_CODEC.encode(buf, s.victim);
            buf.writeBoolean(s.preview);
        }

        private static Shot read(RegistryFriendlyByteBuf buf) {
            return new Shot(buf.readVarInt(), new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()),
                    buf.readFloat(), buf.readVarInt(), buf.readEnum(Feat.class), buf.readVarInt(), buf.readFloat(),
                    buf.readVarInt(), ComponentSerialization.TRUSTED_STREAM_CODEC.decode(buf), buf.readBoolean());
        }

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public static void init(IEventBus modBus) {
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1").optional()
                .playToClient(Shot.TYPE, Shot.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> onClient.accept(msg))));
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, KillCams::blow);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, KillCams::died);
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post e) -> PENDING.clear());
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> forgetStreak(e.getEntity().getUUID()));
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> e.getDispatcher().register(Commands.literal("exile")
                .then(Commands.literal("killcam").requires(src -> src.hasPermission(2))
                        .then(Commands.literal("preview").executes(ctx -> preview(ctx.getSource()))))));
    }

    /**
     * Registers victims whose death plays its own scene in place of the cam (#1257: a boss's fall replaces the kill
     * cam's boss shot). Their kill shots are still judged and heard by the listeners; only the cam is not sent.
     */
    public static void replaced(Predicate<LivingEntity> victim) {
        REPLACED.add(victim);
    }

    /**
     * {@code /exile killcam preview}: plays the cam on the nearest living thing within 32 blocks as if it were a long
     * shot, ignoring the cooldown, so the cam can be seen and tuned (and filmed by a lens tour) without a real kill.
     */
    static int preview(net.minecraft.commands.CommandSourceStack source)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        LivingEntity target = player.serverLevel().getNearestEntity(LivingEntity.class, TargetingConditions.forNonCombat()
                .ignoreLineOfSight(), player, player.getX(), player.getY(), player.getZ(), player.getBoundingBox().inflate(32));
        if (target == null) {
            source.sendFailure(Component.translatable("exile_core.killcam.preview.none"));
            return 0;
        }
        int feats = 1 << Feat.LONG_SHOT.ordinal() | 1 << Feat.HEADSHOT.ordinal();
        ToClient.send(player, new Shot(target.getId(), target.position(), target.getBbHeight(), 99,
                Feat.LONG_SHOT, feats, player.distanceTo(target), 1, target.getDisplayName(), true));
        return 1;
    }

    /** Called with every kill shot a player lands, on the server thread. */
    public static void listen(BiConsumer<ServerPlayer, Shot> listener) {
        LISTENERS.add(listener);
    }

    /** The client's handler for kill shots sent to it. */
    public static void onClient(Consumer<Shot> handler) {
        onClient = handler;
    }

    static void blow(LivingDamageEvent.Pre event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide() || !(event.getSource().getEntity() instanceof ServerPlayer player)) return;
        if (event.getNewDamage() < victim.getHealth()) return;
        PENDING.put(victim.getId(), new Pending(victim.getHealth(), headshot(victim, event.getSource()), airborne(player)));
    }

    static void died(LivingDeathEvent event) {
        if (event.isCanceled() || event.getEntity().level().isClientSide()) return;
        if (!(event.getSource().getEntity() instanceof ServerPlayer player) || player == event.getEntity()) return;
        if (player instanceof FakePlayer) return;   // a deployer's sword or a turret is no one's spectacle
        shoot(player, event.getEntity(), event.getSource());
    }

    /** Drops a player's kill streak (they logged out; a test starts its player afresh). */
    static void forgetStreak(UUID player) { STREAKS.remove(player); }

    /** Judges a player's kill and tells the listeners when it is a kill shot, which it returns. */
    static Optional<Shot> shoot(ServerPlayer player, LivingEntity victim, DamageSource source) {
        Pending pending = PENDING.remove(victim.getId());
        long now = player.serverLevel().getGameTime();
        KillShot.Streak streak = STREAKS.computeIfAbsent(player.getUUID(), id -> new KillShot.Streak());
        int count = victim instanceof Enemy ? streak.kill(now) : streak.current(now);
        Optional<Shot> shot = judge(player, victim, source, pending, count);
        if (shot.isEmpty() || inDanger(player, victim)) return Optional.empty();
        for (BiConsumer<ServerPlayer, Shot> l : LISTENERS) l.accept(player, shot.get());
        if (REPLACED.stream().noneMatch(r -> r.test(victim))) ToClient.send(player, shot.get());
        return shot;
    }

    /** Scores one killing blow; empty when it is not a kill shot. */
    static Optional<Shot> judge(ServerPlayer player, LivingEntity victim, DamageSource source, Pending pending, int streak) {
        boolean projectile = source.getDirectEntity() instanceof Projectile;
        float max = victim.getMaxHealth();
        boolean oneBlow = pending != null && pending.healthBefore() >= max * 0.99F;
        double distance = player.distanceTo(victim);
        Blow blow = new Blow(victim.getType().is(Tags.EntityTypes.BOSSES), projectile, distance,
                pending != null ? pending.headshot() : headshot(victim, source), oneBlow, max, streak,
                pending != null ? pending.airborne() : airborne(player));
        Verdict v = KillShot.judge(blow);
        if (!v.isKillShot()) return Optional.empty();
        int feats = 0;
        for (Feat f : v.feats()) feats |= 1 << f.ordinal();
        return Optional.of(new Shot(victim.getId(), victim.position(), victim.getBbHeight(), v.score(), v.headline(),
                feats, (float) distance, streak, victim.getDisplayName(), false));
    }

    /** A projectile that enters the victim's box at or above its eyes struck its head (victims a block or taller). */
    static boolean headshot(LivingEntity victim, DamageSource source) {
        if (!(source.getDirectEntity() instanceof Projectile p) || victim.getBbHeight() < 1.0F) return false;
        Vec3 from = p.position();
        Vec3 to = from.add(p.getDeltaMovement());
        Vec3 hit = victim.getBoundingBox().inflate(0.3).clip(from, to).orElse(from);
        return hit.y >= victim.getEyeY() - 0.15 * victim.getBbHeight();
    }

    static boolean airborne(ServerPlayer player) {
        if (player.onGround() || player.isInWater() || player.onClimbable() || player.isPassenger()) return false;
        return player.isFallFlying() || player.fallDistance >= 3.0F;
    }

    /** True while a mob near the player is hunting them: the fight isn't over, so nothing may take their view. */
    public static boolean hunted(ServerPlayer player) { return inDanger(player, null); }

    static boolean inDanger(ServerPlayer player, LivingEntity victim) {
        return !player.serverLevel().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(DANGER_RANGE),
                m -> m != victim && m.isAlive() && m.getTarget() == player).isEmpty();
    }
}
