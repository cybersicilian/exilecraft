package com.cybersicilian.exile_core.crime;

import com.cybersicilian.exile.rules.crime.Crime;
import com.cybersicilian.exile.rules.crime.CrimeKind;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.event.CrimeActs;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.skills.ExileSkills;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.FireChargeItem;
import net.minecraft.world.item.FlintAndSteelItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractBannerBlock;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Arson (#1501): a fire set with flint and steel or a fire charge on a flammable block in a hostile camp (no crime), or
 * in a room the law says someone else owns (reported as {@link CrimeKind#ARSON} with whoever sees). Your own home
 * counts for nothing. Fire spread is vanilla's random tick and fires no event, so only the lighting counts.
 * <ul>
 *   <li>Bonus: {@value #FIRE_DAMAGE} takes that share off fire's damage to you (to any creature that has it).</li>
 *   <li>20 Slow Burn: light it sneaking and it smoulders (a wisp of smoke) for half a minute before it flames; the
 *       arson is judged at the flame, so a witness who arrives after can't name you.</li>
 *   <li>70 Smoke Them Out: creatures within 8 blocks of a fire you set run for the nearest door, or away.</li>
 *   <li>99 Pyromaniac: standing within 4 blocks of a fire you set heals you, half a heart every two seconds.</li>
 *   <li>Strike Anywhere: flint in one hand and any tool in the other strikes a spark.</li>
 *   <li>Backdraft: opening a door on a burning room throws a gout of flame at the creatures before it (never a player).</li>
 *   <li>Burn It Down: a hostile camp you set alight breaks: its fighters within 32 blocks flee, its banners fall.</li>
 * </ul>
 * Firebomb (45) and its radius are {@link Firebomb}, Fuse Trail is {@link FuseTrail} (#1552); Not Me waits on the law (#1427).
 */
public final class Arson {
    public static final String STRIKE_ANYWHERE = "arson.strike_anywhere", BACKDRAFT = "arson.backdraft",
            BURN_IT_DOWN = "arson.burn_it_down", FIRE_DAMAGE = "arson.fire_damage", NOT_ME = "arson.not_me";
    public static final int SLOW_BURN = 20, SMOKE_THEM_OUT = 70, PYROMANIAC = 99;
    static final int SMOULDER_TICKS = 600, SITE_TICKS = 6000, HEAL_EVERY = 40, MAX_SITES = 8, ARSON_GAP = 200;
    static final double WITNESS_RADIUS = 16, SMOKE_REACH = 8, CAMP_REACH = 32, HEAL_REACH = 4, BACKDRAFT_REACH = 3;
    /** On a smouldering wisp: who lit it, the block it will set alight, and the face it smoulders on. */
    static final String SMOULDER = "exile_smoulder_by", SMOULDER_AT = "exile_smoulder_at", SMOULDER_FACE = "exile_smoulder_face";

    /** A fire a player set: Pyromaniac's ground. */
    record Site(ResourceKey<Level> dim, BlockPos pos, long tick) {}

    private static final Map<UUID, Deque<Site>> SITES = new HashMap<>();

    public Arson() {}

    static int level(ServerPlayer p) { return CrimeActs.level(p, "arson"); }

    // ---- lighting ----------------------------------------------------------------------------------------------

    /** Flint and steel, a fire charge, or Strike Anywhere's flint and tool, set against a flammable block. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onLight(PlayerInteractEvent.RightClickBlock e) {
        if (e.isCanceled() || !(e.getLevel() instanceof ServerLevel level) || !NicheActs.real(e.getEntity())) return;
        ServerPlayer p = (ServerPlayer) e.getEntity();
        Direction face = e.getFace() == null ? Direction.UP : e.getFace();
        BlockPos pos = e.getPos();
        if (!kindling(level, pos, face)) return;
        Item held = e.getItemStack().getItem();
        boolean starter = held instanceof FlintAndSteelItem || held instanceof FireChargeItem;
        boolean spark = !starter && e.getHand() == InteractionHand.MAIN_HAND && strikes(p);
        if (!starter && !spark) return;
        if (p.isShiftKeyDown() && level(p) >= SLOW_BURN && arsonAt(p, level, pos)) {
            spend(p, e.getHand(), spark);
            smoulder(p, level, pos, face);
        } else if (spark) {
            spend(p, e.getHand(), true);
            level.setBlock(pos.relative(face), BaseFireBlock.getState(level, pos.relative(face)), 11);
            level.playSound(null, pos, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 1.0F, 1.2F);
            setAlight(p, level, pos);
            FireSpread.start(p, level, pos, pos.relative(face));
        } else {
            // Vanilla places the flame after RightClickBlock and can still be cancelled.
            level.getServer().tell(new net.minecraft.server.TickTask(level.getServer().getTickCount() + 1, () -> {
                if (p.isRemoved() || p.level() != level || !level.hasChunkAt(pos.relative(face))
                        || !(level.getBlockState(pos.relative(face)).getBlock() instanceof BaseFireBlock)) return;
                setAlight(p, level, pos);
                FireSpread.start(p, level, pos, pos.relative(face));
            }));
            return;
        }
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
    }

    static boolean kindling(ServerLevel level, BlockPos pos, Direction face) {
        return level.getBlockState(pos).isFlammable(level, pos, face) && BaseFireBlock.canBePlacedAt(level, pos.relative(face), face);
    }

    /** Strike Anywhere: flint in the off hand and a tool in the main hand. */
    static boolean strikes(ServerPlayer p) {
        return ExileSkills.has(p, STRIKE_ANYWHERE) && p.getOffhandItem().is(Items.FLINT) && p.getMainHandItem().is(Tags.Items.TOOLS);
    }

    /** What a lighting costs: a fire charge, the starter's wear, or (a spark) the tool's wear. */
    private static void spend(ServerPlayer p, InteractionHand hand, boolean spark) {
        ItemStack used = spark ? p.getMainHandItem() : p.getItemInHand(hand);
        if (used.getItem() instanceof FireChargeItem) used.consume(1, p);
        else used.hurtAndBreak(1, p, spark ? net.minecraft.world.entity.EquipmentSlot.MAINHAND
                : LivingEntity.getSlotForHand(hand));
    }

    /** Whether a fire here would be arson: a hostile camp, or a room someone else owns; never a player's home. */
    static boolean arsonAt(ServerPlayer p, ServerLevel level, BlockPos pos) {
        if (NicheActs.homeOwnerAt(level, pos).isPresent()) return false;
        if (CrimeActs.inCamp(level, pos)) return true;
        return ExileServices.crimes().ownerOf(level, pos).map(o -> !Characters.is(p, o)).orElse(false);
    }

    /**
     * A fire set to the flammable block at {@code pos}. A hostile camp's trains Arson and is no crime; a room the law
     * says someone else owns trains it and reports {@link CrimeKind#ARSON} with whoever sees now. True when it was arson.
     */
    public static boolean setAlight(ServerPlayer p, ServerLevel level, BlockPos pos) {
        if (!arsonAt(p, level, pos)) return false;
        boolean camp = CrimeActs.inCamp(level, pos);
        Optional<UUID> owner = camp ? Optional.empty() : ExileServices.crimes().ownerOf(level, pos);
        owner.ifPresent(o -> report(p, level, pos, o));
        if (NicheActs.rationed(p, "arson", ARSON_GAP)) {
            NicheActs.credit(p, CrimeActs.ARSON, BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()), 0);
            if (camp && ExileSkills.has(p, BURN_IT_DOWN)) burnItDown(level, pos);
        }
        site(p, level, pos);
        if (level(p) >= SMOKE_THEM_OUT) smokeOut(level, pos);
        return true;
    }

    // ---- Slow Burn ---------------------------------------------------------------------------------------------

    /** A wisp of smoke over the block for half a minute; when it's gone, the block flames and the arson is judged. */
    public static AreaEffectCloud smoulder(ServerPlayer p, ServerLevel level, BlockPos pos, Direction face) {
        BlockPos air = pos.relative(face);
        AreaEffectCloud wisp = new AreaEffectCloud(level, air.getX() + 0.5, air.getY(), air.getZ() + 0.5);
        wisp.setRadius(0.5F);
        wisp.setRadiusPerTick(0F);
        wisp.setWaitTime(0);
        wisp.setDuration(SMOULDER_TICKS);
        wisp.setParticle(ParticleTypes.SMOKE);
        wisp.getPersistentData().putUUID(SMOULDER, Characters.id(p));
        wisp.getPersistentData().putLong(SMOULDER_AT, pos.asLong());
        wisp.getPersistentData().putByte(SMOULDER_FACE, (byte) face.get3DDataValue());
        level.addFreshEntity(wisp);
        level.playSound(null, pos, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 0.5F, 0.6F);
        return wisp;
    }

    /** A wisp burnt out (not unloaded): its block flames, and its lighter, if about, answers for it now. */
    @SubscribeEvent
    public void onWispGone(EntityLeaveLevelEvent e) {
        if (!(e.getEntity() instanceof AreaEffectCloud wisp) || !(e.getLevel() instanceof ServerLevel level)
                || !wisp.getPersistentData().hasUUID(SMOULDER) || wisp.getRemovalReason() != Entity.RemovalReason.DISCARDED) return;
        UUID by = wisp.getPersistentData().getUUID(SMOULDER);
        BlockPos pos = BlockPos.of(wisp.getPersistentData().getLong(SMOULDER_AT));
        Direction face = Direction.from3DDataValue(wisp.getPersistentData().getByte(SMOULDER_FACE));
        level.getServer().execute(() -> flame(level, pos, face, by));
    }

    /** The smouldering face catches, if the block is still there to burn and the air beside it still open. */
    static void flame(ServerLevel level, BlockPos pos, Direction face, UUID by) {
        if (!kindling(level, pos, face)) return;
        level.setBlock(pos.relative(face), BaseFireBlock.getState(level, pos.relative(face)), 11);
        ServerPlayer p = Characters.awake(level.getServer(), by);
        if (p != null && p.level() == level) {
            setAlight(p, level, pos);
            FireSpread.start(p, level, pos, pos.relative(face));
        }
    }

    // ---- what a fire does ----------------------------------------------------------------------------------------

    private static void site(ServerPlayer p, ServerLevel level, BlockPos pos) {
        Deque<Site> mine = SITES.computeIfAbsent(p.getUUID(), u -> new ArrayDeque<>());
        if (mine.size() >= MAX_SITES) mine.pollFirst();
        mine.addLast(new Site(level.dimension(), pos.immutable(), level.getGameTime()));
    }

    /** Smoke Them Out: every creature near runs for the nearest door, or straight away from the fire. */
    public static void smokeOut(ServerLevel level, BlockPos fire) {
        List<BlockPos> doors = new ArrayList<>();
        int r = (int) SMOKE_REACH;
        for (BlockPos b : BlockPos.betweenClosed(fire.offset(-r, -2, -r), fire.offset(r, 2, r))) {
            if (level.getBlockState(b).getBlock() instanceof DoorBlock && level.getBlockState(b.below()).getBlock() != level.getBlockState(b).getBlock()) {
                doors.add(b.immutable());
            }
        }
        Vec3 from = Vec3.atCenterOf(fire);
        for (PathfinderMob m : level.getEntitiesOfClass(PathfinderMob.class, new net.minecraft.world.phys.AABB(fire).inflate(SMOKE_REACH))) {
            BlockPos door = doors.stream().min((a, b) -> Double.compare(a.distToCenterSqr(m.position()), b.distToCenterSqr(m.position()))).orElse(null);
            Vec3 to = door != null ? Vec3.atBottomCenterOf(door) : m.position().add(m.position().subtract(from).normalize().scale(SMOKE_REACH));
            m.setTarget(null);
            m.getNavigation().moveTo(to.x, to.y, to.z, 1.4);
        }
    }

    /** Burn It Down: a camp's fighters flee and its banners fall. */
    public static void burnItDown(ServerLevel level, BlockPos fire) {
        Vec3 from = Vec3.atCenterOf(fire);
        for (PathfinderMob m : level.getEntitiesOfClass(PathfinderMob.class, new net.minecraft.world.phys.AABB(fire).inflate(CAMP_REACH),
                m -> m instanceof Enemy)) {
            Vec3 to = m.position().add(m.position().subtract(from).normalize().scale(CAMP_REACH));
            m.setTarget(null);
            m.getNavigation().moveTo(to.x, to.y, to.z, 1.4);
        }
        int r = 16;
        for (BlockPos b : BlockPos.betweenClosed(fire.offset(-r, -6, -r), fire.offset(r, 10, r))) {
            if (level.hasChunkAt(b) && level.getBlockState(b).getBlock() instanceof AbstractBannerBlock
                    && CrimeActs.inCamp(level,b) && NicheActs.homeOwnerAt(level,b).isEmpty())
                level.destroyBlock(b, true);
        }
    }

    static void report(ServerPlayer p, ServerLevel level, BlockPos pos, UUID owner) {
        ExileServices.crimes().report(level, pos, Crime.of(CrimeKind.ARSON, Characters.id(p), owner, 0),
                ExileServices.sight().witnesses(level, p, WITNESS_RADIUS).stream().map(LivingEntity::getUUID).toList());
    }

    /** Wait for the door to actually open. A locked or cancelled use cannot trigger a draft. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onDoor(PlayerInteractEvent.RightClickBlock e) {
        if (e.isCanceled() || !(e.getLevel() instanceof ServerLevel level) || !(e.getEntity() instanceof ServerPlayer p)
                || !NicheActs.real(p) || e.getHand() != InteractionHand.MAIN_HAND) return;
        BlockState state = level.getBlockState(e.getPos());
        if (!(state.getBlock() instanceof DoorBlock) || state.getValue(DoorBlock.OPEN) || !ExileSkills.has(p, BACKDRAFT)) return;
        BlockPos base = state.getValue(DoorBlock.HALF) == net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER
                ? e.getPos().below() : e.getPos();
        var facing = state.getValue(DoorBlock.FACING);
        var normal = Vec3.atLowerCornerOf(facing.getNormal());
        Direction front = p.position().subtract(base.getCenter()).dot(normal) >= 0 ? facing : facing.getOpposite();
        level.getServer().tell(new net.minecraft.server.TickTask(level.getServer().getTickCount() + 1, () -> {
            if (!level.hasChunkAt(base)) return;
            var opened = level.getBlockState(base);
            if (opened.is(state.getBlock()) && opened.getValue(DoorBlock.OPEN)) backdraft(level, base, front);
        }));
    }

    private static boolean clear(ServerLevel level, Vec3 from, Vec3 to) {
        return level.clip(new net.minecraft.world.level.ClipContext(from, to,
                net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE,
                net.minecraft.world.phys.shapes.CollisionContext.empty())).getType() == net.minecraft.world.phys.HitResult.Type.MISS;
    }

    static boolean backdraft(ServerLevel level, BlockPos door, Direction front) {
        Vec3 center = Vec3.atBottomCenterOf(door).add(0, 1, 0);
        Vec3 axis = Vec3.atLowerCornerOf(front.getNormal());
        int r = (int) BACKDRAFT_REACH;
        boolean burning = false;
        for (BlockPos b : BlockPos.betweenClosed(door.offset(-r, -1, -r), door.offset(r, 2, r))) {
            Vec3 offset = b.getCenter().subtract(center);
            if (offset.dot(axis) >= 0 || offset.lengthSqr() > r*r || !level.hasChunkAt(b)
                    || !(level.getBlockState(b).getBlock() instanceof BaseFireBlock)) continue;
            if (clear(level, center, b.getCenter())) { burning = true; break; }
        }
        if (!burning) return false;
        for (LivingEntity v : level.getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(door).inflate(r),
                v -> !(v instanceof Player) && v.isAlive())) {
            Vec3 to = v.getBoundingBox().getCenter();
            Vec3 delta = to.subtract(center);
            if (delta.lengthSqr() > r*r || delta.dot(axis) <= 0 || !clear(level, center, to)) continue;
            v.igniteForSeconds(5);
            v.hurt(level.damageSources().inFire(), 4.0F);
        }
        level.playSound(null, door, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 1, .7f);
        for (int i = 1; i <= r * 3; i++) {
            var at = center.add(axis.scale(i / 3.0));
            if (!clear(level, center, at)) break;
            level.sendParticles(ParticleTypes.FLAME, at.x, at.y, at.z, 4, .15, .3, .15, .03);
        }
        return true;
    }

    // ---- bonus and Pyromaniac ------------------------------------------------------------------------------------

    @SubscribeEvent
    public void onBurn(LivingIncomingDamageEvent e) {
        // Any creature's: an elite, an invader or gear on a mob may grant the stat as well as a player's trained level.
        LivingEntity burnt = e.getEntity();
        if (burnt.level().isClientSide() || !e.getSource().is(DamageTypeTags.IS_FIRE)) return;
        double off = Mth.clamp(ExileSkills.bonus(burnt, FIRE_DAMAGE), 0, 1);
        if (off > 0) e.setAmount((float) (e.getAmount() * (1 - off)));
    }

    /** Every two seconds, for a player with fires set: Pyromaniac heals beside one still burning. */
    @SubscribeEvent
    public void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % HEAL_EVERY != 0) return;
        Deque<Site> mine = SITES.get(p.getUUID());
        if (mine == null) return;
        long now = p.level().getGameTime();
        mine.removeIf(s -> now - s.tick() > SITE_TICKS);
        if (mine.isEmpty()) {
            SITES.remove(p.getUUID());
            return;
        }
        if (p.getHealth() < p.getMaxHealth() && level(p) >= PYROMANIAC && byOwnFire(p, mine)) p.heal(1.0F);
    }

    static boolean byOwnFire(ServerPlayer p, Deque<Site> mine) {
        BlockPos at = p.blockPosition();
        boolean near = mine.stream().anyMatch(s -> s.dim().equals(p.level().dimension()) && s.pos().closerThan(at, HEAL_REACH * 3));
        if (!near) return false;
        int r = (int) HEAL_REACH;
        for (BlockPos b : BlockPos.betweenClosed(at.offset(-r, -2, -r), at.offset(r, 2, r))) {
            if (p.level().getBlockState(b).getBlock() instanceof BaseFireBlock) return true;
        }
        return false;
    }

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent e) { SITES.remove(e.getEntity().getUUID()); }

    @SubscribeEvent
    public void onStopped(ServerStoppedEvent e) { SITES.clear(); }
}
