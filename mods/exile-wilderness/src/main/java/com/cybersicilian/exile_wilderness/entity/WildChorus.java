package com.cybersicilian.exile_wilderness.entity;

import com.cybersicilian.exile.rules.wild.WildVoices;
import com.cybersicilian.exile_core.sky.LocalSky;
import com.cybersicilian.exile_core.world.RoomClimates;
import com.cybersicilian.exile_wilderness.ExileWilderness;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * The wild's choruses, heard with no creature behind them: birdsong from the trees at the local dawn, crickets from the
 * grass on warm nights, cicadas from the leaves on hot days. The server
 * chooses, because it knows the sun over the place ({@link LocalSky}) and its climate, and sends each player a sound
 * at a spot near them. Which birds sing is the biome's: those whose home it is ({@link WildBird.Kind#home}).
 */
public final class WildChorus {
    private static final int EVERY = 20, REACH = 24;

    private WildChorus() {}

    public static void onPlayerTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer player) || (player.tickCount + player.getId()) % EVERY != 0) return;
        ServerLevel level = player.serverLevel();
        if (!level.dimensionType().hasSkyLight() || player.isSpectator()) return;
        RandomSource random = player.getRandom();
        BlockPos at = player.blockPosition();
        double time = timeOfDay(level, at);
        if (random.nextFloat() < 0.6F * WildVoices.dawn(time)) dawn(player, level, random);
        if (WildVoices.night(time) || WildVoices.day(time)) insects(player, level, random, time);
    }

    /** The sun's place over {@code pos}, or the world clock's where the sun is not local. */
    public static double timeOfDay(ServerLevel level, BlockPos pos) {
        double t = LocalSky.timeOfDayAt(level, pos.getX(), pos.getZ());
        return Double.isNaN(t) ? level.getTimeOfDay(1.0F) : t;
    }

    /** The birds whose song belongs to a biome's dawn. */
    public static List<WildBird.Kind> singers(Holder<Biome> biome) {
        return Stream.of(WildBird.Kind.values()).filter(k -> biome.is(k.home)).toList();
    }

    private static void dawn(ServerPlayer player, ServerLevel level, RandomSource random) {
        BlockPos perch = spot(player, level, random, Heightmap.Types.MOTION_BLOCKING);
        if (perch == null) return;
        List<WildBird.Kind> birds = singers(level.getBiome(perch));
        if (birds.isEmpty()) return;
        play(player, perch, birds.get(random.nextInt(birds.size())).voice.get(), 0.8F, random);
    }

    /** Crickets in the grass on a warm night, more of them heard the warmer it is; cicadas in the leaves on a hot day. */
    private static void insects(ServerPlayer player, ServerLevel level, RandomSource random, double time) {
        boolean night = WildVoices.night(time);
        BlockPos at = spot(player, level, random, night ? Heightmap.Types.MOTION_BLOCKING_NO_LEAVES : Heightmap.Types.MOTION_BLOCKING);
        if (at == null) return;
        BlockState ground = level.getBlockState(at.below());
        if (night ? !ground.is(Blocks.GRASS_BLOCK) : !ground.is(BlockTags.LEAVES)) return;
        WildInsect.Kind kind = night ? WildInsect.Kind.CRICKET : WildInsect.Kind.CICADA;
        if (!level.getBiome(at).is(home(kind))) return;
        double celsius = RoomClimates.outdoor(level, at).tempC();
        if (night) {
            if (random.nextFloat() < WildVoices.cricketChirpsPerMinute(celsius) / 200) play(player, at, WildSounds.CRICKET.get(), 0.4F, random);
        } else if (WildVoices.cicadas(time, celsius) && random.nextInt(8) == 0) {
            play(player, at, WildSounds.CICADA.get(), 0.4F, random);
        }
    }

    /** The biomes an insect lives in: its spawns and its part in a chorus read the same tag. */
    static TagKey<Biome> home(WildInsect.Kind kind) {
        return TagKey.create(Registries.BIOME, ExileWilderness.id("spawns/" + kind.id()));
    }

    /** A loaded column's top near the player, or null when they are not near the surface there. */
    private static BlockPos spot(ServerPlayer player, ServerLevel level, RandomSource random, Heightmap.Types top) {
        BlockPos p = player.blockPosition().offset(random.nextInt(2 * REACH + 1) - REACH, 0, random.nextInt(2 * REACH + 1) - REACH);
        if (!level.isLoaded(p)) return null;
        BlockPos on = level.getHeightmapPos(top, p);
        return Math.abs(on.getY() - player.getBlockY()) > REACH ? null : on;
    }

    private static void play(ServerPlayer player, BlockPos at, SoundEvent sound, float volume, RandomSource random) {
        play(player, at, sound, volume, 0.95F + 0.1F * random.nextFloat());
    }

    /** A sound at a spot that this player alone hears. */
    static void play(ServerPlayer player, BlockPos at, SoundEvent sound, float volume, float pitch) {
        player.connection.send(new ClientboundSoundPacket(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(sound), SoundSource.AMBIENT,
                at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, volume, pitch, player.getRandom().nextLong()));
    }
}
