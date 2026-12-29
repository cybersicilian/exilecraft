package trial;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.gunsmithing.GunForm;
import com.cybersicilian.exile_tinkers.gunsmith.*;
import com.cybersicilian.exile_tinkers.vise.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.*;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.registries.DeferredRegister;
import java.util.*;
import com.simibubi.create.content.equipment.armor.BacktankUtil;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.network.chat.Component;
import static trial.Mechanics.*;

/** Experimental adapter. Uses the original plans, per-stack Tinkers builds, wear, shot history and vise. */
@Mod("cgs")
public final class Arms implements GunAdapter,ItemFitter {
    static final String KEY="exile_trial";
    static final DeferredRegister.Blocks blocks=DeferredRegister.createBlocks("cgs");
    static final DeferredRegister.Items items=DeferredRegister.createItems("cgs");
    public Arms(IEventBus bus) {
        var pile=blocks.register("guano_block",()->new net.minecraft.world.level.block.SnowLayerBlock(
            net.minecraft.world.level.block.state.BlockBehaviour.Properties.ofFullCopy(net.minecraft.world.level.block.Blocks.SNOW)
                .noLootTable()) {
                protected void randomTick(net.minecraft.world.level.block.state.BlockState s,ServerLevel l,net.minecraft.core.BlockPos p,
                        net.minecraft.util.RandomSource r){}
            });
        items.register("guano",()->new ItemNameBlockItem(pile.get(),new Item.Properties()));
        blocks.register(bus);
        for(var w:Catalog.GUNS.values()) items.register(w.id(),()->new Tool(w));
        for(String i:Catalog.PARTS){
            if(i.startsWith("tank_"))items.register(i,()->new Canister(i));
            else if(Catalog.GUNS.values().stream().anyMatch(w->w.seats().containsKey("cgs:"+i)))
                items.registerSimpleItem(i,new Item.Properties().stacksTo(1));
            else items.registerSimpleItem(i);
        }
        items.register(bus);Components.TYPES.register(bus);RoundEntity.TYPES.register(bus);
        Gunsmith.register(this);Vise.register(this);
        NeoForge.EVENT_BUS.addListener(Thrust::tick);
        NeoForge.EVENT_BUS.addListener(PackSkills::onStacked);
            NeoForge.EVENT_BUS.addListener(Arms::swap);
    }
    static String key(ItemStack stack){return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();}
    static CompoundTag state(ItemStack gun){
        return Components.read(gun);
    }
    static void save(ItemStack gun,CompoundTag tag){Components.save(gun,tag);}
    static ListTag fittings(ItemStack gun){return state(gun).getList("seated",Tag.TAG_COMPOUND);}
    static List<String> fitted(ItemStack gun) {
        return fittings(gun).stream().map(n->((CompoundTag)n).getString("id")).toList();
    }
    public boolean handles(ItemStack gun){return gun.getItem() instanceof Tool;}
    public Skill skill(){return Skill.GUNSMITHING;}
    public boolean fits(ItemStack gun,ItemStack part){
        return gun.getItem() instanceof Tool t && !state(gun).getBoolean("blocked") && !state(gun).contains("reloadAmmo") && state(gun).getInt("count")==0 && !part.isEmpty() && t.w.accepts(fitted(gun),key(part));
    }
    public boolean seat(ItemStack gun,ItemStack part,ServerPlayer smith){
        if(!fits(gun,part))return false;
        var data=state(gun);var list=fittings(gun);
        list.add(part.copyWithCount(1).save(smith.registryAccess()));
        data.put("seated",list);save(gun,data);return true;
    }
    public ItemStack unseat(ItemStack gun,ServerPlayer smith){
        var data=state(gun);var list=fittings(gun);
        if(!handles(gun)||data.contains("reloadAmmo")||list.isEmpty()||data.getInt("count")>0)return ItemStack.EMPTY;
        ItemStack last=ItemStack.parseOptional(smith.registryAccess(),list.getCompound(list.size()-1));
        if(last.isEmpty())return last;
        list.remove(list.size()-1);data.put("seated",list);save(gun,data);return last;
    }
    public boolean refill(LivingEntity who,ItemStack gun){
        if(!(gun.getItem() instanceof Tool t))return false;
        var data=state(gun);
        var fit=Loadout.of(t.w,fitted(gun),false);
        if(data.getBoolean("free") || data.getBoolean("blocked") || data.getInt("count")>=fit.capacity() || data.getString("ammo").isEmpty())return false;
        Tool.clear(data);data.putInt("count",fit.capacity());
        if(who instanceof Player p)p.getCooldowns().removeCooldown(t);save(gun,data);return true;
    }
    public ItemStack firedFrom(Entity entity){
        if(!(entity instanceof RoundEntity shot) || !shot.getPersistentData().contains(KEY))return ItemStack.EMPTY;
        return ItemStack.parseOptional(shot.registryAccess(),shot.getPersistentData().getCompound(KEY).getCompound("gun"));
    }
    static void swap(net.neoforged.neoforge.event.entity.living.LivingSwapItemsEvent.Hands event){
        if(!(event.getEntity() instanceof ServerPlayer player)||event.isCanceled()||player.isSpectator())return;
        var gun=player.getMainHandItem();
        if(!(gun.getItem() instanceof Tool t)||state(gun).getBoolean("blocked"))return;
        if(!player.isShiftKeyDown()){
            if(fitted(gun).contains("cgs:big_bayonet")&&player.isSprinting())Thrust.begin(player,gun,event);
            return;
        }
        var id=t.w.id();
        if(!id.equals("nailgun")&&!id.equals("launcher")&&!id.equals("blazegun"))return;
        if(id.equals("launcher")&&(fitted(gun).contains("cgs:launcher_auto")||fitted(gun).contains("cgs:ballistazooka")))return;
        if(id.equals("blazegun")&&!fitted(gun).contains("cgs:steam_engine"))return;
        if(event.isCanceled())return;
        event.setCanceled(true);player.stopUsingItem();
        String first=id.equals("launcher")?"ntgl:semi":"ntgl:auto";
        String other=id.equals("nailgun")?"ntgl:semi":"ntgl:multi";
        String choice=other.equals(state(gun).getString("mode"))?first:other;
        gun.set(Components.MODE.get(),choice);player.displayClientMessage(Component.literal(choice),true);
    }
    static final class Tool extends Item {
        final Weapon w;
        Tool(Weapon weapon){super(new Properties().stacksTo(1));w=weapon;}
        static void clear(CompoundTag n){
            for(String k:List.of("reloadAmmo","reloadAt","reloadStep","reloadOwner","reloadLast","reloadAir"))n.remove(k);
        }
        boolean startReload(ServerPlayer player,ItemStack gun,CompoundTag data,String ammo,int amount,Loadout fit,double factor,int airCost){
            int segment=Math.max(1,(int)Math.round(fit.reload()*factor));
            int duration=w.id().equals("nailgun")?Flight.reload(w.id(),segment,amount):segment;
            long now=player.level().getGameTime();
            data.putString("reloadAmmo",ammo);data.putUUID("reloadOwner",player.getUUID());
            data.putLong("reloadLast",now);data.putInt("reloadAir",airCost);data.putInt("reloadStep",segment);
            data.putLong("reloadAt",now+segment+(w.id().equals("nailgun")?15:0));
            save(gun,data);player.getCooldowns().addCooldown(this,duration);return true;
        }
        boolean loadSegment(ServerPlayer p,ItemStack gun,CompoundTag data,boolean selected){
            if(!data.contains("reloadAmmo"))return false;
            long now=p.level().getGameTime();
            boolean owner=data.hasUUID("reloadOwner")&&p.getUUID().equals(data.getUUID("reloadOwner"));
            if(!selected||!owner||!p.isAlive()||!Flight.contiguous(now,data.getLong("reloadLast"))){
                clear(data);if(owner)p.getCooldowns().removeCooldown(this);return true;
            }
            data.putLong("reloadLast",now);
            if(now<data.getLong("reloadAt"))return true;
            String ammo=data.getString("reloadAmmo");
            int left=data.getInt("count");
            var fit=Loadout.of(w,fitted(gun),false);
            boolean free=p.isCreative()||data.getBoolean("free");
            boolean nail=w.id().equals("nailgun");
            if(fit.payload(ammo)==null||left>0&&!ammo.equals(data.getString("ammo"))){clear(data);return true;}
            int loaded=0;
            for(var stack:p.getInventory().items){
                if(stack.isEmpty())continue;
                String id=key(stack);
                int units=1;
                if(w.id().equals("blazegun")){
                    boolean cake=id.equals("create:blaze_cake");
                    units=cake?20000:stack.getBurnTime(RecipeType.SMELTING);
                    id=cake?"cgs:blaze_cake":"cgs:burnable";
                }
                if(units<1||!id.equals(ammo))continue;
                int n=Flight.transfer(fit.capacity(),left+loaded,stack.getCount(),units,nail?10-loaded:Integer.MAX_VALUE);
                if(n==0)continue;
                if(!free){
                    var empty=stack.getCraftingRemainingItem();
                    stack.shrink(n);
                    if(!empty.isEmpty())for(int i=0;i<n;i++)p.getInventory().placeItemBackInInventory(empty.copy());
                }
                loaded+=n*units;
                if(loaded>=fit.capacity()-left||nail&&loaded>=10)break;
            }
            if(loaded>0){
                int air=data.getInt("reloadAir");
                if(!free&&air>0){
                    var tank=BacktankUtil.getAllWithAir(p).stream().findFirst().orElse(ItemStack.EMPTY);
                    int available=Flight.air(data.getInt("air"),tank.isEmpty()?0:BacktankUtil.getAir(tank));
                    if(available>=air)spendAir(p,tank,data,air);
                }
                data.putString("ammo",ammo);data.putInt("count",left+loaded);
                p.displayClientMessage(Component.literal((left+loaded)+" / "+fit.capacity()),true);
            }
            boolean more=nail&&loaded==10&&left+loaded<fit.capacity()&&p.getInventory().items.stream()
                .anyMatch(i->!i.isEmpty()&&key(i).equals(ammo));
            if(more){
                data.putLong("reloadAt",now+data.getInt("reloadStep"));
                p.getCooldowns().addCooldown(this,data.getInt("reloadStep")+20);
            }else{
                clear(data);
                if(nail)p.getCooldowns().addCooldown(this,20);
            }
            return true;
        }
        public void inventoryTick(ItemStack gun,Level level,Entity owner,int slot,boolean selected){
            if(!(owner instanceof ServerPlayer p))return;
            var data=state(gun);if(data.getBoolean("blocked"))return;
            if(data.getBoolean("autoLoad")){
                data.remove("autoLoad");save(gun,data);
                if(selected&&!p.isShiftKeyDown()&&data.getInt("count")==0&&fitted(gun).contains("cgs:ballistazooka")){
                    run(p,gun,true);return;
                }
            }
            boolean changed=loadSegment(p,gun,data,selected);
            if(!fitted(gun).contains("cgs:steam_engine")){
                if(changed)save(gun,data);return;
            }
            if(p.isInWater() && data.getInt("water")<2000){data.putInt("water",2000);changed=true;}
            if((selected || p.getOffhandItem()==gun) && data.getInt("heat")>0){
                data.putInt("heat",data.getInt("heat")-1);changed=true;
            }
            if(changed)save(gun,data);
        }
        public int getUseDuration(ItemStack stack,LivingEntity user){return 72000;}
        public void onUseTick(Level l,LivingEntity user,ItemStack gun,int ticks){
            if(user instanceof ServerPlayer p && !p.getCooldowns().isOnCooldown(this)){
                if(state(gun).getInt("count")<w.cost() || !run(p,gun,false))p.stopUsingItem();
            }
        }
        public InteractionResultHolder<ItemStack> use(Level l,Player p,InteractionHand hand) {
            var gun=p.getItemInHand(hand);
            if(hand!=InteractionHand.MAIN_HAND || p.getCooldowns().isOnCooldown(this))return InteractionResultHolder.fail(gun);
            var current=state(gun);
            if(current.getBoolean("blocked")||current.contains("reloadAmmo"))return InteractionResultHolder.fail(gun);
            boolean aiming=p.isShiftKeyDown() && fitted(gun).contains("cgs:scope") && p.getOffhandItem().isEmpty();
            boolean reload=(p.isShiftKeyDown() && !aiming) || state(gun).getInt("count")<w.cost();
            if(p instanceof ServerPlayer server && !run(server,gun,reload))return InteractionResultHolder.fail(gun);
            if(!reload && (w.id().equals("launcher")?fitted(gun).contains("cgs:launcher_auto"):!current.getString("mode").equals("ntgl:semi")))p.startUsingItem(hand);
            return InteractionResultHolder.consume(gun);
        }
        boolean fuel(ServerPlayer p,CompoundTag data,ItemStack gun,Loadout fit){
            var stack=p.getOffhandItem();
            if(stack.isEmpty())return false;
            if((fit.ballista()||fit.automatic()||w.id().equals("nailgun")&&!fit.engine())
                &&stack.getItem() instanceof com.simibubi.create.content.equipment.armor.BacktankItem){
                int air=data.getInt("air");int amount=Math.min(900-air,BacktankUtil.getAir(stack));
                if(amount<=0)return false;
                if(!p.isCreative())BacktankUtil.consumeAir(p,stack,amount);
                data.putInt("air",air+amount);save(gun,data);return true;
            }
            if(!fit.engine())return false;
            boolean water=stack.is(Items.WATER_BUCKET)||key(stack).equals("cgs:tank_water");
            String tank=water?"water":"heat";
            int amount=water?1000:stack.getBurnTime(RecipeType.SMELTING);
            if(amount<=0 || (!water && w.id().equals("blazegun")) || (long)data.getInt(tank)+amount>(water?2000:20000))return false;
            var empty=stack.getCraftingRemainingItem();
            if(!p.isCreative()){stack.shrink(1);if(!empty.isEmpty())p.getInventory().placeItemBackInInventory(empty);}
            data.putInt(tank,data.getInt(tank)+amount);save(gun,data);return true;
        }
        void spendAir(ServerPlayer p,ItemStack tank,CompoundTag data,int cost){
            int taken=tank.isEmpty()?0:Math.min(cost,BacktankUtil.getAir(tank));
            if(taken>0)BacktankUtil.consumeAir(p,tank,taken);
            data.putInt("air",data.getInt("air")-(cost-taken));
        }
        boolean run(ServerPlayer p,ItemStack gun,boolean reload){
            var data=state(gun);int left=data.getInt("count");
            GunBuild build=gun.get(Gunsmith.GUN_BUILD.get());
            if(data.getBoolean("blocked") || build==null || key(p.getOffhandItem()).equals("create:extendo_grip"))return false;
            var tank=BacktankUtil.getAllWithAir(p).stream().findFirst().orElse(ItemStack.EMPTY);
            boolean free=p.isCreative()||data.getBoolean("free");
            int reserve=data.getInt("air");
            int air=free?900:Flight.air(reserve,tank.isEmpty()?0:BacktankUtil.getAir(tank));
            var fit=Loadout.of(w,fitted(gun),air>=5);
            var scale=GunForm.fold(build.scale(),GunForm.changes(ShotMemory.effects(p,gun,build),ShotMemory.shot(p,left)));
            var perks=GunPerks.on(gun);
            if(reload){
                if(p.isShiftKeyDown() && fuel(p,data,gun,fit))return true;
                for(ItemStack stack:p.getInventory().items){
                    if(stack.isEmpty())continue;
                    String ammo=key(stack);int units=1;
                    if(w.id().equals("blazegun")){
                        boolean cake=ammo.equals("create:blaze_cake");
                        units=cake?20000:stack.getBurnTime(RecipeType.SMELTING);
                        if(units<=0)continue;
                        ammo=cake?"cgs:blaze_cake":"cgs:burnable";
                    }
                    if(fit.payload(ammo)==null || left>0 && !data.getString("ammo").equals(ammo))continue;
                    int n=Flight.transfer(fit.capacity(),left,stack.getCount(),units,Integer.MAX_VALUE);
                    if(n<=0)continue;
                    double factor=scale.reload()*(perks.contains(GunPerk.POWERFUL_COOLER)?.6:1);
                    return startReload(p,gun,data,ammo,n,fit,factor,fit.ballista()?5:fit.automatic()?1:0);
                }
                return false;
            }
            var v=fit.fire(data.getString("ammo"),left,new Loadout.Fuel(air,data.getInt("water"),data.getInt("heat")),p.isSprinting()||data.getString("mode").equals("ntgl:multi"));
            if(v==null || GunWear.misfires(p,gun))return false;
            var shot=v.round();List<RoundEntity> added=new ArrayList<>();
            var tags=new CompoundTag();
            tags.put("gun",gun.save(p.registryAccess()));
            tags.putFloat("damage",(float)(v.damage()*scale.damage()*GunPlans.INSTANCE.damage(this)));
            tags.putFloat("radius",(float)shot.radius());tags.putBoolean("fire",w.id().equals("blazegun"));
            tags.putFloat("push",(float)shot.knockback());tags.putFloat("blast",(float)shot.blast());
            tags.putInt("life",shot.life());tags.putInt("pierce",shot.pierce());
            tags.putBoolean("weak",shot.name().equals("cgs:burnable"));
            tags.putBoolean("spear",shot.name().equals("cgs:spear"));
            tags.putBoolean("break",shot.destructive());
            ItemStack model=new ItemStack(w.id().equals("blazegun")?Items.FIRE_CHARGE:
                BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse(shot.name())));
            for(int i=0;i<v.pellets();i++){
                var bullet=new RoundEntity(p,tags,model);
                bullet.setNoGravity(!shot.gravity());
                float spread=(float)(v.spread()*scale.spread()*(p.isShiftKeyDown()&&fit.zoom()?.5:1));
                float pitch=p.getXRot()+(p.getRandom().nextFloat()-.5f)*spread;
                float yaw=p.getYHeadRot()+(p.getRandom().nextFloat()-.5f)*spread;
                bullet.setDeltaMovement(net.minecraft.world.phys.Vec3.directionFromRotation(pitch,yaw).scale(shot.speed()*scale.bulletSpeed()));
                bullet.setXRot(pitch);bullet.setYRot(yaw);
                PackSkills.aim(p,gun,bullet);
                if(!p.level().addFreshEntity(bullet)){added.forEach(Entity::discard);return false;}
                added.add(bullet);
            }
            if(!free&&v.cost().air()>0)spendAir(p,tank,data,v.cost().air());
            data.putInt("water",data.getInt("water")-v.cost().water());
            data.putInt("heat",data.getInt("heat")-v.cost().heat());
            data.putInt("count",left-(free?0:v.debit()));
            if(fit.ballista()&&data.getInt("count")==0)data.putBoolean("autoLoad",true);
            GunWear.fired(gun);ShotMemory.fired(p);
            data.putInt("fired",data.getInt("fired")+1);save(gun,data);
            PackSkills.fired(p,gun);
            double rate=scale.fireRate()*(perks.contains(GunPerk.TURBOCHARGER)?1.25:1);
            p.getCooldowns().addCooldown(this,Math.max(1,(int)Math.round(v.delay()/rate)));
            p.displayClientMessage(Component.literal((left-(free?0:v.debit()))+" / "+fit.capacity()),true);
            return true;
        }
    }
}
