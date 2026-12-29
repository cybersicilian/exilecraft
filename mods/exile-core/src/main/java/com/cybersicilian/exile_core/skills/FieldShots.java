package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.company.Fellows;
import com.cybersicilian.exile_core.cue.Cue;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.tags.*;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.animal.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.*;
import static com.cybersicilian.exile_core.skills.PerkAction.*;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.minecraft.world.entity.decoration.ItemFrame;
import com.cybersicilian.exile_core.compat.guns.NtglPerks;

public final class FieldShots {
    static boolean ntgl() { return net.neoforged.fml.ModList.get().isLoaded("ntgl"); }
    static boolean gun(ItemStack s) { return GunsmithingPerks.isFirearm(s) && s.isDamageableItem() || ntgl() && NtglPerks.weapon(s); }
    static boolean loaded(ServerPlayer p,ItemStack s) { return CrossbowItem.isCharged(s) || ntgl() && NtglPerks.loaded(s,p); }
    public static void jam(ItemStack gun) { mark(gun,"jam","1"); }
    public static boolean primed(ItemStack gun) { return marked(gun,"grains") || marked(gun,"clean") || marked(gun,"wadding"); }
    public static boolean safety(ServerPlayer p,ItemStack gun) {
        return marked(gun,"half") && (p.fallDistance>1 || p.hurtTime>0);
    }
    static void init() {
        ServerPerkTicks.add(e->tick((ServerPlayer)e.getEntity()));
        NeoForge.EVENT_BUS.addListener(FieldShots::ammo);
        NeoForge.EVENT_BUS.addListener(FieldShots::launch);
        NeoForge.EVENT_BUS.addListener(FieldShots::impact);
        NeoForge.EVENT_BUS.addListener(FieldShots::flight);
        NeoForge.EVENT_BUS.addListener(FieldShots::hit);
        NeoForge.EVENT_BUS.addListener(FieldShots::death);
        add("archery.range_stake", "an arrow", "Plant the range stake and draw your bow.",
                c -> c.edit() && c.h.is(ItemTags.ARROWS), c -> {
            c.h.shrink(1); c.data.putLong("stake",c.b.asLong());
            c.data.putString("rangeWorld",c.l.dimension().location().toString()); return true;
        });
        add("archery.pull_arrows", "empty hand", "Gather your spent arrows here.",
                c -> c.h.isEmpty(), c -> gather(c));
        add("archery.whistler", "arrow and off-hand sugar cane", "Tie a reed to one arrow.",
                c -> c.h.is(ItemTags.ARROWS) && c.o.is(Items.SUGAR_CANE), c -> tie(c,"whistle"));
        add("archery.line_arrow", "arrow and off-hand string, then bow", "Tie the arrow or pull a struck creature or item.",
                c -> c.h.is(ItemTags.ARROWS) && c.o.is(Items.STRING) || c.h.getItem() instanceof BowItem && active(c.p,"hook"), c -> c.h.is(ItemTags.ARROWS)?tie(c,"line"):pull(c));
        add("gunnery.tap_and_rack", "misfired gun and empty off hand", "Clear the lock for the next shot.",
                c -> gun(c.h) && c.o.isEmpty() && marked(c.h,"jam"), c -> clean(c));
        add("gunnery.sling", "a gun on your hotbar", "Draw the gun. Crouch and release to return it.",
                c -> c.h.isEmpty() && !c.data.contains("sling"), c -> sling(c));
        add("gunsmithing.sight_the_bore", "a gun", "Read barrel wear and check for fouling.",
                c -> gun(c.h), c -> c.say(c.h.getDamageValue()+"/"+c.h.getMaxDamage()+(marked(c.h,"jam")?" · Jammed":"")));
        add("gunsmithing.lap_the_bore", "gun, sand in the off hand and oil in pack", "Clean at a gun bench.",
                c -> gun(c.h) && c.o.is(Items.SAND) && (GunsmithingPerks.isGunBench(c.s) || c.at(".*(vise|anvil|workbench)")), c -> {
            for(ItemStack s:c.p.getInventory().items) if(is(s,".*oil")) {
                s.shrink(1); c.o.shrink(1); c.h.setDamageValue(Math.max(0,c.h.getDamageValue()-5)); return clean(c);
            } return false;
        });
        add("gunsmithing.dry_fire", "an empty gun", "Test the lock before loading.",
                c -> gun(c.h) && !loaded(c.p,c.h), c -> {
            boolean risk=marked(c.h,"jam") || c.p.isInWaterOrRain() && c.hand(".*flintlock") && !primed(c.h);
            sound(c.p,SoundEvents.DISPENSER_FAIL,risk?.5f:1.6f);
            return c.say(risk?"Misfire risk":"✓");
        });
        add("gunsmithing.half_cock", "a gun", "Toggle half cock to prevent a shot during a fall or hit.",
                c -> gun(c.h), c -> { mark(c.h,"half",marked(c.h,"half")?"":"1"); sound(c.p,SoundEvents.LEVER_CLICK,marked(c.h,"half")?.5f:1.5f); return true; });
        add("gunsmithing.pull_the_ball", "a loaded gun", "Recover a complete round, including its charge.",
                c -> gun(c.h) && loaded(c.p,c.h), c -> unload(c));
        add("gunsmithing.wadding", "loaded gun and off-hand cloth", "Seat the charge against damp or a downward shot.",
                c -> gun(c.h) && c.off(".*(cloth|wool)") && loaded(c.p,c.h) && !marked(c.h,"wadding"), c -> { mark(c.h,"wadding","1"); c.o.shrink(1); return true; });
        add("hats.feather_in_your_cap", "feather and off-hand hat", "Add a plume to your hat.",
                c -> c.h.is(Items.FEATHER) && c.off(".*(cap|hat|helmet)") && !marked(c.o,"feather"), c -> { c.h.shrink(1); mark(c.o,"feather","1"); return true; });
        add("hats.hat_trick", "a hat", "Catch a tossed item.",
                c -> c.hand(".*(cap|hat|helmet)"), c -> catchItem(c));
        add("seed_spitting.ptooey", "a seed", "Spit at a button or frame.",
                c -> c.hand(".*seeds"), c -> flick(c,false));
        add("seed_spitting.spit_and_sow", "a seed", "Spit onto tilled soil.",
                c -> c.hand(".*seeds") && c.h.getItem() instanceof BlockItem, c -> flick(c,true));
        add("throwing.flick", "flint or pebble", "Flick at a button or frame.",
                c -> c.hand("flint|.*pebble"), c -> flick(c,false));
        add("throwing.skip_a_stone", "flint or pebble", "Skip across water.",
                c -> c.hand("flint|.*pebble"), c -> skip(c));
        add("throwing.plant", "a spear or trident", "Plant the spear upright. Tie a lead to it or break it to recover it.",
                c -> c.edit() && c.hand(".*(spear|trident)") && c.face==Direction.UP && c.l.isEmptyBlock(c.b.above()), c -> {
            return FieldMarks.plant(c);
        });
    }

