package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.explosive.ChargeItem;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * Mining's many-block breaks (#2421), each started by one pickaxe break:
 * <ul>
 *   <li><b>Vein Chaser</b>: crouch and mine an ore and the rest of its vein comes out with it, following the ore through
 *       up to one block of rock between pieces ({@link #MAX_VEIN} at most).</li>
 *   <li><b>Blast Charges</b>: mine rock with a charge ({@link ChargeItem}) in the off hand and the charge goes off in the
 *       hole: the 3x3x3 round it breaks at once, for the charge, {@link #BLAST_CALORIES} calories and extra wear.</li>
 * </ul>
 * Every extra block is broken as the player (drops, tool wear, claims), so a tool that breaks stops the work.
 */
public final class MiningVeins {
    public static final String VEIN_CHASER = "mining.vein_chaser", BLAST_CHARGES = "mining.blast_charges",
            SURVEY_STAKES = "mining.survey_stakes", VEIN_MAP = "mining.vein_map", LODESTAR = "mining.lodestar";
    /** Vein Chaser: the most blocks one vein gives, and how far apart two of its pieces may lie (one block between). */
    static final int MAX_VEIN = 32, GAP = 2;
    /** Survey Stakes: max span along any axis, and max blocks cleared per pickaxe swing inside a staked box. */
    static final int STAKE_SPAN = 5, STAKE_BATCH = 16;
    /** Blast Charges: what a blast costs beyond the charge. */
    static final double BLAST_CALORIES = 8;
    static final int BLAST_WEAR = 4;
    private static final String STAKE_A = "exile_stake_a", STAKE_B = "exile_stake_b", VEIN_MAP_KEY = "exile_vein_map";

    /** Set while a perk breaks blocks of its own, so those breaks don't start another. */
    private static boolean working;

    private MiningVeins() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener(MiningVeins::onBreak);
        NeoForge.EVENT_BUS.addListener(MiningVeins::onStake);
        NeoForge.EVENT_BUS.addListener(MiningVeins::onLodestar);
    }

    /** Surveyed vein records stored on {@code p}'s Vein Map ({@link #VEIN_MAP}). */
    public static List<String> surveyedVeins(ServerPlayer p) {
        String raw = p.getPersistentData().getString(VEIN_MAP_KEY);
        return raw.isEmpty() ? List.of() : List.of(raw.split(";"));
    }

    /** Lodestar: sneak-use a compass underground to ping the nearest un-mined ore vein within 20 blocks. */
    private static void onLodestar(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickItem e) {
        if (e.getHand() != net.minecraft.world.InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p)
                || !p.isSecondaryUseActive() || !NicheActs.real(p)
                || !p.getMainHandItem().is(net.minecraft.world.item.Items.COMPASS)
                || !ExileSkills.has(p, LODESTAR)) return;
        ServerLevel level = p.serverLevel();
        BlockPos found = findNearestOre(level, p.blockPosition(), 20, 8);
        if (found == null) {
            Cue.no(p, p.blockPosition(), com.cybersicilian.exile_core.cue.Why.EMPTY);
            return;
        }
        e.setCanceled(true);
        e.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
        Cue.mark(p, found);
        net.minecraft.world.phys.Vec3 dir = found.getCenter().subtract(p.getEyePosition()).normalize();
        for (int i = 1; i <= 5; i++) {
            level.sendParticles(ParticleTypes.END_ROD, p.getX() + dir.x * i, p.getEyeY() + dir.y * i,
                    p.getZ() + dir.z * i, 1, 0.05, 0.05, 0.05, 0);
        }
        level.playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.8F, 1.35F);
        ExileXp.awardFirst(p, com.cybersicilian.exile.rules.Skill.MINING, 4.0,
                "lodestar:" + BuiltInRegistries.BLOCK.getKey(level.getBlockState(found).getBlock()));
    }

    static BlockPos findNearestOre(ServerLevel level, BlockPos origin, int radius, int dyRange) {
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        for (int dx = -radius; dx <= radius; dx += 2) {
            for (int dz = -radius; dz <= radius; dz += 2) {
                for (int dy = -dyRange; dy <= dyRange; dy += 2) {
                    BlockPos probe = origin.offset(dx, dy, dz);
                    if (!level.isLoaded(probe) || !level.getBlockState(probe).is(Tags.Blocks.ORES)) continue;
                    double d = probe.distSqr(origin);
                    if (d < bestDist) {
                        bestDist = d;
                        best = probe.immutable();
                    }
                }
            }
        }
        return best;
    }

    /** Survey Stakes (stick on two corners) and Vein Map (map/compass on exposed ore to log vein size). */
    private static void onStake(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock e) {
        if (e.getHand() != net.minecraft.world.InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p)
                || !p.isSecondaryUseActive() || !NicheActs.real(p)) return;
        ItemStack held = p.getMainHandItem();
        BlockPos pos = e.getPos().immutable();
        ServerLevel level = p.serverLevel();

        // Vein Map: sneak-use a map or compass onto an exposed ore to survey and log its vein size
        if ((held.is(net.minecraft.world.item.Items.MAP) || held.is(net.minecraft.world.item.Items.FILLED_MAP)
                || held.is(net.minecraft.world.item.Items.COMPASS))
                && level.getBlockState(pos).is(Tags.Blocks.ORES) && ExileSkills.has(p, VEIN_MAP)) {
            e.setCanceled(true);
            e.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
            int size = countVein(level, pos, level.getBlockState(pos).getBlock());
            String entry = BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()) + "@" + pos.getX() + "," + pos.getY() + "," + pos.getZ() + ":" + size;
            String prev = p.getPersistentData().getString(VEIN_MAP_KEY);
            if (!prev.contains(entry)) {
                String updated = prev.isEmpty() ? entry : prev + ";" + entry;
                if (updated.length() > 1024) updated = updated.substring(updated.indexOf(';') + 1);
                p.getPersistentData().putString(VEIN_MAP_KEY, updated);
            }
            Cue.glance(p, pos, Cue.Gauge.PROGRESS, Math.min(1.0, size / (double) MAX_VEIN), new ItemStack(level.getBlockState(pos).getBlock().asItem()));
            Cue.mark(p, pos);
            level.playSound(null, pos, SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, SoundSource.PLAYERS, 0.8F, 1.1F);
            ExileXp.awardFirst(p, com.cybersicilian.exile.rules.Skill.MINING, 4.0, "vein_map:" + pos.asLong());
            return;
        }

        if (!held.is(net.minecraft.world.item.Items.STICK) || !ExileSkills.has(p, SURVEY_STAKES)) return;
        e.setCanceled(true);
        e.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
        net.minecraft.nbt.CompoundTag data = p.getPersistentData();
        if (!data.contains(STAKE_A) || data.contains(STAKE_B)) {
            data.putLong(STAKE_A, pos.asLong());
            data.remove(STAKE_B);
            Cue.mark(p, pos);
            p.level().playSound(null, pos, SoundEvents.WOOD_PLACE, SoundSource.PLAYERS, 0.7F, 1.1F);
            return;
        }
        BlockPos a = BlockPos.of(data.getLong(STAKE_A));
        if (Math.abs(a.getX() - pos.getX()) >= STAKE_SPAN
                || Math.abs(a.getY() - pos.getY()) >= STAKE_SPAN
                || Math.abs(a.getZ() - pos.getZ()) >= STAKE_SPAN) {
            data.putLong(STAKE_A, pos.asLong());
            Cue.mark(p, pos);
            p.level().playSound(null, pos, SoundEvents.WOOD_PLACE, SoundSource.PLAYERS, 0.7F, 0.85F);
            return;
        }
        data.putLong(STAKE_B, pos.asLong());
        Cue.mark(p, pos);
        Cue.done(p.serverLevel(), pos);
        p.level().playSound(null, pos, SoundEvents.WOOD_PLACE, SoundSource.PLAYERS, 0.8F, 1.35F);
    }

    static int countVein(ServerLevel level, BlockPos start, Block ore) {
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        seen.add(start);
        queue.add(start);
        while (!queue.isEmpty() && seen.size() < MAX_VEIN) {
            BlockPos cur = queue.poll();
            for (BlockPos n : BlockPos.betweenClosed(cur.offset(-1, -1, -1), cur.offset(1, 1, 1))) {
                if (seen.size() >= MAX_VEIN) break;
                BlockPos imm = n.immutable();
                if (!seen.contains(imm) && level.getBlockState(imm).is(ore)) {
                    seen.add(imm);
                    queue.add(imm);
                }
            }
        }
        return seen.size();
    }

    private static void onBreak(BlockEvent.BreakEvent e) {
        if (working || !(e.getPlayer() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        ItemStack tool = p.getMainHandItem();
        BlockState state = e.getState();
        if (!tool.canPerformAction(ItemAbilities.PICKAXE_DIG) || !p.hasCorrectToolForDrops(state)) return;
        if (p.getOffhandItem().getItem() instanceof ChargeItem && state.is(BlockTags.MINEABLE_WITH_PICKAXE)
                && ExileSkills.has(p, BLAST_CHARGES)) {
            blast(p, e.getPos());
        } else if (ExileSkills.has(p, SURVEY_STAKES) && clearStaked(p, e.getPos())) {
            return;
        } else if (p.isCrouching() && state.is(Tags.Blocks.ORES) && ExileSkills.has(p, VEIN_CHASER)) {
            chase(p, e.getPos(), state);
        }
    }

    /** Clears up to {@value #STAKE_BATCH} pickaxe-mineable blocks inside {@code p}'s staked box when mining inside it. */
    private static boolean clearStaked(ServerPlayer p, BlockPos broken) {
        net.minecraft.nbt.CompoundTag data = p.getPersistentData();
        if (!data.contains(STAKE_A) || !data.contains(STAKE_B)) return false;
        BlockPos a = BlockPos.of(data.getLong(STAKE_A));
        BlockPos b = BlockPos.of(data.getLong(STAKE_B));
        int minX = Math.min(a.getX(), b.getX()), maxX = Math.max(a.getX(), b.getX());
        int minY = Math.min(a.getY(), b.getY()), maxY = Math.max(a.getY(), b.getY());
        int minZ = Math.min(a.getZ(), b.getZ()), maxZ = Math.max(a.getZ(), b.getZ());
        if (broken.getX() < minX || broken.getX() > maxX || broken.getY() < minY || broken.getY() > maxY
                || broken.getZ() < minZ || broken.getZ() > maxZ) return false;
        ServerLevel level = p.serverLevel();
        List<BlockPos> batch = new ArrayList<>();
        boolean moreLeft = false;
        for (BlockPos pos : BlockPos.betweenClosed(minX, minY, minZ, maxX, maxY, maxZ)) {
            if (pos.equals(broken)) continue;
            BlockState s = level.getBlockState(pos);
            if (s.isAir() || s.hasBlockEntity() || s.getDestroySpeed(level, pos) < 0
                    || !s.is(BlockTags.MINEABLE_WITH_PICKAXE) || !p.hasCorrectToolForDrops(s)) continue;
            if (batch.size() < STAKE_BATCH) batch.add(pos.immutable());
            else { moreLeft = true; break; }
        }
        if (!batch.isEmpty()) breakAll(p, batch);
        if (!moreLeft) {
            data.remove(STAKE_A);
            data.remove(STAKE_B);
        }
        return !batch.isEmpty();
    }

    /** Vein Chaser: the rest of the vein, nearest first, broken as the player. */
    private static void chase(ServerPlayer p, BlockPos start, BlockState ore) {
        ServerLevel level = p.serverLevel();
        String kind = kind(ore.getBlock());
        List<BlockPos> vein = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        seen.add(start);
        ArrayDeque<BlockPos> open = new ArrayDeque<>();
        open.add(start);
        while (!open.isEmpty() && vein.size() < MAX_VEIN) {
            BlockPos at = open.poll();
            for (BlockPos n : BlockPos.betweenClosed(at.offset(-GAP, -GAP, -GAP), at.offset(GAP, GAP, GAP))) {
                if (vein.size() >= MAX_VEIN) break;
                BlockState s = level.getBlockState(n);
                if (!s.is(Tags.Blocks.ORES) || !kind.equals(kind(s.getBlock())) || !seen.add(n.immutable())) continue;
                vein.add(n.immutable());
                open.add(n.immutable());
            }
        }
        breakAll(p, vein);
    }

    /** An ore's kind, by name: the deepslate (or other rock) variant of an ore counts as the same vein. */
    static String kind(Block ore) {
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(ore);
        String path = id.getPath();
        if (path.startsWith("deepslate_")) path = path.substring("deepslate_".length());
        return id.getNamespace() + ":" + path;
    }

    /** Blast Charges: the charge goes off in the hole and the rock round it comes down. */
    private static void blast(ServerPlayer p, BlockPos at) {
        if (!p.getAbilities().instabuild && !ExileXp.of(p).calories().trySpend(BLAST_CALORIES)) {
            Cue.spent(p);
            return;
        }
        ServerLevel level = p.serverLevel();
        p.getOffhandItem().consume(1, p);
        level.playSound(null, at, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.8F, 1.2F);
        level.sendParticles(ParticleTypes.EXPLOSION, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, 3, 0.8, 0.8, 0.8, 0);
        List<BlockPos> rock = new ArrayList<>();
        for (BlockPos n : BlockPos.betweenClosed(at.offset(-1, -1, -1), at.offset(1, 1, 1))) {
            if (n.equals(at)) continue;
            BlockState s = level.getBlockState(n);
            if (s.isAir() || s.hasBlockEntity() || s.getDestroySpeed(level, n) < 0 || !s.is(BlockTags.MINEABLE_WITH_PICKAXE)
                    || !p.hasCorrectToolForDrops(s)) continue;
            rock.add(n.immutable());
        }
        breakAll(p, rock);
        ItemStack tool = p.getMainHandItem();
        if (!tool.isEmpty()) tool.hurtAndBreak(BLAST_WEAR, p, EquipmentSlot.MAINHAND);
    }

    private static void breakAll(ServerPlayer p, List<BlockPos> blocks) {
        working = true;
        try {
            for (BlockPos b : blocks) {
                if (!p.getMainHandItem().canPerformAction(ItemAbilities.PICKAXE_DIG)) break;   // the pick broke
                p.gameMode.destroyBlock(b);
            }
        } finally {
            working = false;
        }
    }
}
