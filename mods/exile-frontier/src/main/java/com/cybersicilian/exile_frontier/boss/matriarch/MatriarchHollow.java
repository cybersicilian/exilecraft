package com.cybersicilian.exile_frontier.boss.matriarch;

import com.cybersicilian.exile_frontier.boss.ArenaIndex;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.fx.BossParticles;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Her hollow's rules while she lives (docs/bosses/03-splinter-matriarch.md § Summon and arena, #2049). The hollow is the
 * ground round her web's centre ({@link SplinterMatriarchEntity#hollowCentre}, synced so a client digs as slowly as the
 * server lets it): {@link #REACH} blocks out, flat, from {@link #BELOW} under its floor to {@link #ABOVE} over it.
 * <ul>
 *   <li><b>Far damage clinks off.</b> A blow or shot from a player more than {@link #FAR} blocks from the centre does
 *   nothing to her or her pegs: a dull clink and a spray of slivers where it struck, so the rule is learned at once.</li>
 *   <li><b>The hum holds the stone.</b> Digging in the hollow goes at {@link #MINING} of its speed, with lavender
 *   glitter off the block. Her shard ridges and blocks a player set down are spared (they break as ever).</li>
 *   <li><b>Placed blocks sour.</b> A block a player sets in the hollow cracks over the last {@link #CRACK_OVER} ticks
 *   before {@link #SHATTER_AT}, then shatters and gives its item back: a pillar is a crack timer, not a safe spot.</li>
 *   <li><b>Reset and leave.</b> With no living player within {@link #ALONE_REACH} of the centre for {@link #RESET_AFTER}
 *   ticks she climbs to the knot, heals to full and restrings every peg ({@link SplinterMatriarchEntity#rest}); after
 *   {@link #LEAVE_AFTER} alone she leaves, and the heart count drops to one short of her call
 *   ({@link SplinterMatriarchEntity#leave}).</li>
 * </ul>
 * Hollow's seal stands round the same centre ({@code ArenaSeal}, anchored when her web is laid out). A Matriarch from
 * her egg or {@code /summon} keeps the same rules round wherever she strung her web.
 */
@EventBusSubscriber(modid = ExileFrontier.MOD_ID)
public final class MatriarchHollow {
    private static final BossParticles.Set FX = BossParticles.of("splinter_matriarch");
    /** Damage from a player farther than this from the centre (flat) clinks off. */
    static final double FAR = 20.0;
    /** The hollow: this far from the centre, flat, and from this far under its floor to this far over it. */
    static final double REACH = 16.0;
    static final int BELOW = 4, ABOVE = 20;
    /** Digging speed in the hollow while she lives. */
    static final float MINING = 0.05F;
    /** A placed block shatters this long after it was set, showing cracks over the last stretch of it. */
    static final int SHATTER_AT = 100, CRACK_OVER = 60;
    /** Alone: nobody living this near the centre; she resets after the first span and leaves after the second. */
    static final double ALONE_REACH = 24.0;
    static final int RESET_AFTER = 200, LEAVE_AFTER = 2400;
    /** How often she looks for company. */
    private static final int LOOK_EVERY = 10;

    private final SplinterMatriarchEntity her;
    /** Blocks players set in the hollow, and the game time each was set. */
    private final Map<BlockPos, Long> souring = new LinkedHashMap<>();
    private int alone;
    /** She has rested (reset) in this spell alone; a player coming near ends the spell. */
    private boolean rested;

    MatriarchHollow(SplinterMatriarchEntity her) {
        this.her = her;
    }

    /** The hollow's floor centre, or null before her web is laid out. */
    private @Nullable Vec3 centre() {
        BlockPos c = her.hollowCentre();
        return c == null ? null : Vec3.atBottomCenterOf(c);
    }

    /** Whether {@code pos} lies in her hollow. */
    boolean holds(BlockPos pos) {
        BlockPos c = her.hollowCentre();
        if (c == null) return false;
        double dx = pos.getX() - c.getX(), dz = pos.getZ() - c.getZ();
        return dx * dx + dz * dz <= REACH * REACH && pos.getY() >= c.getY() - BELOW && pos.getY() <= c.getY() + ABOVE;
    }

    // ---- far damage ----

    /**
     * Whether {@code source} is a player's, from more than {@link #FAR} blocks out: it clinks off at {@code at} (a dull
     * note, a spray of slivers) and does nothing.
     */
    boolean clinks(ServerLevel level, DamageSource source, Vec3 at) {
        Vec3 c = centre();
        if (c == null || !(source.getEntity() instanceof Player p)) return false;
        double dx = p.getX() - c.x, dz = p.getZ() - c.z;
        if (dx * dx + dz * dz <= FAR * FAR) return false;
        level.sendParticles(FX.get("sliver"), at.x, at.y, at.z, 6, 0.15, 0.15, 0.15, 0.05);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.HOSTILE, 1.2F, 0.5F);
        return true;
    }

    // ---- placed blocks ----

    /** A player set a block at {@code pos} in her hollow: it sours from now. */
    void placed(BlockPos pos, long now) {
        souring.put(pos.immutable(), now);
    }

    boolean souring(BlockPos pos) {
        return souring.containsKey(pos);
    }

    /** Each server tick: placed blocks crack and shatter; she looks for company, and rests or leaves when alone. */
    void tick(ServerLevel level) {
        if (!souring.isEmpty()) sour(level);
        if (her.tickCount % LOOK_EVERY != 0 || her.mode() == SplinterMatriarchEntity.Mode.ARRIVE) return;
        Vec3 c = centre();
        if (c == null) return;
        if (!alone(level, c)) {
            alone = 0;
            rested = false;
            return;
        }
        alone += LOOK_EVERY;
        if (alone >= LEAVE_AFTER) {
            her.leave(level);
        } else if (alone >= RESET_AFTER && !rested) {
            rested = true;
            her.rest(level);
        }
    }

    private static boolean alone(ServerLevel level, Vec3 c) {
        for (ServerPlayer p : level.players()) {
            if (p.isAlive() && !p.isSpectator() && p.position().distanceToSqr(c) < ALONE_REACH * ALONE_REACH) return false;
        }
        return true;
    }

    private void sour(ServerLevel level) {
        long now = level.getGameTime();
        int crackFrom = SHATTER_AT - CRACK_OVER, perStage = CRACK_OVER / 10;
        Iterator<Map.Entry<BlockPos, Long>> it = souring.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<BlockPos, Long> e = it.next();
            BlockPos pos = e.getKey();
            if (!level.isLoaded(pos)) continue;
            BlockState state = level.getBlockState(pos);
            long age = now - e.getValue();
            if (state.isAir()) { // broken or moved already
                level.destroyBlockProgress(crackId(pos), pos, -1);
                it.remove();
            } else if (age >= SHATTER_AT) {
                shatter(level, pos, state);
                it.remove();
            } else if (age >= crackFrom && (age - crackFrom) % perStage == 0) {
                level.destroyBlockProgress(crackId(pos), pos, (int) ((age - crackFrom) / perStage));
            }
        }
    }

    /** It shatters: gone with its own breaking dust and a burst of her glitter, its item given back on the spot. */
    private static void shatter(ServerLevel level, BlockPos pos, BlockState state) {
        level.destroyBlockProgress(crackId(pos), pos, -1);
        level.levelEvent(LevelEvent.PARTICLES_DESTROY_BLOCK, pos, Block.getId(state));
        level.sendParticles(FX.get("glitter"), pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 10, 0.4, 0.4, 0.4, 0.05);
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        Block.popResource(level, pos, new ItemStack(state.getBlock()));
    }

    /** A breaker id for a souring block's cracks, its own per block and clear of every entity's id. */
    private static int crackId(BlockPos pos) {
        return -1_000_000 - Math.floorMod(pos.hashCode(), 1_000_000);
    }

    /** The fight is over (she fell or left): placed blocks are ordinary blocks again, their cracks wiped. */
    void end(ServerLevel level) {
        for (BlockPos pos : souring.keySet()) level.destroyBlockProgress(crackId(pos), pos, -1);
        souring.clear();
    }

    void save(CompoundTag tag) {
        long[] pairs = new long[souring.size() * 2];
        int i = 0;
        for (Map.Entry<BlockPos, Long> e : souring.entrySet()) {
            pairs[i++] = e.getKey().asLong();
            pairs[i++] = e.getValue();
        }
        tag.put("Souring", new LongArrayTag(pairs));
        tag.putInt("Alone", alone);
        tag.putBoolean("Rested", rested);
    }

    void load(CompoundTag tag) {
        souring.clear();
        long[] pairs = tag.getLongArray("Souring");
        for (int i = 0; i + 1 < pairs.length; i += 2) souring.put(BlockPos.of(pairs[i]), pairs[i + 1]);
        alone = tag.getInt("Alone");
        rested = tag.getBoolean("Rested");
    }

    // ---- the game's events, for every Matriarch's hollow ----

    /** The living Matriarchs whose hollow holds {@code pos} (on either side: the centre is synced). */
    private static List<SplinterMatriarchEntity> holding(LevelAccessor level, BlockPos pos) {
        if (!(level instanceof Level world)) return List.of();
        double out = REACH + 32.0;
        return ArenaIndex.nearby(world, SplinterMatriarchEntity.class, new AABB(pos).inflate(out, 40.0, out),
                e -> e.isAlive() && e.hollow().holds(pos));
    }

    /** Digging in a hollow while she lives: at a twentieth of the speed, glitter off the block. */
    @SubscribeEvent
    static void onBreakSpeed(PlayerEvent.BreakSpeed event) {
        Player player = event.getEntity();
        BlockPos pos = event.getPosition().orElse(null);
        if (pos == null || player.isCreative() || event.getState().getBlock() instanceof ShardRidgeBlock) return;
        for (SplinterMatriarchEntity e : holding(player.level(), pos)) {
            if (e.hollow().souring(pos)) return; // a block set down in the fight breaks as ever
            event.setNewSpeed(event.getNewSpeed() * MINING);
            if (player.level() instanceof ServerLevel level && player.tickCount % 5 == 0) {
                level.sendParticles(FX.get("glitter"), pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 3, 0.35, 0.35,
                        0.35, 0.08);
            }
            return;
        }
    }

    /** A player sets a block in a hollow while she lives: it sours. */
    @SubscribeEvent
    static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getEntity() instanceof Player p) || p.isCreative() || !(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        for (SplinterMatriarchEntity e : holding(level, event.getPos())) e.hollow().placed(event.getPos(), level.getGameTime());
    }
}
