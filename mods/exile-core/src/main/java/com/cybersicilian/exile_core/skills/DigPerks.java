package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.event.NicheActs;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.BrushItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BrushableBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Digging's perks (#2421, #1821):
 * <ul>
 *   <li><b>Backfill</b>: the last 64 blocks you dug with a shovel are remembered; hit the floor of one of those holes
 *       with a shovel and every remembered hole within 4 blocks that still stands open fills back as it was.</li>
 *   <li><b>Sinkhole</b>: crouch three times within a second and a half, and the two shovel-soft blocks (dirt, sand,
 *       gravel and the like) under the foe you look at, within 12 blocks, give way; once every five seconds.</li>
 *   <li><b>Steady Brush</b>: a brush never breaks a find — breaking a suspicious block while holding a brush
 *       delivers its buried item intact, and the brush never snaps mid-brush.</li>
 * </ul>
 */
public final class DigPerks {
    public static final String BACKFILL = "digging.backfill", SINKHOLE = "digging.sinkhole",
            STEADY_BRUSH = "digging.steady_brush";
    static final int REMEMBER = 64, STAMPS = 3, STAMP_WINDOW = 30, SINK_EVERY = 100;
    static final double FILL_REACH = 4, SINK_REACH = 12;

    private record Dug(ResourceKey<Level> where, BlockPos pos, BlockState was) {}

    private static final Map<UUID, Deque<Dug>> DUG = new ConcurrentHashMap<>();
    /** Sinkhole: the game times of each player's recent crouches, and whether they crouched last tick. */
    private static final Map<UUID, Deque<Long>> STAMPED = new ConcurrentHashMap<>();
    private static final Map<UUID, Boolean> CROUCHED = new ConcurrentHashMap<>();

    private DigPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(DigPerks::onBreak);
        NeoForge.EVENT_BUS.addListener(DigPerks::onHit);
        NeoForge.EVENT_BUS.addListener(DigPerks::onTick);
        NeoForge.EVENT_BUS.addListener(DigPerks::onBrushTick);
    }

    /** Steady Brush: keep a brush from snapping on its last point of wear while brushing. */
    private static void onBrushTick(LivingEntityUseItemEvent.Tick e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !(e.getItem().getItem() instanceof BrushItem)
                || !ExileSkills.has(p, STEADY_BRUSH) || !NicheActs.real(p)) return;
        ItemStack brush = e.getItem();
        if (brush.isDamageableItem() && brush.getDamageValue() >= brush.getMaxDamage() - 1) {
            brush.setDamageValue(Math.max(0, brush.getMaxDamage() - 2));
        }
    }

    private static void onBreak(BlockEvent.BreakEvent e) {
        if (!(e.getPlayer() instanceof ServerPlayer p)) return;
        if (e.getLevel() instanceof ServerLevel sl && sl.getBlockEntity(e.getPos()) instanceof BrushableBlockEntity brushable
                && (p.getMainHandItem().getItem() instanceof BrushItem || p.getOffhandItem().getItem() instanceof BrushItem)
                && ExileSkills.has(p, STEADY_BRUSH) && NicheActs.real(p)) {
            brushable.unpackLootTable(p);
            ItemStack find = brushable.getItem().copy();
            if (!find.isEmpty()) {
                Block.popResource(sl, e.getPos(), find);
                sl.playSound(null, e.getPos(), SoundEvents.BRUSH_SAND_COMPLETED, SoundSource.BLOCKS, 1.0F, 1.0F);
            }
            return;
        }
        if (!(p.getMainHandItem().getItem() instanceof ShovelItem)
                || !e.getState().is(BlockTags.MINEABLE_WITH_SHOVEL) || !ExileSkills.has(p, BACKFILL)) return;
        Deque<Dug> dug = DUG.computeIfAbsent(p.getUUID(), k -> new ArrayDeque<>());
        dug.addFirst(new Dug(p.level().dimension(), e.getPos().immutable(), e.getState()));
        while (dug.size() > REMEMBER) dug.removeLast();
    }

    /** Backfill: a shovel's hit on the floor of a hole you dug. */
    private static void onHit(PlayerInteractEvent.LeftClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getAction() != PlayerInteractEvent.LeftClickBlock.Action.START
                || !(p.getMainHandItem().getItem() instanceof ShovelItem) || !ExileSkills.has(p, BACKFILL) || !NicheActs.real(p)) return;
        Deque<Dug> dug = DUG.get(p.getUUID());
        if (dug == null) return;
        Level level = p.level();
        BlockPos hole = e.getPos().above();
        if (dug.stream().noneMatch(d -> d.where() == level.dimension() && d.pos().equals(hole))) return;
        int filled = 0;
        for (var it = dug.iterator(); it.hasNext(); ) {
            Dug d = it.next();
            if (d.where() != level.dimension() || !d.pos().closerThan(hole, FILL_REACH)) continue;
            it.remove();
            if (!level.getBlockState(d.pos()).canBeReplaced() || !level.mayInteract(p, d.pos())) continue;
            level.setBlockAndUpdate(d.pos(), d.was());
            filled++;
        }
        if (filled > 0) {
            level.playSound(null, hole, SoundEvents.ROOTED_DIRT_PLACE, SoundSource.BLOCKS, 1.0F, 0.8F);
            e.setCanceled(true);
        }
    }

    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        boolean crouched = p.isShiftKeyDown(), was = Boolean.TRUE.equals(CROUCHED.put(p.getUUID(), crouched));
        if (!crouched || was || !p.onGround() || !ExileSkills.has(p, SINKHOLE)) return;
        long now = p.level().getGameTime();
        Deque<Long> stamps = STAMPED.computeIfAbsent(p.getUUID(), k -> new ArrayDeque<>());
        stamps.addLast(now);
        while (!stamps.isEmpty() && now - stamps.peekFirst() > STAMP_WINDOW) stamps.removeFirst();
        if (stamps.size() < STAMPS) return;
        stamps.clear();
        Mob foe = sighted(p);
        if (foe != null && NicheActs.real(p) && NicheActs.rationed(p, "sinkhole", SINK_EVERY)) sink(p, foe);
    }

    /** The hostile under the crosshair within reach, nearest first. */
    private static Mob sighted(ServerPlayer p) {
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        Mob best = null;
        double bestDist = Double.MAX_VALUE;
        for (Mob m : p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(SINK_REACH),
                m -> m instanceof Enemy && m.isAlive() && !m.getType().is(Tags.EntityTypes.BOSSES) && p.hasLineOfSight(m))) {
            Vec3 to = m.getBoundingBox().getCenter().subtract(eye);
            double dist = to.length();
            if (dist <= SINK_REACH && look.dot(to.normalize()) > 0.96 && dist < bestDist) {
                best = m;
                bestDist = dist;
            }
        }
        return best;
    }

    private static void sink(ServerPlayer p, Mob foe) {
        ServerLevel level = p.serverLevel();
        BlockPos under = foe.blockPosition().below();
        boolean gave = false;
        for (int dy = 0; dy < 2; dy++) {
            BlockPos at = under.below(dy);
            BlockState s = level.getBlockState(at);
            if (!s.is(BlockTags.MINEABLE_WITH_SHOVEL) || level.getBlockEntity(at) != null || !level.mayInteract(p, at)) break;
            level.destroyBlock(at, true, p);
            gave = true;
        }
        if (gave) level.playSound(null, under, SoundEvents.GRAVEL_BREAK, SoundSource.BLOCKS, 1.2F, 0.6F);
    }
}
