package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.storage.nearby.NearbySupplies;
import com.cybersicilian.exile_core.anim.Beats;
import com.cybersicilian.exile_core.anim.WorkBeat;
import com.cybersicilian.exile_core.api.OffhandUse;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.compat.UltimineKey;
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
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.BrushItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.level.block.entity.BrushableBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Digging (#2421, #1821). Remember completed digs, never speculative break attempts. */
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
        OffhandUse.register("exile_core.ledger.offhand.brush",
                stack -> stack.getItem() instanceof BrushItem);
        NeoForge.EVENT_BUS.addListener(DigPerks::onDrops);
        NeoForge.EVENT_BUS.addListener(DigPerks::onHit);
        NeoForge.EVENT_BUS.addListener(DigPerks::onTick);
        NeoForge.EVENT_BUS.addListener(DigPerks::onLeave);
    }

    private static void onLeave(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        UUID id = Characters.id(p);
        STAMPED.remove(id);
        CROUCHED.remove(id);
        DUG.remove(id);
    }

    private static void onDrops(BlockDropsEvent e) {
        if (!(e.getBreaker() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        if (e.getBlockEntity() instanceof BrushableBlockEntity site
                && (e.getTool().getItem() instanceof BrushItem || p.getOffhandItem().getItem() instanceof BrushItem)
                && ExileSkills.has(p, STEADY_BRUSH)) {
            // Join the normal drops so cancellation still applies. A spent site has nothing to rescue.
            site.unpackLootTable(p);
            ItemStack find = site.getItem();
            if (find.isEmpty() || e.getDrops().stream().anyMatch(i -> ItemStack.isSameItemSameComponents(i.getItem(),find))) return;
            var v = e.getPos().getCenter();
            var item = new ItemEntity(e.getLevel(), v.x, v.y, v.z, find.copy());
            item.setDefaultPickUpDelay();
            Beats.beat(p, WorkBeat.BRUSH, "field");
            e.getDrops().add(item);
            e.getLevel().playSound(null, e.getPos(), SoundEvents.BRUSH_SAND_COMPLETED, SoundSource.BLOCKS, 1, 1);
            return;
        }
        if (!e.getTool().canPerformAction(ItemAbilities.SHOVEL_DIG) || !loose(e.getState())) return;
        BlockPos pos = e.getPos().immutable();
        if (ExileSkills.has(p, BACKFILL)) {
            Deque<Dug> dug = DUG.computeIfAbsent(Characters.id(p), k -> new ArrayDeque<>());
            dug.removeIf(d -> d.where() == p.level().dimension() && pos.equals(d.pos()));
            dug.addFirst(new Dug(p.level().dimension(), pos, e.getState()));
            while (dug.size() > REMEMBER) dug.removeLast();
        }
        if (p.isSprinting() && !MiningPerks.cuttingSingle() && !UltimineKey.held(p)
                && pos.getY() == p.getBlockY() && pos.distManhattan(p.blockPosition()) == 1
                && ExileSkills.has(p, KnockaboutPerks.MOLE) && canDig(p,pos.above())) {
            MiningPerks.cutSingle(p,pos.above());
        }
    }

    static boolean loose(BlockState s) {
        return s.is(Blocks.DIRT) || s.is(Blocks.GRASS_BLOCK) || s.is(Blocks.COARSE_DIRT)
                || s.is(Blocks.SAND) || s.is(Blocks.RED_SAND) || s.is(Blocks.GRAVEL);
    }

    private static boolean canDig(ServerPlayer p, BlockPos b) {
        if (!p.getMainHandItem().canPerformAction(ItemAbilities.SHOVEL_DIG) || !BuilderPlans.mayEdit(p,b)) return false;
        BlockState s = p.level().getBlockState(b);
        return loose(s) && p.hasCorrectToolForDrops(s);
    }

    /** Fill from the bottom up. Grass needs plain dirt. Leave occupied and unpaid holes available for another swing. */
    private static void onHit(PlayerInteractEvent.LeftClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getAction() != PlayerInteractEvent.LeftClickBlock.Action.START
                || !p.isShiftKeyDown() || e.getFace() != net.minecraft.core.Direction.UP
                || !p.getMainHandItem().canPerformAction(ItemAbilities.SHOVEL_DIG)
                || !ExileSkills.has(p, BACKFILL) || !NicheActs.real(p)) return;
        Deque<Dug> dug = DUG.get(Characters.id(p));
        if (dug == null) return;
        ServerLevel level = p.serverLevel();
        BlockPos hole = e.getPos().above();
        if (!level.isEmptyBlock(hole) || dug.stream().noneMatch(d -> d.where() == level.dimension() && d.pos().equals(hole))) return;
        int filled = 0;
        for (Dug d : dug.stream().filter(d -> d.where() == level.dimension() && d.pos().closerThan(hole,FILL_REACH))
                .sorted(java.util.Comparator.comparingInt(a -> a.pos().getY())).toList()) {
            BlockPos pos = d.pos();
            if (!BuilderPlans.mayEdit(p,pos) || !level.isEmptyBlock(pos)) continue;
            BlockState fill = d.was().is(Blocks.GRASS_BLOCK) ? Blocks.DIRT.defaultBlockState() : d.was().getBlock().defaultBlockState();
            if (!level.getBlockState(pos.below()).isFaceSturdy(level,pos.below(),net.minecraft.core.Direction.UP)
                    || !level.isUnobstructed(fill,pos,CollisionContext.empty())
                    || !level.getEntitiesOfClass(LivingEntity.class,new AABB(pos)).isEmpty()) continue;
            ItemStack wanted = new ItemStack(fill.getBlock());
            ItemStack supply = p.getInventory().items.stream().filter(i -> ItemStack.isSameItemSameComponents(i,wanted))
                    .findFirst().orElse(ItemStack.EMPTY);
            try (var nearby = new NearbySupplies(p)) {
                if (supply.isEmpty() && !nearby.reserve(s -> ItemStack.isSameItemSameComponents(s, wanted), 1)) continue;
                if (!level.setBlockAndUpdate(pos, fill)) continue;
                if (!supply.isEmpty()) supply.shrink(1);
                nearby.commit();
            }
            dug.remove(d);
            filled++;
        }
        if (filled > 0) {
            level.playSound(null, hole, SoundEvents.ROOTED_DIRT_PLACE, SoundSource.BLOCKS, 1.0F, 0.8F);
            e.setCanceled(true);
        }
    }

    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        UUID id = Characters.id(p);
        boolean crouched = p.isShiftKeyDown(), was = Boolean.TRUE.equals(CROUCHED.put(id, crouched));
        if (!crouched || was || !p.onGround() || !p.getMainHandItem().canPerformAction(ItemAbilities.SHOVEL_DIG)
                || !ExileSkills.has(p, SINKHOLE)) return;
        long now = p.level().getGameTime();
        Deque<Long> stamps = STAMPED.computeIfAbsent(id, k -> new ArrayDeque<>());
        stamps.addLast(now);
        while (!stamps.isEmpty() && (now < stamps.peekFirst() || now - stamps.peekFirst() > STAMP_WINDOW)) stamps.removeFirst();
        if (stamps.size() < STAMPS) return;
        stamps.clear();
        Vec3 eye = p.getEyePosition(), end = p.pick(SINK_REACH, 1, false).getLocation();
        var hit = ProjectileUtil.getEntityHitResult(p,eye,end,new AABB(eye,end).inflate(1),
                t -> t.isPickable() && !t.isSpectator(),eye.distanceToSqr(end));
        if (hit != null && hit.getEntity() instanceof Mob foe && NicheActs.real(p)
                && foe.onGround() && !foe.isPassenger() && foe.getBbWidth() < 1 && MishapPerks.foe(p,foe)) sink(p,foe);
    }

    private static void sink(ServerPlayer p, Mob foe) {
        ServerLevel level = p.serverLevel();
        BlockPos under = foe.blockPosition().below(), floor = under.below(2);
        if (!canDig(p,under) || !canDig(p,under.below())
                || !level.getBlockState(floor).isFaceSturdy(level,floor,net.minecraft.core.Direction.UP)) return;
        ItemStack tool = p.getMainHandItem();
        if (tool.isDamageableItem() && tool.getMaxDamage() - tool.getDamageValue() < 2) return;
        Vec3 centre = Vec3.atBottomCenterOf(under.above());
        if (!level.noCollision(foe,foe.getBoundingBox().move(centre.subtract(foe.position())))
                || !NicheActs.rationed(p, "sinkhole", SINK_EVERY)) return;
        MiningPerks.cutSingle(p,under.below());
        if (!level.isEmptyBlock(under.below()) || !canDig(p,under)) return;
        MiningPerks.cutSingle(p,under);
        if (!level.isEmptyBlock(under) || !foe.isAlive()) return;
        foe.teleportTo(centre.x,centre.y,centre.z);
        level.playSound(null, under, SoundEvents.GRAVEL_BREAK, SoundSource.BLOCKS, 1.2F, 0.6F);
    }
}
