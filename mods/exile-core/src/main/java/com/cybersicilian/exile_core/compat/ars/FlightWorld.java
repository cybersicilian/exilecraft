package com.cybersicilian.exile_core.compat.ars;

import com.cybersicilian.exile.rules.scene.V3;
import com.cybersicilian.exile.rules.spellcraft.*;
import com.hollingsworth.arsnouveau.api.event.EffectResolveEvent;
import com.hollingsworth.arsnouveau.api.event.SpellProjectileHitEvent;
import com.hollingsworth.arsnouveau.api.event.SpellResolveEvent;
import com.hollingsworth.arsnouveau.api.spell.SpellResolver;
import com.hollingsworth.arsnouveau.common.entity.EntityProjectileSpell;
import com.hollingsworth.arsnouveau.common.spell.effect.EffectHarm;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.EventHooks;

/** The world adapter does no damage or block edits. Native glyphs resolve through their normal event pipeline. */
final class FlightWorld implements FlightField {
    private final ServerLevel world;
    private final ServerPlayer owner;
    private final EntityProjectileSpell bolt;
    private final Flight plan;
    private final ClipContext.Block shape;
    private final FlightPath path;
    private static final Map<SpellResolver,FlightWorld> resolving=new IdentityHashMap<>();
    private boolean resolved, harmed;
    private float beforeHarm;

    static void init() {
        var bus=NeoForge.EVENT_BUS;
        bus.addListener((SpellResolveEvent.Post e) -> {
            if (!(e.world instanceof ServerLevel)) return;
            var w=resolving.get(e.resolver);
            if (w!=null) w.resolved=true;
        });
        bus.addListener((EffectResolveEvent.Pre e) -> {
            if (!(e.world instanceof ServerLevel) || !(e.resolveEffect instanceof EffectHarm)) return;
            var w=resolving.get(e.resolver);
            if (w!=null && e.rayTraceResult instanceof EntityHitResult hit && hit.getEntity() instanceof LivingEntity body)
                w.beforeHarm=body.getHealth()+body.getAbsorptionAmount();
        });
        bus.addListener((EffectResolveEvent.Post e) -> {
            if (!(e.world instanceof ServerLevel) || !(e.resolveEffect instanceof EffectHarm)) return;
            var w=resolving.get(e.resolver);
            if (w!=null && e.rayTraceResult instanceof EntityHitResult hit && hit.getEntity() instanceof LivingEntity body)
                w.harmed |= body.getHealth()+body.getAbsorptionAmount()<w.beforeHarm;
        });
    }

    FlightWorld(ServerPlayer owner,EntityProjectileSpell bolt,Flight flight,int lanes,V3 aim,float reach) {
        this.world=owner.serverLevel(); this.owner=owner; this.bolt=bolt; this.plan=flight;
        var base=FlightPages.traits(bolt.resolver().spellContext.getSpell());
        var traits=new FlightPath.Glyphs(Math.min(lanes-1,base.split()),bolt.pierceLeft,base.bounce(),
                base.speed()*reach,bolt.numSensitive>0);
        shape=traits.sensitive() ? ClipContext.Block.OUTLINE : ClipContext.Block.COLLIDER;
        path=new FlightPath(plan,point(bolt.position()),aim,traits);
    }
    static V3 point(Vec3 v) { return new V3(v.x,v.y,v.z); }
    private static Vec3 vec(V3 v) { return new Vec3(v.x(),v.y(),v.z()); }

    boolean tick() {
        if (!owner.isAlive() || owner.isRemoved() || owner.isSpectator() || owner.serverLevel()!=world) return false;
        var frame=path.step(this);
        ArsPractice.frame(bolt.resolver().spellContext,path);
        if (!frame.isEmpty()) FlightFrame.show(world,plan,path.age(),frame);
        if (!frame.isEmpty()) {
            var head=frame.getFirst();
            bolt.setPos(vec(head.to()));
            bolt.setDeltaMovement(vec(head.to().sub(head.from())));
        }
        if (path.done()) bolt.discard();
        return !path.done();
    }

