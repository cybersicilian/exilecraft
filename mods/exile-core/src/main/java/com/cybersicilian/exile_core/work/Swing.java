package com.cybersicilian.exile_core.work;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.work.Cadence;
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
import net.minecraft.network.codec.ByteBufCodecs;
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
 * <p>The striker sees a ring close on the station's dial over one tempo ({@code work/client/SwingRing}): a stroke as it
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

    /** Server to client, the striker alone: close a ring on {@code pos} over {@code ticks}; {@code depth} is its metal. */
    public record Ring(BlockPos pos, int ticks, byte depth, boolean timed) implements CustomPacketPayload {
        public static final Type<Ring> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "swing_ring"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Ring> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Ring::pos, ByteBufCodecs.VAR_INT, Ring::ticks,
                ByteBufCodecs.BYTE, Ring::depth, ByteBufCodecs.BOOL, Ring::timed, Ring::new);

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
        Beats.beat(who, verb, family);
        ServerPlayer player = who.asPlayer().filter(p -> !(p instanceof FakePlayer)).orElse(null);
        return player == null ? 1 : swing(player, who, pos, tempo, skill);
    }

    /** The swing of a body that has one; {@code SwingGameTest} calls it with a fake player. */
    static int swing(ServerPlayer player, Worker who, BlockPos pos, int tempo, @Nullable Skill skill) {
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
        boolean timed = was.cadence().inTime(now, tempo, window);
        Cadence is = was.cadence().stroke(now, tempo, window);
        int plain = is.depth() > 0 ? 0 : was.plain() + 1;
        HELD.put(player.getUUID(), new Held(at, is, plain));
        if (plain == LESSON) ExileHints.fire(player, HINT, level.getBlockState(pos), pos);
        // the ring starts on the client half a round trip late and the answer comes back as late again
        int lag = player.connection == null ? 0 : player.connection.latency() / 50;
        ToClient.send(player, new Ring(pos, Math.max(tempo / 2, tempo - lag), (byte) is.depth(), timed));
        if (timed) sound(level, pos, was.cadence().depth(), is.depth());
        return is.worth(tempo);
    }

    /** A soft thump for a stroke in time; a chime and gold motes when the swing is found, and again when it is full. */
    private static void sound(ServerLevel level, BlockPos pos, int was, int is) {
        level.playSound(null, pos, SoundEvents.NOTE_BLOCK_BASEDRUM.value(), SoundSource.BLOCKS, 0.25f, 0.8f + 0.1f * is);
        if (is <= was) return;
        level.playSound(null, pos, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, 0.35f, is > 1 ? 1.5f : 1.0f);
        level.sendParticles(ParticleTypes.WAX_ON, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 3 * is, 0.3, 0.15, 0.3, 0.5);
    }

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
