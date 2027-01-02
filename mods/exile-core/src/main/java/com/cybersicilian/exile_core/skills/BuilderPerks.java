package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.storage.nearby.NearbySupplies;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.NicheActs;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Architect's ladder perks (#3461), for laying blocks in rows:
 * <ul>
 *   <li><b>String Line</b> ({@code architect.string_line}): crouch with a block in hand and the row you are laying shows
 *       ahead of the face you look at, as far as you can reach, to you alone.</li>
 *   <li><b>Free Hand</b> ({@code architect.free_hand}): standing on scaffolding, use a block on the open air and it is
 *       set there, a few blocks ahead of your eyes.</li>
 *   <li><b>Course by Course</b> ({@code architect.course_by_course}): crouch and use a block on a straight row of the
 *       same block, and the whole next course is laid on top from your pack, each block set as the one below it.</li>
 * </ul>
 */
public final class BuilderPerks {
    public static final String STRING_LINE = "architect.string_line", FREE_HAND = "architect.free_hand",
            COURSE_BY_COURSE = "architect.course_by_course";

    /** How far a course is laid, and how far ahead of the eyes Free Hand sets a block. */
    static final int COURSE = 32;
    static final double FREE_REACH = 3.5;

    private BuilderPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(BuilderPerks::onTick);
        NeoForge.EVENT_BUS.addListener(BuilderPerks::onItemUse);
        NeoForge.EVENT_BUS.addListener(BuilderPerks::onBlockUse);
    }

    /** String Line: every few ticks while crouched with a block, the empty places of the row ahead glow. */
    private static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.tickCount % 5 != 0 || !p.isShiftKeyDown()
                || !p.isHolding(stack -> stack.getItem() instanceof BlockItem) || !NicheActs.real(p) || !ExileSkills.has(p, STRING_LINE)) return;
        double reach = p.blockInteractionRange();
        HitResult hit = p.pick(reach, 1.0f, false);
        if (!(hit instanceof BlockHitResult bh) || hit.getType() != HitResult.Type.BLOCK) return;
        ServerLevel level = p.serverLevel();
        BlockPos start = bh.getBlockPos().relative(bh.getDirection());
        Direction ahead = p.getDirection();
        for (int i = 0; i <= Math.ceil(reach * 2); i++) {
            BlockPos at = start.relative(ahead, i);
            if (!level.hasChunkAt(at) || !p.canInteractWithBlock(at, 0) || !level.getBlockState(at).canBeReplaced()) break;
            level.sendParticles(p, ParticleTypes.END_ROD, false, at.getX() + 0.5, at.getY() + 0.1, at.getZ() + 0.5, 1, 0, 0, 0, 0);
        }
    }

    /** Free Hand: from scaffolding, the block in hand is set in the air ahead of the eyes. */
    private static void onItemUse(PlayerInteractEvent.RightClickItem e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        ItemStack held = p.getMainHandItem();
        if (!(held.getItem() instanceof BlockItem block) || !onScaffolding(p) || !ExileSkills.has(p, FREE_HAND)) return;
        Vec3 point = p.getEyePosition().add(p.getLookAngle().scale(FREE_REACH));
        BlockPos at = BlockPos.containing(point);
        if (!p.level().getBlockState(at).isAir()) return;
        BlockPlaceContext ctx = new BlockPlaceContext(p, InteractionHand.MAIN_HAND, held,
                new BlockHitResult(point, p.getDirection().getOpposite(), at, false));
        if (block.place(ctx).consumesAction()) {
            ExileXp.awardFirst(p, Skill.named("architect"), 3.0, "free_hand");
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
        }
    }

    static boolean onScaffolding(ServerPlayer p) {
        BlockPos feet = p.blockPosition();
        return p.level().getBlockState(feet).is(Blocks.SCAFFOLDING) || p.level().getBlockState(feet.below()).is(Blocks.SCAFFOLDING);
    }

    /** Course by Course: the row the block is used on, along its longer run, uses carried blocks first, then nearby matches. */
    private static void onBlockUse(PlayerInteractEvent.RightClickBlock e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)
                || !p.isSecondaryUseActive()) return;
        ItemStack held = p.getMainHandItem();
        ServerLevel level = p.serverLevel();
        BlockPos pos = e.getPos();
        BlockState state = level.getBlockState(pos);
        if (!(held.getItem() instanceof BlockItem bi) || bi.getBlock() != state.getBlock() || !ExileSkills.has(p, COURSE_BY_COURSE)) return;
        List<BlockPos> row = row(level, pos, state.getBlock());
        List<BlockPos> course = new ArrayList<>();
        for (BlockPos b : row) {
            if (level.getBlockState(b.above()).canBeReplaced() && level.mayInteract(p, b.above())) course.add(b.above());
        }
        if (row.size() < 2 || course.isEmpty()) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        int local = p.getAbilities().instabuild ? course.size() : count(p, held);
        try (var nearby = new NearbySupplies(p)) {
            if (!nearby.reserve(s -> ItemStack.isSameItemSameComponents(s, held), course.size() - local)) {
                Cue.want(p, pos, held.copyWithCount(1));
                return;
            }
            int placed = 0;
            for (BlockPos b : course) {
                if (level.setBlock(b, level.getBlockState(b.below()), Block.UPDATE_ALL)) placed++;
            }
            if (placed == 0) return;
            if (!p.getAbilities().instabuild) take(p, held, Math.min(local, placed));
            nearby.commitUsed(Math.max(0, placed - local));
        }
        level.playSound(null, pos, state.getSoundType(level, pos, p).getPlaceSound(), SoundSource.BLOCKS, 1.0f, 0.9f);
        ExileXp.awardFirst(p, Skill.named("architect"), 5.0, "course_by_course");
    }

    /** The straight run of {@code block} through {@code pos}, along whichever of the two flat axes is longer. */
    static List<BlockPos> row(ServerLevel level, BlockPos pos, Block block) {
        List<BlockPos> best = List.of(pos);
        for (Direction d : new Direction[] {Direction.EAST, Direction.SOUTH}) {
            List<BlockPos> run = new ArrayList<>();
            run.add(pos);
            for (Direction way : new Direction[] {d, d.getOpposite()}) {
                for (int i = 1; i < COURSE && run.size() < COURSE; i++) {
                    BlockPos at = pos.relative(way, i);
                    if (!level.getBlockState(at).is(block)) break;
                    run.add(at);
                }
            }
            if (run.size() > best.size()) best = run;
        }
        return best;
    }

    static int count(ServerPlayer p, ItemStack like) {
        int n = 0;
        for (ItemStack s : p.getInventory().items) if (ItemStack.isSameItemSameComponents(s, like)) n += s.getCount();
        return n;
    }

    static void take(ServerPlayer p, ItemStack like, int n) {
        ItemStack model = like.copyWithCount(1);
        for (ItemStack s : p.getInventory().items) {
            if (n <= 0) return;
            if (!ItemStack.isSameItemSameComponents(s, model)) continue;
            int t = Math.min(n, s.getCount());
            s.shrink(t);
            n -= t;
        }
    }
}
