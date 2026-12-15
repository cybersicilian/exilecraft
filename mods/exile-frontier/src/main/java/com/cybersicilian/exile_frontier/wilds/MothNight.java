package com.cybersicilian.exile_frontier.wilds;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * <b>Moth Night</b> (docs/plans/mob-rosters.md, Act 0's event; #3521): on a moonless night a camp with
 * {@link #FIRES} or more lit campfires within {@link #CAMP} blocks of a player draws a cloud of Cindermoths, with the
 * Duskwings behind them. It is the first "hold the light" lesson and needs no wall: the moths go for the fires, not
 * for the player, and the Duskwings dive only at whoever is left standing in the dark when the fires go out.
 *
 * <p>The Overworld is looked at every {@link #LOOK} ticks while it is night and the moon is new. A player's camp is
 * visited at most once every {@link #REST} ticks, by {@link #MOTHS} Cindermoths and {@link #WINGS} Duskwings that
 * arrive in the air {@link #NEAR} to {@link #FAR} blocks off, and never while {@link #CROWD} moths are already about.
 * No message is shown: the tell is a flutter of wings from where they come. Peaceful worlds and worlds with mob
 * spawning off have no Moth Night. A camp with two fires, or lanterns and torches only, draws none.
 */
public final class MothNight {
    static final int LOOK = 200, REST = 2400, FIRES = 3, CAMP = 12, MOTHS = 6, WINGS = 2, NEAR = 16, FAR = 24, CROWD = 8;
    private static final Map<UUID, Long> VISITED = new HashMap<>();

    private MothNight() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(MothNight::onTick);
    }

    /** Whether this is a moonless night in {@code level}. */
    static boolean moonless(Level level) {
        return level.isNight() && level.getMoonPhase() == 4;
    }

    /** Lit campfires within {@link #CAMP} blocks of {@code at} on the flat and four up or down. */
    static int fires(Level level, BlockPos at) {
        int lit = 0;
        for (BlockPos pos : BlockPos.betweenClosed(at.offset(-CAMP, -4, -CAMP), at.offset(CAMP, 4, CAMP))) {
            BlockState state = level.getBlockState(pos);
            if (state.is(BlockTags.CAMPFIRES) && state.hasProperty(CampfireBlock.LIT) && state.getValue(CampfireBlock.LIT)) lit++;
        }
        return lit;
    }

    private static void onTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) return;
        if (level.getGameTime() % LOOK != 0 || !moonless(level)) return;
        if (level.getDifficulty() == Difficulty.PEACEFUL || !level.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING)) return;
        long now = level.getGameTime();
        VISITED.values().removeIf(then -> now - then > REST * 4L);
        for (ServerPlayer player : level.players()) {
            if (player.isSpectator() || now - VISITED.getOrDefault(player.getUUID(), -(long) REST) < REST) continue;
            if (fires(level, player.blockPosition()) < FIRES) continue;
            if (level.getEntitiesOfClass(MothEntity.class, player.getBoundingBox().inflate(FAR * 2.0)).size() >= CROWD) continue;
            VISITED.put(player.getUUID(), now);
            visit(level, player.blockPosition());
        }
    }

    /** The cloud arrives round the camp at {@code camp}. Returns how many came. */
    static int visit(ServerLevel level, BlockPos camp) {
        RandomSource random = level.random;
        double from = random.nextDouble() * Math.PI * 2.0; // they come from one side, as a cloud does
        int came = 0;
        for (int i = 0; i < MOTHS + WINGS; i++) {
            double turn = from + (random.nextDouble() - 0.5) * 0.8;
            int far = NEAR + random.nextInt(FAR - NEAR + 1);
            int x = camp.getX() + (int) Math.round(Math.cos(turn) * far), z = camp.getZ() + (int) Math.round(Math.sin(turn) * far);
            BlockPos at = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) + 3 + random.nextInt(4), z);
            if (!level.isLoaded(at) || !level.getBlockState(at).isAir()) continue;
            EntityType<MothEntity> kind = i < MOTHS ? LandfallFauna.CINDERMOTH.get() : LandfallFauna.DUSKWING.get();
            if (kind.spawn(level, at, MobSpawnType.EVENT) != null) came++;
            if (i == 0) level.playSound(null, at, SoundEvents.BAT_TAKEOFF, SoundSource.HOSTILE, 3.0F, 0.6F);
        }
        return came;
    }
}
