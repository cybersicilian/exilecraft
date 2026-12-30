package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.event.NicheActs;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.PointedDripstoneBlock;
import net.minecraft.world.level.block.WebBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DripstoneThickness;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Small knacks of the hand (#2421), each on one thing the player already does: Trapfinding's Cut Loose (a web breaks in
 * one swing), Spelunking's Stalactite Drop (strike hanging dripstone and it falls), Pest Control's Swatter (a book or
 * paper kills vermin in one swat) and Snowball Fights' Down the Collar (a snowball that hits a player leaves them
 * shivering; thrown with ice in the off hand, Ice Core slows them too) and Spelunking's Cave-In (strike a loose ceiling and it all comes down).
 */
public final class KnackPerks {
    public static final String CUT_LOOSE = "trapfinding.cut_loose", STALACTITE_DROP = "spelunking.stalactite_drop",
            SWATTER = "pest_control.swatter", DOWN_THE_COLLAR = "snowball_fights.down_the_collar", ICE_CORE = "snowball_fights.ice_core", CAVE_IN = "spelunking.cave_in";
    /** Cave-In: the most of a loose ceiling one strike brings down. */
    static final int CAVE_IN_MAX = 32;
    static final TagKey<EntityType<?>> VERMIN = TagKey.create(Registries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "vermin"));
    static final TagKey<net.minecraft.world.level.block.Block> BINDINGS = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID,"bindings"));
    /** Cut Loose: a dig speed that takes any web in one swing, bare-handed (hardness 4 needs over 400). */
    static final float CUT_LOOSE_SPEED = 1000F;
    /** Down the Collar: frost ticks a hit leaves, just under the 140 that would start freeze damage. */
    static final int SHIVER = 130;

    private KnackPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(KnackPerks::escape);
        NeoForge.EVENT_BUS.addListener(KnackPerks::onBreakSpeed);
        NeoForge.EVENT_BUS.addListener(KnackPerks::onStrike);
        NeoForge.EVENT_BUS.addListener(KnackPerks::onIncoming);
        NeoForge.EVENT_BUS.addListener(KnackPerks::onImpact);
    }

    // Only a snare applied by a known source may be cut. Do not clear potions or ordinary cold.
    private record Binding(net.minecraft.world.effect.MobEffectInstance effect,int amp,long until) {}
    private static final java.util.Map<ServerPlayer,Binding> CAUGHT = new java.util.WeakHashMap<>();

    public static void caught(LivingEntity target, net.minecraft.world.effect.MobEffectInstance effect, LivingEntity source) {
        if (!(target instanceof ServerPlayer p)) {
            target.addEffect(effect,source);
            return;
        }
        var old=p.getEffect(effect.getEffect());
        boolean ours=old==null || CAUGHT.containsKey(p) && CAUGHT.get(p).effect()==old;
        if (p.addEffect(effect,source) && ours && ExileSkills.has(p,CUT_LOOSE)) {
            var active=p.getEffect(effect.getEffect());
            if (active!=null) CAUGHT.put(p,new Binding(active,active.getAmplifier(),p.level().getGameTime()+active.getDuration()));
        }
    }

    private static void escape(net.neoforged.neoforge.event.tick.PlayerTickEvent.Post e) {
        if (CAUGHT.isEmpty() || !(e.getEntity() instanceof ServerPlayer p)) return;
        Binding hold=CAUGHT.get(p);
        if (hold==null) return;
        var effect=hold.effect();
        if (p.getEffect(effect.getEffect())!=effect || effect.getAmplifier()!=hold.amp()
                || p.level().getGameTime()+effect.getDuration()>hold.until()+1) {
            CAUGHT.remove(p);
        } else if (p.swinging && p.swingTime==1 && ExileSkills.has(p,CUT_LOOSE)) {
            CAUGHT.remove(p);
            p.removeEffect(effect.getEffect());
        }
    }

    private static void onBreakSpeed(PlayerEvent.BreakSpeed e) {
        if (!(e.getState().getBlock() instanceof WebBlock) && !e.getState().is(BINDINGS) || !(e.getEntity() instanceof ServerPlayer p)
                || !ExileSkills.has(p, CUT_LOOSE)) return;
        e.setNewSpeed(Math.max(e.getNewSpeed(), CUT_LOOSE_SPEED));
    }

    /** Stalactite Drop: a strike on hanging dripstone brings the whole stalactite down from its base, tip first to hurt. */
    private static void onStrike(PlayerInteractEvent.LeftClickBlock e) {
        if (e.getAction() != PlayerInteractEvent.LeftClickBlock.Action.START || !(e.getEntity() instanceof ServerPlayer p)
                || !NicheActs.real(p)) return;
        if (!hanging(e.getLevel().getBlockState(e.getPos()))) { caveIn(p, e.getPos(), e); return; }
        if (!ExileSkills.has(p, STALACTITE_DROP)) return;
        ServerLevel level = p.serverLevel();
        BlockPos top = e.getPos();
        while (hanging(level.getBlockState(top.above()))) top = top.above();
        BlockPos.MutableBlockPos at = top.mutable();
        BlockState s = level.getBlockState(at);
        // As vanilla drops a stalactite that lost its hold: each piece falls, and the tip hurts by the column's length.
        while (hanging(s)) {
            FallingBlockEntity piece = FallingBlockEntity.fall(level, at, s);
            DripstoneThickness thick = s.getValue(PointedDripstoneBlock.THICKNESS);
            if (thick == DripstoneThickness.TIP || thick == DripstoneThickness.TIP_MERGE) {
                piece.setHurtsEntities(Math.max(1 + top.getY() - at.getY(), 6), 40);
                break;
            }
            at.move(Direction.DOWN);
            s = level.getBlockState(at);
        }
        e.setCanceled(true);
    }

    /**
     * Cave-In: a strike on a loose ceiling (sand, gravel, anything that falls) with open air under it brings the
     * struck block and every loose block stacked above it down at once.
     */
    private static void caveIn(ServerPlayer p, BlockPos struck, PlayerInteractEvent.LeftClickBlock e) {
        ServerLevel level = p.serverLevel();
        BlockState s = level.getBlockState(struck);
        if (!(s.getBlock() instanceof FallingBlock) || !FallingBlock.isFree(level.getBlockState(struck.below()))
                || !ExileSkills.has(p, CAVE_IN)) return;
        BlockPos.MutableBlockPos at = struck.mutable();
        for (int n = 0; n < CAVE_IN_MAX && s.getBlock() instanceof FallingBlock; n++) {
            FallingBlockEntity.fall(level, at, s);
            at.move(Direction.UP);
            s = level.getBlockState(at);
        }
        e.setCanceled(true);
    }

    private static boolean hanging(BlockState s) {
        return s.is(Blocks.POINTED_DRIPSTONE) && s.getValue(PointedDripstoneBlock.TIP_DIRECTION) == Direction.DOWN;
    }

    /** Swatter: a blow with a book or a sheet of paper in hand kills vermin outright. */
    private static void onIncoming(LivingIncomingDamageEvent e) {
        LivingEntity hit = e.getEntity();
        if (!hit.getType().is(VERMIN) || !(e.getSource().getDirectEntity() instanceof ServerPlayer p)) return;
        ItemStack hand = p.getMainHandItem();
        if (!(hand.is(Items.PAPER) || hand.is(ItemTags.BOOKSHELF_BOOKS)) || !ExileSkills.has(p, SWATTER)) return;
        e.setAmount(Math.max(e.getAmount(), hit.getHealth() + hit.getAbsorptionAmount()));
    }

    /** Down the Collar: a snowball thrown by a player with it leaves the player it hits frosted and shivering. */
    private static void onImpact(ProjectileImpactEvent e) {
        if (!(e.getProjectile() instanceof Snowball ball) || !(ball.getOwner() instanceof ServerPlayer p)
                || !(e.getRayTraceResult() instanceof EntityHitResult hit) || !(hit.getEntity() instanceof Player friend)
                || friend == p) return;
        // Ice Core: thrown with ice in the off hand, the snowball has a core that slows.
        var core = p.getOffhandItem();
        if (core.is(net.minecraft.world.item.Items.ICE) || core.is(net.minecraft.world.item.Items.PACKED_ICE) || core.is(net.minecraft.world.item.Items.BLUE_ICE)) {
            if (ExileSkills.has(p, ICE_CORE)) friend.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN, 60, 1), p);
        }
        if (!ExileSkills.has(p, DOWN_THE_COLLAR)) return;
        friend.setTicksFrozen(Math.max(friend.getTicksFrozen(), SHIVER));
        p.serverLevel().sendParticles(ParticleTypes.SNOWFLAKE, friend.getX(), friend.getY(1.0), friend.getZ(), 10, 0.2, 0.1, 0.2, 0.01);
    }
}
