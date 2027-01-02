package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.UltimineRange;
import com.cybersicilian.exile_core.compat.SeamlessOres;
import com.cybersicilian.exile_core.compat.UltimineKey;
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
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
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

    private static final String STAKE_DIMENSION = "exile_stake_dimension";

    /** Set while a perk breaks blocks of its own, so those breaks don't start another. */
    private static boolean working;

    private MiningVeins() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, MiningVeins::onBreak);
        NeoForge.EVENT_BUS.addListener(MiningVeins::onStake);
        NeoForge.EVENT_BUS.addListener(MiningVeins::onLodestar);
    }

    /** Surveyed vein records stored on {@code p}'s Vein Map ({@link #VEIN_MAP}). */
    public static List<String> surveyedVeins(ServerPlayer p) {
        String raw = p.getPersistentData().getString(VEIN_MAP_KEY);
        return raw.isEmpty() ? List.of() : List.of(raw.split(";"));
    }

    /** Lodestar: sneak-use a compass underground to point toward a nearby ore sample. */
    private static void onLodestar(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickItem e) {
        if (e.getHand() != net.minecraft.world.InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p)
                || !p.isSecondaryUseActive() || !NicheActs.real(p)
                || !p.getMainHandItem().is(net.minecraft.world.item.Items.COMPASS)
                || !ExileSkills.has(p, LODESTAR)) return;
        ServerLevel level = p.serverLevel();
        if (!NicheActs.rationed(p, "oreBearing", 10)) return;
        BlockPos found = findNearestOre(level, p.blockPosition(), 20, 8);
        if (found == null) {
            Cue.no(p, p.blockPosition(), com.cybersicilian.exile_core.cue.Why.EMPTY);
            return;
        }
        e.setCanceled(true);
        e.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
        NavigationPerks.lead(p, found, 600);
        int height = found.getY() - p.getBlockY();
        ItemStack sample = new ItemStack(SeamlessOres.base(level.getBlockState(found).getBlock()).asItem());
        if (!sample.isEmpty()) p.displayClientMessage(sample.getHoverName().copy()
                .append(height == 0 ? "  →" : (height > 0 ? "  ↑ " : "  ↓ ") + Math.abs(height)), true);
        net.minecraft.world.phys.Vec3 dir = found.getCenter().subtract(p.getEyePosition()).normalize();
        for (int i = 1; i <= 5; i++) {
            level.sendParticles(p, ParticleTypes.END_ROD, true, p.getX() + dir.x * i, p.getEyeY() + dir.y * i,
                    p.getZ() + dir.z * i, 1, 0.05, 0.05, 0.05, 0);
        }
        level.playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.8F, 1.35F);
        ExileXp.awardFirst(p, com.cybersicilian.exile.rules.Skill.MINING, 4.0,
                "lodestar:" + BuiltInRegistries.BLOCK.getKey(level.getBlockState(found).getBlock()));
    }

    static BlockPos findNearestOre(ServerLevel level, BlockPos origin, int radius, int dyRange) {
        BlockPos best = null;
        int bestDist = Integer.MAX_VALUE;
        BlockPos.MutableBlockPos probe = new BlockPos.MutableBlockPos();
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                int horizontal = dx * dx + dz * dz;
                if (horizontal >= bestDist || !level.hasChunkAt(probe.setWithOffset(origin, dx, 0, dz))) continue;
                for (int dy = -dyRange; dy <= dyRange; dy++) {
                    int d = horizontal + dy * dy;
                    if (d >= bestDist) continue;
                    probe.setY(origin.getY() + dy);
                    if (isOre(level.getBlockState(probe))) {
                        bestDist = d;
                        best = probe.immutable();
                    }
                }
            }
        }
        return best;
    }

    /** Survey Stakes (stick on two corners) and Vein Map (map/compass on exposed ore to log vein size). */
    static boolean surveying(ServerPlayer p, BlockPos pos) {
        return isOre(p.serverLevel().getBlockState(pos)) && ExileSkills.has(p, VEIN_MAP);
    }

    private static void onStake(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock e) {
        if (e.getHand() != net.minecraft.world.InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p)
                || !p.isSecondaryUseActive() || !NicheActs.real(p)) return;
        ItemStack held = p.getMainHandItem();
        BlockPos pos = e.getPos().immutable();
        ServerLevel level = p.serverLevel();

        // Vein Map: sneak-use a map or compass onto an exposed ore to survey and log its vein size
        if ((held.is(net.minecraft.world.item.Items.MAP) || held.is(net.minecraft.world.item.Items.FILLED_MAP)
                || held.is(net.minecraft.world.item.Items.COMPASS))
                && surveying(p, pos)) {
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
            ItemStack sample = new ItemStack(SeamlessOres.base(level.getBlockState(pos).getBlock()).asItem());
            if (sample.isEmpty()) sample = new ItemStack(Items.MAP);
            Cue.show(p, pos, sample, size);
            Cue.mark(p, pos);
            level.playSound(null, pos, SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, SoundSource.PLAYERS, 0.8F, 1.1F);
            ExileXp.awardFirst(p, com.cybersicilian.exile.rules.Skill.MINING, 4.0, "vein_map:" + pos.asLong());
            return;
        }

        if (!held.is(net.minecraft.world.item.Items.STICK) || !ExileSkills.has(p, SURVEY_STAKES)) return;
        e.setCanceled(true);
        e.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
        net.minecraft.nbt.CompoundTag data = p.getPersistentData();
        String dimension = level.dimension().location().toString();
        if (!data.contains(STAKE_A) || data.contains(STAKE_B) || !dimension.equals(data.getString(STAKE_DIMENSION))) {
            data.putString(STAKE_DIMENSION, dimension);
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
        return 1 + neighbours(level, start, ore, MAX_VEIN).size();
    }

    /** Walk the same ore for inspection and extraction. The first block already uses one place in the limit. */
    static List<BlockPos> neighbours(ServerLevel level, BlockPos start, Block ore, int limit) {
        String target = kind(ore);
        List<BlockPos> result = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        seen.add(start);
        queue.add(start);
        while (!queue.isEmpty() && result.size() < limit - 1) {
            BlockPos at = queue.poll();
            for (BlockPos n : BlockPos.betweenClosed(at.offset(-GAP, -GAP, -GAP), at.offset(GAP, GAP, GAP))) {
                if (result.size() >= limit - 1) break;
                if (seen.contains(n) || !level.isLoaded(n)) continue;
                BlockState state = level.getBlockState(n);
                if (!isOre(state) || !target.equals(kind(state.getBlock()))) continue;
                BlockPos pos = n.immutable();
                seen.add(pos);
                result.add(pos);
                queue.add(pos);
            }
        }
        return result;
    }

    /** Use the same ore families, protected breaks and recursion guard as Vein Chaser. */
    public static void continueVein(ServerPlayer player, BlockPos start, BlockState state) {
        if (!working && NicheActs.real(player) && isOre(state) && player.hasCorrectToolForDrops(state))
            breakAll(player, neighbours(player.serverLevel(), start, state.getBlock(), MAX_VEIN));
    }

    private static boolean isOre(BlockState state) {
        if (state.is(Tags.Blocks.ORES)) return true;
        Block base = SeamlessOres.base(state.getBlock());
        return base != state.getBlock() && base.defaultBlockState().is(Tags.Blocks.ORES);
    }

    private static void onBreak(BlockEvent.BreakEvent e) {
        if (working || MiningPerks.cuttingSingle() || e.isCanceled() || !(e.getPlayer() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        ItemStack tool = p.getMainHandItem();
        BlockState state = e.getState();
        if (!p.hasCorrectToolForDrops(state)) return;
        boolean pick = tool.canPerformAction(ItemAbilities.PICKAXE_DIG);
        if ((!pick && !state.is(SettlePerks.SOFT_STONE)) || UltimineKey.held(p)) return;
        if (pick && p.getOffhandItem().getItem() instanceof ChargeItem && state.is(BlockTags.MINEABLE_WITH_PICKAXE)
                && ExileSkills.has(p, BLAST_CHARGES)) {
            blast(p, e.getPos());
        } else if (pick && ExileSkills.has(p, SURVEY_STAKES) && clearStaked(p, e.getPos())) {
            return;
        } else if (pick && p.isCrouching() && isOre(state) && ExileSkills.has(p, VEIN_CHASER)) {
            int limit = Math.min(MAX_VEIN, UltimineRange.blocks(ExileSkills.level(p, Skill.MINING)));
            breakAll(p, neighbours(p.serverLevel(), e.getPos(), state.getBlock(), limit));
        } else {
            var cuts = pick ? MiningPerks.additionalCuts(p, e.getPos(), state) : List.<BlockPos>of();
            if (!cuts.isEmpty()) {
                breakAll(p, cuts);
                return;
            }
            if (!state.is(SettlePerks.SOFT_STONE) || !ExileSkills.has(p, SettlePerks.TUNNELER)
                    || PerkAction.state(p).getBoolean(SettlePerks.TUNNELER + ".paused")) return;
            BlockPos pos = e.getPos();
            int feet = p.getBlockY();
            BlockPos other = pos.getY() == feet ? pos.above() : pos.getY() == feet + 1 ? pos.below() : null;
            if (other != null && p.serverLevel().getBlockState(other).is(SettlePerks.SOFT_STONE)) {
                breakAll(p, List.of(other));
            }
        }
    }

    /** Clears up to {@value #STAKE_BATCH} pickaxe-mineable blocks inside {@code p}'s staked box when mining inside it. */
    private static boolean clearStaked(ServerPlayer p, BlockPos broken) {
        net.minecraft.nbt.CompoundTag data = p.getPersistentData();
        if (!data.contains(STAKE_A) || !data.contains(STAKE_B)
                || !p.level().dimension().location().toString().equals(data.getString(STAKE_DIMENSION))) return false;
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
            if (pos.equals(broken) || !level.isLoaded(pos)) continue;
            BlockState s = level.getBlockState(pos);
            if (s.isAir() || s.hasBlockEntity() || s.getDestroySpeed(level, pos) < 0
                    || !s.is(BlockTags.MINEABLE_WITH_PICKAXE) || !p.hasCorrectToolForDrops(s)) continue;
            if (batch.size() < STAKE_BATCH - 1) batch.add(pos.immutable());
            else { moreLeft = true; break; }
        }
        if (!batch.isEmpty()) breakAll(p, batch);
        if (!moreLeft) {
            data.remove(STAKE_DIMENSION);
            data.remove(STAKE_A);
            data.remove(STAKE_B);
        }
        return !batch.isEmpty();
    }

    /** An ore's kind, by name: the deepslate (or other rock) variant of an ore counts as the same vein. */
    static String kind(Block ore) {
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(SeamlessOres.base(ore));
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
            if (n.equals(at) || !level.isLoaded(n)) continue;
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
        ItemStack tool = p.getMainHandItem();
        working = true;
        try {
            for (BlockPos b : blocks) {
                if (tool.isEmpty() || p.getMainHandItem() != tool) break;
                if (!p.serverLevel().isLoaded(b)) continue;
                BlockState target = p.serverLevel().getBlockState(b);
                if (target.isAir() || target.hasBlockEntity() || target.getDestroySpeed(p.serverLevel(), b) < 0
                        || !p.hasCorrectToolForDrops(target)) continue;
                p.gameMode.destroyBlock(b);
            }
        } finally {
            working = false;
        }
    }
}
