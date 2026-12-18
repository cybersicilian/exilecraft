package com.cybersicilian.exile_core.gadget;

import com.cybersicilian.exile.rules.gadget.Jetpacks;
import com.cybersicilian.exile.rules.gadget.V;
import com.cybersicilian.exile.rules.gadget.Wings;
import com.cybersicilian.exile_core.gear.ChargeCells;
import com.cybersicilian.exile_core.inventory.BackSlot;
import com.cybersicilian.exile_core.stamina.Stamina;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * The server's side of wings and jetpacks. A player's own client moves them (as it does every step they take) and
 * says what its wings or pack are doing ({@link Mode}); the server checks the claim against what is worn, charges for
 * it (stamina for wings, fuel for packs), keeps the fall from counting and does each verb's work in the world
 * (sparks, sound, smoke). A blast ({@link Jetpacks.Verb#BURST}) is the one push the server gives itself.
 */
public final class Aloft {
    /** Client to server: what the wearer's wings or pack do now ({@link Wings.Mode}'s ordinal). */
    public record Mode(int mode) implements CustomPacketPayload {
        public static final Type<Mode> TYPE = new Type<>(Gadgets.id("aloft_mode"));
        public static final StreamCodec<FriendlyByteBuf, Mode> CODEC =
                StreamCodec.of((buf, m) -> buf.writeByte(m.mode), buf -> new Mode(buf.readByte()));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Client to server: jump pressed in the air with a blast pack worn. */
    public record Burst() implements CustomPacketPayload {
        public static final Type<Burst> TYPE = new Type<>(Gadgets.id("aloft_burst"));
        public static final StreamCodec<FriendlyByteBuf, Burst> CODEC = StreamCodec.unit(new Burst());

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** One wearer in the air: what they do, for how many ticks, and when their pack may next blast. */
    private static final class State {
        Wings.Mode mode = Wings.Mode.NONE;
        int ticks;
        long nextBurst;
    }

    private static final Map<UUID, State> STATES = new ConcurrentHashMap<>();

    private Aloft() {}

    static void init(IEventBus modBus) {
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1")
                .playToServer(Mode.TYPE, Mode.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer p) claim(p, msg.mode());
                }))
                .playToServer(Burst.TYPE, Burst.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer p) burst(p);
                })));
        IEventBus game = NeoForge.EVENT_BUS;
        game.addListener(Aloft::tick);
        game.addListener(Aloft::fall);
        game.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> STATES.remove(e.getEntity().getUUID()));
        game.addListener((ServerStoppedEvent e) -> STATES.clear());
    }

    /**
     * The wings or pack the entity wears: what is on its back, or failing that on its chest (where nothing puts one
     * in play, but a test without the accessory mod can). Empty when it wears neither. Either side; the live stack.
     */
    public static ItemStack worn(LivingEntity who) {
        ItemStack back = BackSlot.get(who);
        if (back.getItem() instanceof WingItem || back.getItem() instanceof JetpackItem) return back;
        ItemStack chest = who.getItemBySlot(EquipmentSlot.CHEST);
        return chest.getItem() instanceof WingItem || chest.getItem() instanceof JetpackItem ? chest : ItemStack.EMPTY;
    }

    /** The wings the entity wears, or null. Either side. */
    public static Wings.Wing wings(LivingEntity who) {
        return worn(who).getItem() instanceof WingItem w ? w.wing() : null;
    }

    /** The jetpack the entity wears, or null. Either side. */
    public static Jetpacks.Pack pack(LivingEntity who) {
        return worn(who).getItem() instanceof JetpackItem j ? j.pack() : null;
    }

    /** Whether a body in this state can use wings or a pack at all. Either side. */
    public static boolean free(Player p) {
        return p.isAlive() && !p.isSpectator() && !p.onGround() && !p.isInWaterOrBubble() && !p.isInLava()
                && !p.isPassenger() && !p.isFallFlying() && !p.getAbilities().flying && !p.onClimbable() && !p.isSleeping();
    }

    /** What the wearer's wings or pack do now, as the server has it. */
    public static Wings.Mode mode(ServerPlayer p) {
        State s = STATES.get(p.getUUID());
        return s == null ? Wings.Mode.NONE : s.mode;
    }

    /** Takes the client's word for what the wearer does, if what they wear can do it. */
    public static void claim(ServerPlayer p, int ordinal) {
        Wings.Mode[] all = Wings.Mode.values();
        Wings.Mode mode = ordinal < 0 || ordinal >= all.length ? Wings.Mode.NONE : all[ordinal];
        Wings.Wing wing = wings(p);
        Jetpacks.Pack pack = pack(p);
        boolean can = wing != null ? Wings.allows(wing, mode)
                : pack != null && pack.verb() != Jetpacks.Verb.BURST && mode == Wings.Mode.CLIMB;
        State s = STATES.computeIfAbsent(p.getUUID(), id -> new State());
        Wings.Mode next = can ? mode : Wings.Mode.NONE;
        if (next != s.mode) s.ticks = 0;
        s.mode = next;
    }

    private static void tick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        State s = STATES.get(p.getUUID());
        if (s == null || s.mode == Wings.Mode.NONE) return;
        step(p, s);
    }

    /** One tick of whatever the player's wings or pack do, as the tick event runs it (a test's fake player has none). */
    static void tickOnce(ServerPlayer p) {
        State s = STATES.get(p.getUUID());
        if (s != null && s.mode != Wings.Mode.NONE) step(p, s);
    }

    /** One tick aloft: stop what can't go on, charge for what does, and do its work. */
    static void step(ServerPlayer p, State s) {
        Wings.Wing wing = wings(p);
        Jetpacks.Pack pack = pack(p);
        if ((wing == null && pack == null) || !free(p)) {
            s.mode = Wings.Mode.NONE;
            return;
        }
        s.ticks++;
        p.resetFallDistance();
        ServerLevel level = p.serverLevel();
        if (wing != null) {
            boolean rain = level.isRainingAt(p.blockPosition());
            int light = level.getMaxLocalRawBrightness(p.blockPosition());
            float cost = Wings.tickCost(wing, s.mode, light, rain);
            if (cost > 0) {
                if (Stamina.get(p) < cost) {
                    // out of breath: a climb or a hover becomes a glide, which the client has seen too
                    s.mode = Wings.Mode.GLIDE;
                    return;
                }
                Stamina.spend(p, cost);
            }
            if (s.mode == Wings.Mode.CLIMB && s.ticks % 8 == 1) {
                sound(p, SoundEvents.ENDER_DRAGON_FLAP, 0.25f, 1.5f);
                if (wing.verb() == Wings.Verb.SPARKS) sparks(p);
            }
            return;
        }
        if (!burn(p, pack, s.ticks % 20 == 1 ? 1 : 0)) {
            s.mode = Wings.Mode.NONE;
            return;
        }
        if (s.ticks % 2 == 0) {
            smoke(p, pack.verb() == Jetpacks.Verb.VECTOR ? ParticleTypes.ELECTRIC_SPARK : ParticleTypes.CLOUD, 2);
        }
        if (s.ticks % 10 == 1) {
            sound(p, pack.verb() == Jetpacks.Verb.VECTOR ? SoundEvents.BEACON_AMBIENT : SoundEvents.FIRE_EXTINGUISH, 0.3f, 1.2f);
        }
    }

    /**
     * Takes {@code units} of fuel from the worn pack, topping it up from what the wearer carries when it runs dry.
     * False when there is none left to take ({@code units} 0 asks only whether the pack can go on).
     */
    static boolean burn(ServerPlayer p, Jetpacks.Pack pack, int units) {
        ItemStack worn = worn(p);
        if (p.getAbilities().instabuild) return true;
        int fuel = JetpackItem.fuel(worn);
        if (fuel < Math.max(1, units)) fuel = refuel(p, pack, worn);
        if (fuel < Math.max(1, units)) return false;
        if (units > 0) JetpackItem.setFuel(worn, fuel - units);
        return true;
    }

    /** Feeds the pack one piece of its fuel from the bag (the arc pack: one shot's charge from a carried cell). */
    static int refuel(ServerPlayer p, Jetpacks.Pack pack, ItemStack worn) {
        int fuel = JetpackItem.fuel(worn);
        if (Jetpacks.room(pack, fuel) < 1) return fuel;
        boolean fed = false;
        if (pack.verb() == Jetpacks.Verb.VECTOR) {
            fed = ChargeCells.spend(p, 1) > 0;
        } else {
            var bag = p.getInventory();
            for (int i = 0; i < bag.getContainerSize() && !fed; i++) {
                ItemStack s = bag.getItem(i);
                if (s.is(Gadgets.fuel(pack))) {
                    s.shrink(1);
                    fed = true;
                }
            }
        }
        if (fed) {
            fuel = Jetpacks.refuel(pack, fuel, 1);
            JetpackItem.setFuel(worn, fuel);
        }
        return fuel;
    }

    /** Whether the wearer's pack has fuel or something to make it from. Either side (the client's bag is its own). */
    public static boolean fuelled(Player p, Jetpacks.Pack pack) {
        if (p.getAbilities().instabuild || JetpackItem.fuel(worn(p)) > 0) return true;
        if (pack.verb() == Jetpacks.Verb.VECTOR) return ChargeCells.rounds(p) > 0;
        return p.getInventory().contains(Gadgets.fuel(pack));
    }

    /** A blast pack's one push: up at the blast's speed, for one unit of fuel, no sooner than its cooldown. */
    public static boolean burst(ServerPlayer p) {
        Jetpacks.Pack pack = pack(p);
        if (pack == null || pack.verb() != Jetpacks.Verb.BURST || !free(p)) return false;
        State s = STATES.computeIfAbsent(p.getUUID(), id -> new State());
        long now = p.level().getGameTime();
        if (now < s.nextBurst || !burn(p, pack, 1)) return false;
        s.nextBurst = now + Jetpacks.BURST_COOLDOWN;
        Vec3 v = p.getDeltaMovement();
        V after = Jetpacks.burst(pack, new V(v.x, v.y, v.z));
        p.setDeltaMovement(after.x(), after.y(), after.z());
        p.hurtMarked = true;
        p.resetFallDistance();
        smoke(p, ParticleTypes.LARGE_SMOKE, 12);
        sound(p, SoundEvents.GENERIC_EXPLODE.value(), 0.5f, 1.6f);
        return true;
    }

    /** {@link Wings.Verb#SOFT}: no fall harms the wearer. */
    private static void fall(LivingFallEvent e) {
        Wings.Wing wing = wings(e.getEntity());
        if (wing != null && wing.verb() == Wings.Verb.SOFT) e.setCanceled(true);
    }

    /** {@link Wings.Verb#SPARKS}: what stands under a beat catches fire. */
    static void sparks(ServerPlayer p) {
        AABB under = new AABB(p.getX() - 1.5, p.getY() - Wings.SPARK_DEPTH, p.getZ() - 1.5, p.getX() + 1.5, p.getY(), p.getZ() + 1.5);
        for (LivingEntity foe : p.level().getEntitiesOfClass(LivingEntity.class, under, f -> f != p && f.isAlive() && !f.isAlliedTo(p))) {
            foe.igniteForSeconds(Wings.SPARK_SECONDS);
        }
        p.serverLevel().sendParticles(ParticleTypes.FLAME, p.getX(), p.getY() - 0.4, p.getZ(), 10, 0.5, 0.6, 0.5, 0.02);
    }

    private static void smoke(ServerPlayer p, SimpleParticleType type, int count) {
        Vec3 back = p.position().add(p.getLookAngle().multiply(-0.35, 0, -0.35)).add(0, 0.9, 0);
        p.serverLevel().sendParticles(type, back.x, back.y, back.z, count, 0.12, 0.15, 0.12, 0.02);
    }

    private static void sound(ServerPlayer p, SoundEvent sound, float volume, float pitch) {
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), sound, SoundSource.PLAYERS, volume, pitch);
    }
}