    static boolean clean(PerkAction c) {
        mark(c.h,"jam",""); mark(c.h,"clean","1"); sound(c.p,SoundEvents.LEVER_CLICK,1); return true;
    }
    static boolean unload(PerkAction c) {
        if(!CrossbowItem.isCharged(c.h)) {
            if(!ntgl() || !NtglPerks.unload(c.h,c.p))return false;
            if(marked(c.h,"grains")){
                var powder=named(Items.GUNPOWDER,"Corned powder");
                mark(powder,"corned","1");
                mark(c.h,"grains","");
                give(c.p,powder);
            }
            return true;
        }
        var load=c.h.get(DataComponents.CHARGED_PROJECTILES);
        if(load==null || load.getItems().isEmpty()) return false;
        ItemStack round=load.getItems().getFirst().copyWithCount(1);
        c.h.remove(DataComponents.CHARGED_PROJECTILES); give(c.p,round); return true;
    }
    static boolean sling(PerkAction c) {
        for(int i=0;i<9;i++) if(gun(c.p.getInventory().getItem(i))) {
            c.data.putInt("sling",c.p.getInventory().selected);
            select(c.p,i); return true;
        }
        return false;
    }
    static void select(ServerPlayer p,int i) {
        p.getInventory().selected=i;
        p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket(i));
    }
    static void cycle(ServerPlayer p,int delta) {
        if(!has(p,"archery.pick_the_shaft") || !(p.getUseItem().getItem() instanceof BowItem)) return;
        var inv=p.getInventory().items;
        int at=state(p).getInt("shaft");
        for(int i=1;i<=inv.size();i++) {
            int slot=Math.floorMod(at+delta*i,inv.size());
            if(inv.get(slot).is(ItemTags.ARROWS)) {
                state(p).putInt("shaft",slot); Cue.show(p,p.blockPosition(),inv.get(slot)); return;
            }
        }
    }
    static void ammo(LivingGetProjectileEvent e) {
        if(e.getEntity() instanceof ServerPlayer p && e.getProjectileWeaponItemStack().getItem() instanceof BowItem
                && has(p,"archery.pick_the_shaft") && state(p).contains("shaft")) {
            var s=p.getInventory().getItem(state(p).getInt("shaft"));
            if(s.is(ItemTags.ARROWS)) e.setProjectileItemStack(s);
        }
    }
    static boolean tie(PerkAction c,String key) {
        if(marked(c.h,key)) return false;
        var arrow=c.h.copyWithCount(1); mark(arrow,key,"1"); c.o.shrink(1); return c.make(arrow);
    }
    static boolean gather(PerkAction c) {
        boolean any=false;
        for(AbstractArrow shot:near(c.p,AbstractArrow.class,6)) if(shot.getOwner()==c.p && shot.pickup==AbstractArrow.Pickup.ALLOWED
                && shot.getDeltaMovement().lengthSqr()<.001 && !(shot instanceof ThrownTrident)) {
            give(c.p,shot.getPickupItemStackOrigin().copyWithCount(1)); shot.discard(); any=true;
        }
        for(ItemEntity i:near(c.p,ItemEntity.class,6)) if(i.getItem().is(ItemTags.ARROWS) && !i.hasPickUpDelay()) i.playerTouch(c.p);
        return any;
    }
    static boolean pull(PerkAction c) {
        Entity t=c.l.getEntity(c.data.getUUID("line"));
        if(t==null || t.distanceTo(c.p)>32 || !c.p.hasLineOfSight(t)) return false;
        push(t,c.p.position().subtract(t.position()).normalize().scale(1.25).add(0,.25,0));
        c.data.remove("hook"); return true;
    }
    static void death(LivingDeathEvent e) {
        if(e.getSource().getEntity() instanceof ServerPlayer p && has(p,"archery.pull_arrows") && e.getEntity() instanceof Mob m) {
            var d=state(m);
            if(!d.hasUUID("archer") || !p.getUUID().equals(d.getUUID("archer"))) return;
            int n=d.getInt("arrows"); d.remove("arrows");
            if(n>0) m.spawnAtLocation(new ItemStack(Items.ARROW,n));
        }
    }
    static void launch(EntityJoinLevelEvent e) {
        if(e.loadedFromDisk() || !(e.getEntity() instanceof AbstractArrow a) || !(a.getOwner() instanceof ServerPlayer p)) return;
        if(gun(p.getMainHandItem())) round(p,a,p.getMainHandItem());
        var arrow=a.getPickupItemStackOrigin();
        if(marked(arrow,"whistle") && has(p,"archery.whistler")) state(a).putBoolean("whistle",true);
        if(marked(arrow,"line") && has(p,"archery.line_arrow")) state(a).putBoolean("line",true);
    }
    public static void round(ServerPlayer p,Entity shot,ItemStack gun) {
        var d=state(p);
        if(marked(gun,"grains")) mark(gun,"grains","");
        if(marked(gun,"clean")) mark(gun,"clean","");
        if(marked(gun,"wadding")) mark(gun,"wadding","");
        if(has(p,"gunnery.tracers")) {
            int n=d.getInt("tracer")+1; d.putInt("tracer",n%5);
            if(n==5) shot.setGlowingTag(true);
        }
        if(has(p,"gunnery.sight_in")) {
            var pos=BlockPos.containing(p.pick(96,1,false).getLocation());
            int n=pos.asLong()==d.getLong("aim")?d.getInt("hits")+1:1;
            d.putLong("aim",pos.asLong()); d.putInt("hits",n);
            if(n==3) CustomData.update(DataComponents.CUSTOM_DATA,gun,t->t.putInt("rangeBlocks",(int)p.position().distanceTo(pos.getCenter())));
            if(tag(gun).contains("rangeBlocks") && Math.abs(tag(gun).getInt("rangeBlocks")-p.position().distanceTo(pos.getCenter()))<2) shot.setNoGravity(true);
        }
    }
    static void hit(LivingDamageEvent.Post e) {
        if(e.getSource().getEntity() instanceof ServerPlayer p && e.getSource().getDirectEntity()==p
                && has(p,"gunnery.pistol_whip") && gun(p.getMainHandItem()) && !loaded(p,p.getMainHandItem()))
            e.getEntity().knockback(.65,p.getX()-e.getEntity().getX(),p.getZ()-e.getEntity().getZ());
    }
    static void impact(ProjectileImpactEvent e) {
        if(!(e.getProjectile() instanceof AbstractArrow a) || !(a.getOwner() instanceof ServerPlayer p)) return;
        if(e.getRayTraceResult() instanceof EntityHitResult h && h.getEntity() instanceof Mob m && a.pickup==AbstractArrow.Pickup.ALLOWED
                && a.getPickupItemStackOrigin().is(ItemTags.ARROWS) && has(p,"archery.pull_arrows")) {
            var d=state(m);
            int n=d.hasUUID("archer") && p.getUUID().equals(d.getUUID("archer"))?d.getInt("arrows"):0;
            d.putUUID("archer",p.getUUID()); d.putInt("arrows",Math.min(64,n+1)); a.pickup=AbstractArrow.Pickup.DISALLOWED;
        }
        if(state(a).getBoolean("whistle")) for(var m:near(a,net.minecraft.world.entity.monster.Monster.class,20)) {
            var at=e.getRayTraceResult().getLocation();
            m.getNavigation().moveTo(at.x,at.y,at.z,1.3);
        }
        if(state(a).getBoolean("line")) {
            Entity t=e.getRayTraceResult() instanceof EntityHitResult h?h.getEntity():near(a,ItemEntity.class,2).stream().findFirst().orElse(null);
            if(t instanceof ItemEntity || t instanceof Mob m && m.getBbWidth()<1 && FieldAnimals.ours(m,p)) {
                state(p).putUUID("line",t.getUUID()); start(p,"hook",400);
            }
        }
    }
    static void flight(EntityTickEvent.Post e) {
        if(!(e.getEntity() instanceof AbstractArrow a) || a.tickCount%4!=0 || a.tickCount>80 || !(a.getOwner() instanceof ServerPlayer p)) return;
        if(state(a).getBoolean("whistle") && a.getDeltaMovement().lengthSqr()>.02) sound(a,SoundEvents.NOTE_BLOCK_FLUTE.value(),2);
        if(state(a).getBoolean("line")) line(p,p.getEyePosition(),a.position());
    }
    static boolean catchItem(PerkAction c) {
        for(ItemEntity i:near(c.p,ItemEntity.class,3)) if(!i.onGround() && i.getDeltaMovement().lengthSqr()>.01) {
            i.setNoPickUpDelay(); i.playerTouch(c.p); return true;
        }
        return false;
    }
    static boolean flick(PerkAction c,boolean plant) {
        var hit=(BlockHitResult)c.p.pick(14,1,false); var b=hit.getBlockPos();
        if(!allowed(c.p,b)) return false;
        var s=c.l.getBlockState(b);
        if(plant && s.is(Blocks.FARMLAND) && c.l.isEmptyBlock(b.above()) && allowed(c.p,b.above())) {
            var crop=((BlockItem)c.h.getItem()).getBlock().defaultBlockState();
            if(!crop.canSurvive(c.l,b.above()) || !c.l.setBlockAndUpdate(b.above(),crop)) return false;
            ExileServices.cropTraits().planted(c.l,b.above(),crop,c.h);
        } else if(!plant && s.getBlock() instanceof ButtonBlock button) button.press(s,c.l,b,c.p);
        else if(!plant) {
            var frames=c.l.getEntitiesOfClass(ItemFrame.class,new AABB(b).inflate(.6));
            if(frames.isEmpty()) return false;
            frames.getFirst().hurt(c.p.damageSources().playerAttack(c.p),1);
        } else return false;
        line(c.p,c.p.getEyePosition(),hit.getLocation()); c.h.shrink(1); return true;
    }
    static boolean skip(PerkAction c) {
        var at=c.p.pick(12,1,true).getLocation();
        if(!c.l.getFluidState(BlockPos.containing(at.add(0,-.1,0))).is(FluidTags.WATER)) return false;
        Vec3 step=c.p.getLookAngle().multiply(1,0,1).normalize();
        for(int i=0;i<20;i++) {
            var next=at.add(step);
            if(c.l.getBlockState(BlockPos.containing(next)).isSolid()) break;
            if(i%4==0) Cue.motes(c.l,next,ParticleTypes.SPLASH,6,.1);
            for(Mob m:c.l.getEntitiesOfClass(Mob.class,new AABB(next,next).inflate(.6))) {
                m.hurt(c.p.damageSources().playerAttack(c.p),2); c.h.shrink(1); return true;
            }
            at=next;
        }
        c.h.shrink(1); return true;
    }
    static void tick(ServerPlayer p) {
        var d=state(p);
        if(d.contains("sling")) {
            if(p.isShiftKeyDown()) d.putBoolean("aiming",true);
            else if(d.getBoolean("aiming")) { select(p,d.getInt("sling")); d.remove("sling"); d.remove("aiming"); }
        }
        if(p.tickCount%10!=0) return;
        if(has(p,"archery.range_stake") && d.contains("stake") && p.getUseItem().getItem() instanceof BowItem
                && d.getString("rangeWorld").equals(p.level().dimension().location().toString())) {
            BlockPos b=BlockPos.of(d.getLong("stake"));
            Cue.show(p,b,new ItemStack(Items.ARROW),(int)Math.round(p.position().distanceTo(b.getCenter())));
        }
        if(has(p,"hats.feather_in_your_cap") && marked(p.getItemBySlot(EquipmentSlot.HEAD),"feather"))
            for(var q:Fellows.partyNear(p,p.position(),24)) if(q!=p) Cue.show(q,p.blockPosition().above(),new ItemStack(Items.FEATHER));
        if(has(p,"gunnery.dig_in") && Stance.crouchingFor(p)>=40 && gun(p.getMainHandItem()) && p.level().getBlockState(p.getOnPos()).is(BlockTags.DIRT)) {
            var b=p.blockPosition().relative(p.getDirection());
            if(allowed(p,b) && p.level().isEmptyBlock(b) && ready(p,"dug",200)) {
                var s=Blocks.MUD_BRICK_SLAB.defaultBlockState();
                if(p.getInventory().contains(new ItemStack(Items.DIRT)) && p.level().setBlockAndUpdate(b,s))
                    p.getInventory().clearOrCountMatchingItems(i->i.is(Items.DIRT),1,p.inventoryMenu.getCraftSlots());
            }
        }
    }
}
