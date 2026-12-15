package com.cybersicilian.exile_frontier.wilds;

import com.cybersicilian.exile_frontier.ExileFrontier;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * What wakes the wild fauna (#2487; docs/inspiration/2026-12-06-mobs-for-scaling.md P4: the player's own work brings
 * them): timber felled near a rootling den, and percussion in deep stone over a stonewasp hive.
 *
 * <p><b>Felling wakes the rootlings.</b> In a {@code exile_frontier:rootling_habitat} biome each log a player breaks
 * has one chance in {@link #DEN_ODDS} of standing over a den. The ground a few blocks off bulges and crumbles for
 * {@link #COME_UP} ticks (the tell), and then the band comes up together: four Rootlings and their Mender. A player
 * wakes no second band for {@link #DEN_REST} ticks.
 *
 * <p><b>Deep drilling wakes the hive.</b> In a {@code exile_frontier:stonewasp_hive} biome, below y {@link #DEEP},
 * every block of stone or ore a player breaks stirs the hive ({@link #stir}); a stir settles again every
 * {@link #SETTLE} ticks the player leaves the rock alone. From {@link #DRIP} stirs the rock drips jelly where it is
 * broken (the warning: stop digging and the hive goes back to sleep). At {@link #SPLIT} stirs a cell behind the
 * broken block swells and drips for {@link #SWELL} ticks and then splits, and {@link #BROOD} grubs pour out of it,
 * unless by then the hole has been sealed (any block put back in it) or there is fire in or beside it: seal or burn
 * the cells.
 *
 * <p>Nothing here is saved: a stir or a band about to come up is forgotten when the server stops.
 */
public final class WildWakes {
    static final int DEN_ODDS = 12, DEN_REST = 6000, COME_UP = 30, BAND = 4;
    static final int DEEP = 0, DRIP = 12, SPLIT = 20, SETTLE = 100, SWELL = 40, BROOD = 8;
    public static final TagKey<Biome> ROOTLING_HABITAT = TagKey.create(Registries.BIOME, ExileFrontier.id("rootling_habitat"));
    public static final TagKey<Biome> STONEWASP_HIVE = TagKey.create(Registries.BIOME, ExileFrontier.id("stonewasp_hive"));

    /** A player's stirring of the hive: how far it has stirred, and when it was last added to. */
    private record Stir(int amount, long at) {}

    /** Something about to come out of the ground at {@code pos} when the level's clock reaches {@code due}. */
    private record Rising(ServerLevel level, BlockPos pos, long due, boolean hive, UUID waker) {}

    private static final Map<UUID, Stir> STIRS = new HashMap<>();
    private static final Map<UUID, Long> DENS = new HashMap<>();
    private static final List<Rising> RISING = new ArrayList<>();

    private WildWakes() {}

    public static void listen() {
        NeoForge.EVENT_BUS.addListener(WildWakes::broken);
        NeoForge.EVENT_BUS.addListener(WildWakes::tick);
    }

    private static void broken(BlockEvent.BreakEvent e) {
        if (!(e.getLevel() instanceof ServerLevel level) || e.isCanceled()) return;
        Player player = e.getPlayer();
        if (player == null || player.isCreative() || player.isSpectator() || !hostile(level)) return;
        BlockPos pos = e.getPos();
        BlockState state = e.getState();
        if (state.is(BlockTags.LOGS) && level.getBiome(pos).is(ROOTLING_HABITAT)) {
            felled(level, pos, player, level.random);
        } else if (pos.getY() < DEEP && (state.is(BlockTags.BASE_STONE_OVERWORLD) || state.is(Tags.Blocks.ORES))
                && level.getBiome(pos).is(STONEWASP_HIVE)) {
            if (stir(player.getUUID(), level.getGameTime()) >= DRIP) drilled(level, pos, player);
        }
    }

    /** Monsters may come: the world is not peaceful and mobs spawn. */
    private static boolean hostile(ServerLevel level) {
        return level.getDifficulty() != Difficulty.PEACEFUL && level.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING);
    }

    private static void felled(ServerLevel level, BlockPos log, Player player, RandomSource random) {
        long now = level.getGameTime();
        Long last = DENS.get(player.getUUID());
        if (last != null && now - last < DEN_REST) return;
        if (random.nextInt(DEN_ODDS) != 0) return;
        BlockPos den = ground(level, log.offset(random.nextInt(9) - 4, 0, random.nextInt(9) - 4));
        if (den == null) return;
        DENS.put(player.getUUID(), now);
        RISING.add(new Rising(level, den, now + COME_UP, false, player.getUUID()));
        level.playSound(null, den, SoundEvents.ROOTED_DIRT_BREAK, SoundSource.HOSTILE, 1.5F, 0.5F);
    }

    /** The nearest standing room on solid ground within three blocks up or down of {@code near}, or null. */
    private static BlockPos ground(ServerLevel level, BlockPos near) {
        for (int dy = 3; dy >= -3; dy--) {
            BlockPos pos = near.above(dy);
            if (level.getBlockState(pos).isAir() && level.getBlockState(pos.above()).isAir()
                    && level.getBlockState(pos.below()).isSolidRender(level, pos.below())) {
                return pos;
            }
        }
        return null;
    }

    /**
     * A player broke deep rock at {@code now}: their stir, after it has settled for the time they left the rock alone
     * and risen by this block. Public for the GameTests.
     */
    public static int stir(UUID player, long now) {
        Stir was = STIRS.get(player);
        int settled = was == null ? 0 : Math.max(0, was.amount() - (int) ((now - was.at()) / SETTLE));
        STIRS.put(player, new Stir(settled + 1, now));
        return settled + 1;
    }

    /** GameTests: forgets a player's stir. */
    public static void settle(UUID player) {
        STIRS.remove(player);
    }

    private static void drilled(ServerLevel level, BlockPos pos, Player player) {
        level.playSound(null, pos, SoundEvents.BEEHIVE_DRIP, SoundSource.HOSTILE, 1.5F, 0.6F);
        level.sendParticles(ParticleTypes.FALLING_HONEY, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 8, 0.3, 0.3, 0.3, 0.0);
        Stir stir = STIRS.get(player.getUUID());
        if (stir == null || stir.amount() < SPLIT) return;
        STIRS.remove(player.getUUID());
        RISING.add(new Rising(level, pos.immutable(), level.getGameTime() + SWELL, true, player.getUUID()));
        level.playSound(null, pos, SoundEvents.HONEY_BLOCK_BREAK, SoundSource.HOSTILE, 2.0F, 0.5F);
    }

    private static void tick(LevelTickEvent.Post e) {
        if (!(e.getLevel() instanceof ServerLevel level) || RISING.isEmpty()) return;
        long now = level.getGameTime();
        for (Iterator<Rising> it = RISING.iterator(); it.hasNext();) {
            Rising rising = it.next();
            if (rising.level() != level) continue;
            BlockPos pos = rising.pos();
            if (now < rising.due()) {
                if (now % 5 == 0) swell(level, rising);
                continue;
            }
            it.remove();
            if (!level.isLoaded(pos) || !hostile(level)) continue;
            if (rising.hive()) split(level, pos, rising.waker());
            else comeUp(level, pos, rising.waker());
        }
    }

    /** The tell while it rises: crumbling earth over a den, dripping jelly from a cell. */
    private static void swell(ServerLevel level, Rising rising) {
        BlockPos pos = rising.pos();
        if (rising.hive()) {
            level.sendParticles(ParticleTypes.DRIPPING_HONEY, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5, 6, 0.4, 0.3, 0.4, 0.0);
            level.playSound(null, pos, SoundEvents.BEEHIVE_DRIP, SoundSource.HOSTILE, 1.5F, 0.5F);
        } else {
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ROOTED_DIRT.defaultBlockState()),
                    pos.getX() + 0.5, pos.getY() + 0.1, pos.getZ() + 0.5, 10, 0.8, 0.1, 0.8, 0.02);
        }
    }

    /** The band comes up round {@code den}: four Rootlings and their Mender, after whoever felled the tree. */
    static void comeUp(ServerLevel level, BlockPos den, UUID waker) {
        Player prey = level.getPlayerByUUID(waker);
        for (int i = 0; i <= BAND; i++) {
            BlockPos at = ground(level, den.offset(level.random.nextInt(5) - 2, 0, level.random.nextInt(5) - 2));
            RootlingEntity rootling = (i == BAND ? WildFauna.ROOTLING_MENDER : WildFauna.ROOTLING).get()
                    .spawn(level, at == null ? den : at, MobSpawnType.EVENT);
            if (rootling != null && prey != null && i < BAND) rootling.setTarget(prey);
        }
        level.playSound(null, den, SoundEvents.ROOTED_DIRT_BREAK, SoundSource.HOSTILE, 2.0F, 0.7F);
    }

    /** The cell at {@code cell} splits and its grubs pour out, unless it was sealed or burnt first. The grubs made. */
    static int split(ServerLevel level, BlockPos cell, UUID waker) {
        if (!level.getBlockState(cell).isAir()) return 0; // sealed: a block put back in the hole
        for (BlockPos near : BlockPos.betweenClosed(cell.offset(-1, -1, -1), cell.offset(1, 1, 1))) {
            if (level.getBlockState(near).is(BlockTags.FIRE)) { // burnt out
                level.playSound(null, cell, SoundEvents.FIRE_EXTINGUISH, SoundSource.HOSTILE, 1.0F, 0.8F);
                return 0;
            }
        }
        Player prey = level.getPlayerByUUID(waker);
        int made = 0;
        for (int i = 0; i < BROOD; i++) {
            StonewaspEntity grub = WildFauna.STONEWASP_GRUB.get().spawn(level, cell, MobSpawnType.EVENT);
            if (grub == null) continue;
            made++;
            grub.tell();
            if (prey != null) grub.setTarget(prey);
        }
        level.playSound(null, cell, SoundEvents.HONEY_BLOCK_BREAK, SoundSource.HOSTILE, 2.0F, 0.8F);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.HONEY_BLOCK.defaultBlockState()),
                cell.getX() + 0.5, cell.getY() + 0.5, cell.getZ() + 0.5, 40, 0.4, 0.4, 0.4, 0.1);
        return made;
    }
}