    @Override public boolean loaded(V3 p) {
        var block=BlockPos.containing(vec(p));
        return world.isInWorldBounds(block) && world.getWorldBorder().isWithinBounds(block) && world.hasChunkAt(block);
    }

    @Override public Contact wall(V3 a,V3 b) {
        // Fail closed at unloaded boundaries. Clipping is never allowed to bring in a chunk.
        var bounds=new AABB(vec(a),vec(b));
        if (!loaded(a) || !loaded(b) || !world.hasChunksAt(BlockPos.containing(bounds.minX,bounds.minY,bounds.minZ),
                BlockPos.containing(bounds.maxX,bounds.maxY,bounds.maxZ))) return new Contact(-1,a,V3.ZERO);
        var hit=world.clip(new ClipContext(vec(a),vec(b),shape,ClipContext.Fluid.NONE,bolt));
        if (hit.getType()==HitResult.Type.MISS) return null;
        return new Contact(-1,point(hit.getLocation()),point(Vec3.atLowerCornerOf(hit.getDirection().getNormal())));
    }

    private boolean eligible(LivingEntity target) {
        return target!=owner && target.isAlive() && target.isPickable() && !target.isSpectator()
                && !(target instanceof Player p && (!world.getServer().isPvpAllowed() || !owner.canHarmPlayer(p)));
    }
    @Override public List<Body> nearby(V3 at,double radius) {
        var out=new ArrayList<Body>();
        for (var e:world.getEntitiesOfClass(LivingEntity.class,new AABB(vec(at),vec(at)).inflate(radius),this::eligible)) {
            var box=e.getBoundingBox();
            out.add(new Body(e.getId(),point(box.getCenter()),point(e.getDeltaMovement()),
                    Math.max(box.getXsize(),box.getZsize())*.5,box.getYsize()*.5,
                    e.getHealth(),e instanceof Enemy,owner.isAlliedTo(e) || e.isAlliedTo(owner)));
            if (out.size()>=48) break;
        }
        return out;
    }
    @Override public void pull(Body b,V3 impulse) {
        if (world.getEntity(b.id()) instanceof LivingEntity e && e instanceof Enemy && eligible(e) && !e.isAlliedTo(owner))
            e.push(impulse.x(),impulse.y(),impulse.z());
    }

    @Override public boolean resolve(Contact contact) {
        if (!loaded(contact.point()) || !owner.isAlive() || owner.serverLevel()!=world) return false;
        Vec3 at=vec(contact.point());
        HitResult hit;
        LivingEntity victim=null;
        if (contact.solid()) {
            if (contact.normal().length()<.5) return false;
            Vec3 normal=vec(contact.normal());
            var pos=BlockPos.containing(at.subtract(normal.scale(.002)));
            if (!world.hasChunkAt(pos) || world.getBlockState(pos).isAir() || !world.mayInteract(owner,pos)) return false;
            hit=new BlockHitResult(at,Direction.getNearest(normal.x,normal.y,normal.z),pos,false);
        } else {
            if (!(world.getEntity(contact.id()) instanceof LivingEntity e) || !eligible(e)) return false;
            victim=e;
            hit=new EntityHitResult(e,at);
        }
        bolt.setPos(at);
        if (EventHooks.onProjectileImpact(bolt,hit)
                || NeoForge.EVENT_BUS.post(new SpellProjectileHitEvent(bolt,hit)).isCanceled()) return false;
        var resolver=bolt.resolver().clone();
        resolved=false; harmed=false; beforeHarm=0;
        resolving.put(resolver,this);
        try { resolver.onResolveEffect(world,hit); }
        finally { resolving.remove(resolver); }
        if (resolved && harmed && plan.has(Flight.Mod.POISON) && victim!=null && victim.isAlive())
            victim.addEffect(new MobEffectInstance(MobEffects.POISON,60,0),owner);
        return resolved;
    }
}
