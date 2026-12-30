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
    /** Maximum loose blocks released in one server tick. */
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
        ServerPerkTicks.add(e -> release((ServerPlayer)e.getEntity()));
        NeoForge.EVENT_BUS.addListener(KnackPerks::onIncoming);
        NeoForge.EVENT_BUS.addListener(KnackPerks::onImpact);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST,KnackPerks::pack);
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
        if (!ExileSkills.has(p, STALACTITE_DROP) || !BuilderPlans.mayEdit(p,e.getPos())) return;
        DROPS.put(p,new Drop(com.cybersicilian.exile_core.character.Characters.id(p),p.level().dimension(),
                e.getPos().immutable(),p.level().getGameTime()+12));
        com.cybersicilian.exile_core.cue.Cue.mark(p,e.getPos());
        e.setCanceled(true);
    }

    private record Drop(java.util.UUID owner, net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> world,
                        BlockPos origin,long at) {}
    private static final java.util.WeakHashMap<ServerPlayer,Drop> DROPS=new java.util.WeakHashMap<>();
    private static final java.util.WeakHashMap<ServerPlayer,Collapse> CAVES=new java.util.WeakHashMap<>();

    /** Vanilla falling blocks subtract .04 and damp the motion by .98 per tick. */
    static double horizontalTime(double height) {
        double speed=0, horizontal=0, weight=1;
        for (int i=0;i<600 && height>0;i++) {
            speed+=.04;
            horizontal+=weight*Math.min(1,height/speed);
            height-=speed;
            speed*=.98;
            weight*=.98;
        }
        return Math.max(1,horizontal);
    }

    private static void release(ServerPlayer p) {
        var cave=CAVES.get(p);
        if (cave!=null && !cave.advance(p)) CAVES.remove(p);
        var drop=DROPS.get(p);
        if (drop==null || drop.at()>p.level().getGameTime()) return;
        DROPS.remove(p);
        var level=p.serverLevel();
        if (!p.isAlive() || !com.cybersicilian.exile_core.character.Characters.is(p,drop.owner())
                || level.dimension()!=drop.world() || !ExileSkills.has(p,STALACTITE_DROP)
                || !drop.origin().closerThan(p.blockPosition(),10) || !level.hasChunkAt(drop.origin())
                || !hanging(level.getBlockState(drop.origin()))) return;
        var top=drop.origin();
        while (hanging(level.getBlockState(top.above()))) top=top.above();
        var aim=p.pick(20,1,false).getLocation();
        for (var at=top;hanging(level.getBlockState(at));at=at.below()) {
            if (!BuilderPlans.mayEdit(p,at)) break;
            var state=level.getBlockState(at);
            if (NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.level.BlockEvent.BreakEvent(level,at,state,p)).isCanceled()
                    || level.getBlockState(at)!=state) break;
            var piece=FallingBlockEntity.fall(level,at,state);
            if (aim.y<at.getY()) {
                double time=horizontalTime(at.getY()-aim.y);
                var v=aim.subtract(at.getCenter()).multiply(1/time,0,1/time);
                piece.setDeltaMovement(v.lengthSqr()>1 ? v.normalize() : v);
            }
            var thick=state.getValue(PointedDripstoneBlock.THICKNESS);
            if (thick==DripstoneThickness.TIP || thick==DripstoneThickness.TIP_MERGE) {
                piece.setHurtsEntities(Math.max(1+top.getY()-at.getY(),6),40);
                break;
            }
        }
    }

    private static boolean loose(BlockState state) {
        return state.is(net.minecraft.tags.BlockTags.SAND) || state.is(Blocks.GRAVEL);
    }

    /** Traverse connected ceiling cells and their overburden. Never tunnel into a supported side wall. */
    private static final class Collapse {
        final java.util.UUID who;
        final net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> world;
        final java.util.ArrayDeque<BlockPos> next=new java.util.ArrayDeque<>();
        final java.util.Set<BlockPos> visited=new java.util.HashSet<>();

        Collapse(ServerPlayer p,BlockPos start) {
            who=com.cybersicilian.exile_core.character.Characters.id(p);
            world=p.level().dimension();
            next.add(start);
        }

        boolean advance(ServerPlayer p) {
            var l=p.serverLevel();
            if (!p.isAlive() || l.dimension()!=world || !com.cybersicilian.exile_core.character.Characters.is(p,who)
                    || !ExileSkills.has(p,CAVE_IN)) return false;
            for(int n=0;n<CAVE_IN_MAX && !next.isEmpty();n++) {
                var at=next.removeFirst();
                if (visited.contains(at) || !l.hasChunkAt(at) || !loose(l.getBlockState(at))
                        || !FallingBlock.isFree(l.getBlockState(at.below())) || !BuilderPlans.mayEdit(p,at)) continue;
                var state=l.getBlockState(at);
                if (NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.level.BlockEvent.BreakEvent(l,at,state,p)).isCanceled()
                        || l.getBlockState(at)!=state) continue;
                visited.add(at);
                var piece=FallingBlockEntity.fall(l,at,state);
                piece.setHurtsEntities(2,40);
                next.add(at.above());
                for (var d:Direction.Plane.HORIZONTAL) next.add(at.relative(d));
            }
            return !next.isEmpty();
        }
    }

    private static void caveIn(ServerPlayer p,BlockPos struck,PlayerInteractEvent.LeftClickBlock e) {
        var level=p.serverLevel();
        if (!loose(level.getBlockState(struck)) || struck.getY()<=p.getY()
                || !FallingBlock.isFree(level.getBlockState(struck.below())) || !ExileSkills.has(p,CAVE_IN)
                || !BuilderPlans.mayEdit(p,struck)) return;
        CAVES.putIfAbsent(p,new Collapse(p,struck.immutable()));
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

    private static void pack(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent e) {
        if (e.isCanceled() || e.loadedFromDisk() || !(e.getEntity() instanceof Snowball ball)
                || !(ball.getOwner() instanceof ServerPlayer p) || !ball.getItem().is(Items.SNOWBALL)
                || !NicheActs.real(p) || !ExileSkills.has(p,ICE_CORE)) return;
        var ice = p.getOffhandItem();
        if ((ice.is(Items.ICE) || ice.is(Items.PACKED_ICE) || ice.is(Items.BLUE_ICE))
                && ball.addTag("exile_ice_core") && !p.getAbilities().instabuild) ice.shrink(1);
    }

    /** Down the Collar: a snowball thrown by a player with it leaves the player it hits frosted and shivering. */
    private static void onImpact(ProjectileImpactEvent e) {
        if (e.isCanceled() || !(e.getProjectile() instanceof Snowball ball) || !(ball.getOwner() instanceof ServerPlayer p)
                || !(e.getRayTraceResult() instanceof EntityHitResult hit) || !(hit.getEntity() instanceof Player friend)
                || friend == p) return;
        if (ball.getTags().contains("exile_ice_core"))
            friend.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN, 60, 1), p);
        if (!ExileSkills.has(p, DOWN_THE_COLLAR)) return;
        friend.setTicksFrozen(Math.max(friend.getTicksFrozen(), SHIVER));
        p.serverLevel().sendParticles(ParticleTypes.SNOWFLAKE, friend.getX(), friend.getY(1.0), friend.getZ(), 10, 0.2, 0.1, 0.2, 0.01);
    }
}
