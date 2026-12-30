package trial;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.*;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.registries.DeferredRegister;
import java.util.*;
import java.util.function.Supplier;

/** Server-authoritative swept hits, per-shot lifetime, pierced entities and origin survive saving. */
public final class RoundEntity extends Projectile implements ItemSupplier {
    static final DeferredRegister<EntityType<?>> TYPES=DeferredRegister.create(Registries.ENTITY_TYPE,"cgs");
    static final Supplier<EntityType<RoundEntity>> TYPE=TYPES.register("trial_round",()->
        EntityType.Builder.<RoundEntity>of(RoundEntity::new,MobCategory.MISC).sized(.18f,.18f)
            .clientTrackingRange(12).updateInterval(1).build("cgs:trial_round"));
    static final EntityDataAccessor<ItemStack> MODEL=SynchedEntityData.defineId(RoundEntity.class,EntityDataSerializers.ITEM_STACK);
    RoundEntity(EntityType<? extends RoundEntity> type,Level level){super(type,level);}
    RoundEntity(ServerPlayer user,CompoundTag shot,ItemStack model){
        this(TYPE.get(),user.level());setOwner(user);setPos(user.getX(),user.getEyeY()-.1,user.getZ());
        entityData.set(MODEL,model);getPersistentData().put(Arms.KEY,shot.copy());
    }
    public ItemStack getItem(){return entityData.get(MODEL);}
    protected void defineSynchedData(SynchedEntityData.Builder builder){builder.define(MODEL,ItemStack.EMPTY);}
    protected void addAdditionalSaveData(CompoundTag tag){
        super.addAdditionalSaveData(tag);if(!getItem().isEmpty())tag.put("Model",getItem().save(registryAccess()));
    }
    protected void readAdditionalSaveData(CompoundTag tag){
        super.readAdditionalSaveData(tag);entityData.set(MODEL,ItemStack.parseOptional(registryAccess(),tag.getCompound("Model")));
    }
    boolean friendly(Entity e){
        return e!=getOwner() && e instanceof Player other && getOwner() instanceof Player p && !p.canHarmPlayer(other);
    }
    boolean allowed(ServerLevel l,BlockPos pos){
        return l.hasChunkAt(pos)&&getOwner() instanceof Player p&&p.mayBuild()&&l.mayInteract(p,pos)&&!Char.protectedArea.test(l,pos);
    }
    void finish(ServerLevel l,CompoundTag d,Vec3 pos){
        float radius=d.getFloat("radius");
        if(radius>0){
            boolean destroy=d.getBoolean("break") && allowed(l,BlockPos.containing(pos));
            l.explode(this,l.damageSources().explosion(this,getOwner()),new ExplosionDamageCalculator(){
                public boolean shouldBlockExplode(Explosion ex,BlockGetter g,BlockPos p,BlockState s,float force){
                    return destroy && allowed(l,p)&&super.shouldBlockExplode(ex,g,p,s,force);
                }
                public boolean shouldDamageEntity(Explosion ex,Entity target){return !friendly(target);}
                public float getEntityDamageAmount(Explosion ex,Entity target){
                    return (float)Flight.blast(d.getFloat("blast"),radius,target.position().distanceTo(ex.center()));
                }
                public float getKnockbackMultiplier(Entity target){return friendly(target)?0:d.getFloat("push");}
            },pos,radius,false,destroy?Level.ExplosionInteraction.TNT:Level.ExplosionInteraction.NONE);
        }
        ejectPassengers();discard();
    }
    record Contact(EntityHitResult hit,boolean head){}
    Contact contact(Vec3 start,Vec3 end,Set<UUID> skip,CompoundTag d){
        Contact nearest=null;double distance=Double.MAX_VALUE;
        var search=new AABB(start,end).inflate(2);
        for(var e:level().getEntities(this,search,target->canHitEntity(target)&&!hasPassenger(target)&&!friendly(target)
                &&!d.contains(target.getStringUUID())&&!skip.contains(target.getUUID()))){
            var box=e.getBoundingBox();
            Vec3 point=box.contains(start)?start:box.clip(start,end).orElse(null);
            boolean head=false;
            if(e instanceof LivingEntity living){
                var id=net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(e.getType());
                var h=id.getNamespace().equals("minecraft")?HitZones.profile(id.getPath(),living.isBaby(),e.isShiftKeyDown(),e.isSwimming()):null;
                if(h!=null){
                    var forward=Vec3.directionFromRotation(h.pitch()?living.getXRot():0,living.yBodyRot).scale(h.offset());
                    var bounds=new AABB(-h.radius(),h.low(),-h.radius(),h.radius(),h.high(),h.radius())
                        .move(box.getCenter().x,box.minY,box.getCenter().z).move(forward);
                    var cross=bounds.clip(start,end);
                    if(cross.isPresent()&&(point==null||cross.get().distanceTo(point)<.5)){point=cross.get();head=true;}
                }
            }
            if(point==null)point=box.inflate(.3,0,.3).clip(start,end).orElse(null);
            if(point==null||start.distanceToSqr(point)>=distance)continue;
            distance=start.distanceToSqr(point);nearest=new Contact(new EntityHitResult(e,point),head);
        }
        return nearest;
    }
    boolean strike(ServerLevel l,CompoundTag d,Entity target,boolean head){
        boolean fire=d.getBoolean("fire");
        String type=fire?"fire":d.getFloat("radius")>0?"explosive":"bullet";
        var key=net.minecraft.resources.ResourceKey.create(Registries.DAMAGE_TYPE,
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("ntgl",type));
        var source=new net.minecraft.world.damagesource.DamageSource(l.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)
            .getHolderOrThrow(key),this,getOwner());
        boolean hit=target.hurt(source,d.getFloat("damage")*(head?1.25f:1));
        if(hit)target.invulnerableTime=0;
        if(fire&&hit){
            int old=target.getRemainingFireTicks();
            target.igniteForSeconds(5);
            if(!target.hurt(l.damageSources().fireball(null,getOwner()),5))target.setRemainingFireTicks(old);
        }
        d.putBoolean(target.getStringUUID(),true);
        if(d.getBoolean("spear")){
            if(hit&&!isVehicle()&&target.isAlive())target.startRiding(this);
            return true;
        }
        int left=d.getInt("pierce");
        if(left<=0)return false;
        d.putInt("pierce",left-1);return true;
    }
    public void tick(){
        super.tick();
        Vec3 start=position(),motion=getDeltaMovement(),end=start.add(motion);
        updateRotation();
        if(!(level() instanceof ServerLevel l)){setPos(end);return;}
        var d=getPersistentData().getCompound(Arms.KEY);
        if(d.isEmpty()||!l.hasChunkAt(BlockPos.containing(end))){ejectPassengers();discard();return;}
        boolean spear=d.getBoolean("spear");
        if(isInWater()&&d.getBoolean("weak")){discard();return;}
        var block=l.clip(new ClipContext(start,end,ClipContext.Block.COLLIDER,
            d.getBoolean("weak")?ClipContext.Fluid.WATER:ClipContext.Fluid.NONE,this));
        Set<UUID> skip=new HashSet<>();
        for(int i=0;i<32;i++){
            var contact=contact(start,block.getLocation(),skip,d);
            if(contact==null)break;
            var hit=contact.hit();
            skip.add(hit.getEntity().getUUID());
            if(EventHooks.onProjectileImpact(this,hit))continue;
            if(!strike(l,d,hit.getEntity(),contact.head())){finish(l,d,hit.getLocation());return;}
        }
        if(block.getType()!=HitResult.Type.MISS&&!EventHooks.onProjectileImpact(this,block)){
            var at=block.getBlockPos();
            if(d.getBoolean("weak")&&!l.getFluidState(at).isEmpty()){discard();return;}
            if(allowed(l,at)){
                super.onHitBlock(block);
                BlockPos adjacent=at.relative(block.getDirection());
                if(d.getBoolean("fire")&&allowed(l,adjacent)&&l.isEmptyBlock(adjacent)
                        &&l.getGameRules().getBoolean(GameRules.RULE_DOFIRETICK)){
                    var flame=BaseFireBlock.getState(l,adjacent);
                    if(flame.canSurvive(l,adjacent))l.setBlockAndUpdate(adjacent,flame);
                }
            }
            finish(l,d,block.getLocation());return;
        }
        setPos(end);
        d.putInt("life",d.getInt("life")-1);
        if(d.getInt("life")<=0){finish(l,d,end);return;}
        var fluid=l.getFluidState(blockPosition());
        if(!fluid.isEmpty())motion=motion.scale(Flight.drag(fluid.getType().getFluidType().getDensity(),spear));
        if(spear&&isVehicle())motion=motion.multiply(.8,1,.8);
        setDeltaMovement(isNoGravity()?motion:motion.add(0,-.04,0));
    }
}
