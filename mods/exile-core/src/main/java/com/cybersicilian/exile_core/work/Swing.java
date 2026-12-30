package com.cybersicilian.exile_core.work;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.work.Cadence;
import com.cybersicilian.exile.rules.work.Phrase;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.anim.Beats;
import com.cybersicilian.exile_core.anim.WorkBeat;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.hints.ExileHints;
import com.cybersicilian.exile_core.net.ToClient;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * Working in time (docs/station-work.md § Working in time): a counted stroke at a hand station, weighed by how well the
 * player keeps the station's tempo ({@link Cadence}). The station calls {@link #stroke} where it counts a stroke and
 * does that many strokes' work; the body's beat ({@link Beats}) goes out from here too, once a stroke.
 *
 * <p>Each kind of work has its own rhythm ({@link #phrase}), and a phrase struck in time from end to end is worth a stroke
 * more. The striker sees a ring close on the station's dial for each beat ({@code work/client/SwingRing}): a stroke as it
 * touches is in time. Everyone near hears the swing found and filled. Townsfolk, automatons and fake players have no
 * swing: their stroke is worth one.
 */
@EventBusSubscriber(modid = ExileCore.MODID)
public final class Swing {
    /** The hint trigger for a player who has struck {@link #LESSON} times here without finding the swing. */
    public static final String HINT = "exile_core:swing";
    static final int LESSON = 6;
    /** Below this many calories the arms are too tired to hold a swing. */
    static final double TIRED = 10;

    /**
     * Server to client, the striker alone: how the swing at {@code pos} stands after a stroke, and all the client needs
     * to judge the next one itself, so its answer never waits for the server. {@code flourish}: that stroke ended a phrase.
     */
    public record Ring(BlockPos pos, int tempo, int window, Phrase phrase, int run, int beat, Cadence.Hit hit, boolean flourish)
            implements CustomPacketPayload {
        public static final Type<Ring> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "swing_ring"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Ring> CODEC = StreamCodec.of(Ring::write, Ring::read);

        private static void write(RegistryFriendlyByteBuf buf, Ring r) {
            buf.writeBlockPos(r.pos);
            buf.writeVarInt(r.tempo);
            buf.writeVarInt(r.window);
            buf.writeVarInt(r.phrase.ordinal());
            buf.writeVarInt(r.run);
            buf.writeVarInt(r.beat);
            buf.writeEnum(r.hit);
            buf.writeBoolean(r.flourish);
        }

        private static Ring read(RegistryFriendlyByteBuf buf) {
            return new Ring(buf.readBlockPos(), buf.readVarInt(), buf.readVarInt(), Phrase.of(buf.readVarInt()), buf.readVarInt(),
                    buf.readVarInt(), buf.readEnum(Cadence.Hit.class), buf.readBoolean());
        }

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Set by the client ({@code work/client/SwingRing}) so this class never loads client code on a server. */
    public static volatile Consumer<Ring> onRing = r -> {};

    /** A player's swing: where, how it stands, and the strokes since it was last found. */
    private record Held(GlobalPos at, Cadence cadence, int plain) {}

    private static final Map<UUID, Held> HELD = new HashMap<>();

    private Swing() {}

    /** One counted stroke by {@code who} at {@code pos}: shows the body's beat and answers how many strokes it is worth. */
    public static int stroke(Worker who, BlockPos pos, int tempo, @Nullable Skill skill, WorkBeat verb, String family) {
        if (who.unattended()) return 1;
        Beats.beat(who, verb, family);
        ServerPlayer player = who.asPlayer().filter(p -> !(p instanceof FakePlayer)).orElse(null);
        return player == null ? 1 : swing(player, who, pos, tempo, skill, phrase(verb));
    }

    /** The rhythm a verb is worked in. */
    static Phrase phrase(WorkBeat verb) {
        return switch (verb) {
            case STRIKE, TAP -> Phrase.HAMMER;
            case CRANK, GRIND -> Phrase.CRANK;
            case SAW, FILE, PULL, CUT -> Phrase.SAW;
            case STIR, KNEAD -> Phrase.STIR;
            case PUMP -> Phrase.BELLOWS;
            default -> Phrase.EVEN;
        };
    }

    /** The swing of a body that has one; {@code SwingGameTest} calls it with a fake player. */
    static int swing(ServerPlayer player, Worker who, BlockPos pos, int tempo, @Nullable Skill skill, Phrase phrase) {
        ServerLevel level = player.serverLevel();
        GlobalPos at = GlobalPos.of(level.dimension(), pos.immutable());
        Held was = HELD.get(player.getUUID());
        if (was == null || !was.at().equals(at)) was = new Held(at, Cadence.NONE, 0);
        if (who.spends() && ExileXp.of(player).calories().calories() < TIRED) {
            HELD.remove(player.getUUID());
            return 1;
        }
        long now = level.getGameTime();
        int window = Cadence.window(skill == null ? 1 : who.level(skill));
        Cadence.Hit hit = was.cadence().hit(now, tempo, window, phrase);
        boolean flourish = was.cadence().flourish(now, tempo, window, phrase);
        Cadence is = was.cadence().stroke(now, tempo, window, phrase);
        int plain = is.depth() > 0 ? 0 : was.plain() + 1;
        HELD.put(player.getUUID(), new Held(at, is, plain));
        if (plain == LESSON) ExileHints.fire(player, HINT, level.getBlockState(pos), pos);
        ToClient.send(player, new Ring(pos, tempo, window, phrase, is.run(), is.beat(), hit, flourish));
        if (hit.inTime()) sound(player, level, pos, was.cadence(), is, flourish);
        return is.worth(tempo) + (flourish ? 1 : 0);
    }

    /**
     * A soft thump for a stroke in time, a note higher each beat of the phrase (the striker's own client has played it
     * already); a chime and gold motes when the swing is found, when it is full, and for a flourish.
     */
    private static void sound(ServerPlayer striker, ServerLevel level, BlockPos pos, Cadence was, Cadence is, boolean flourish) {
        level.playSound(striker, pos, SoundEvents.NOTE_BLOCK_BASEDRUM.value(), SoundSource.BLOCKS, THUMP, pitch(was.beat()));
        boolean deeper = is.depth() > was.depth();
        if (!deeper && !flourish) return;
        level.playSound(null, pos, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, 0.35f, deeper && is.depth() < 2 ? 1.0f : 1.5f);
        level.sendParticles(ParticleTypes.WAX_ON, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 3 + 2 * is.depth(), 0.3, 0.15, 0.3, 0.5);
    }

    /** How loud a stroke in time thumps. */
    public static final float THUMP = 0.25f;
    private static final int[] STEPS = {0, 4, 7, 12};

    /** The thump's pitch at a beat of the phrase: up a chord, so a whole phrase is heard as one. */
    public static float pitch(int beat) { return 0.8f * (float) Math.pow(2, STEPS[beat % STEPS.length] / 12.0); }

    @SubscribeEvent
    public static void left(PlayerEvent.PlayerLoggedOutEvent e) {
        HELD.remove(e.getEntity().getUUID());
    }

    /** Mod-bus wiring: the ring's packet. */
    @EventBusSubscriber(modid = ExileCore.MODID, bus = EventBusSubscriber.Bus.MOD)
    public static final class Setup {
        private Setup() {}

        @SubscribeEvent
        public static void register(RegisterPayloadHandlersEvent e) {
            e.registrar("1").playToClient(Ring.TYPE, Ring.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> onRing.accept(msg)));
        }
    }
}
