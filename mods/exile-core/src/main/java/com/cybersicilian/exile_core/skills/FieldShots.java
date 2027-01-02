package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.company.Fellows;
import com.cybersicilian.exile_core.cue.Cue;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.tags.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.animal.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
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
    // A short, explicit commitment to spend the cylinder. Changing weapons never transfers it.
    private static final Map<ServerPlayer,ItemStack> FAN = new WeakHashMap<>();
    public static boolean fanPrimed(ServerPlayer p, ItemStack gun) {
        return FAN.get(p) == gun && active(p,"fanCylinder");
    }
    public static void cancelFan(ServerPlayer p) {
        FAN.remove(p);
        state(p).remove("fanCylinder");
    }

    static void init() {
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST, HatTricks::tossed);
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
        add("archery.barrage", "a bow", "Toggle repeating shots. Hold a full draw to fire once a second, twice with Barrage.",
                c -> com.cybersicilian.exile_core.combat.RangedGear.bow(c.h), c -> {
                    boolean repeat = !c.data.getBoolean("repeatBow");
                    c.data.putBoolean("repeatBow",repeat);
                    return c.say(displayName("archery.barrage") + (repeat ? " ✓" : " ×"));
                });
        add("archery.pull_arrows", "empty hand", "Gather your spent arrows here.",
                c -> c.h.isEmpty(), c -> gather(c));
        recipe("archery.whistler", "arrow and off-hand sugar cane", "Tie a reed to one arrow.",
                c -> c.h.is(ItemTags.ARROWS) && c.o.is(Items.SUGAR_CANE), c -> tie(c,"whistle"));
        recipe("archery.line_arrow", "arrow and off-hand string, then bow", "Tie the arrow or pull a struck creature or item.",
                c -> c.h.is(ItemTags.ARROWS) && c.o.is(Items.STRING) || c.h.getItem() instanceof BowItem && active(c.p,"hook"), c -> c.h.is(ItemTags.ARROWS)?tie(c,"line"):pull(c));
        add("gunnery.fan_the_hammer", "a loaded revolver and empty off hand",
            "Prime the cylinder. Crouch and shoot within five seconds to fire every round.",
            c -> ntgl() && c.o.isEmpty() && NtglPerks.canFan(c.p, c.h) && !has(c.p, NtglPerks.FAN), c -> {
                FAN.put(c.p, c.h);
                start(c.p,"fanCylinder",100);
                return c.say("Crouch and shoot to empty the cylinder");
            });
        add("gunnery.tap_and_rack", "misfired gun and empty off hand", "Clear the lock for the next shot.",
                c -> gun(c.h) && c.o.isEmpty() && marked(c.h,"jam"), c -> clean(c));
        add("gunnery.sling", "an empty hand and a long gun outside the hotbar", "Crouch to draw the first long gun in your pack. Stand to stow it.",
                c -> c.h.isEmpty() && c.p.isShiftKeyDown() && !drawn.containsKey(c.p) && carriedGun(c.p)>=0, FieldShots::sling);
        GunsmithingPerks.actions();
        add("gunsmithing.sight_the_bore", "a gun", "Inspect wear, ammunition, half cock, fouling, wind and the treatments waiting on this gun.",
                c -> GunsmithingPerks.supported(c.h), GunsmithingPerks::inspect);
        recipe("gunsmithing.lap_the_bore", "a worn or fouled gun, off-hand sand and oil or dripping in your pack", "At a gun bench, vise or anvil, spend one sand and one oil or dripping to clear fouling, restore up to five shots and guard the next shot against damp.",
                c -> c.edit() && GunsmithingPerks.supported(c.h) && (c.h.isDamaged() || marked(c.h,"jam"))
                        && !com.cybersicilian.exile_core.gear.BrokenGear.isBroken(c.h) && c.o.is(Items.SAND) && (GunsmithingPerks.isGunBench(c.s) || c.at(".*(vise|anvil|workbench)")), c -> {
            for(ItemStack s:c.p.getInventory().items) if((is(s,"oil|.*_oil") || marked(s,"fat")) && s!=c.h && s!=c.o && HandCosts.stock(s)) {
                s.consume(1,c.p); c.o.consume(1,c.p);
                if (c.h.isDamaged()) c.h.setDamageValue(Math.max(0,c.h.getDamageValue()-5));
                return clean(c);
            } return false;
        });
        add("gunsmithing.dry_fire", "an empty gun", "Test an empty gun. The check spots damp, wear and fouling. A rough lock passes its next grade check, but a worn barrel or wet powder can still stop it.",
                c -> GunsmithingPerks.supported(c.h) && !loaded(c.p,c.h), GunsmithingPerks::dryFire);
        add("gunsmithing.half_cock", "a gun", "Toggle half cock. A high click arms the catch. It blocks a shot while hurt or after falling more than a block.",
                c -> GunsmithingPerks.supported(c.h), c -> { mark(c.h,"half",marked(c.h,"half")?"":"1"); sound(c.p,SoundEvents.LEVER_CLICK,marked(c.h,"half")?.5f:1.5f); return true; });
        add("gunsmithing.pull_the_ball", "a loaded gun or crossbow", "Unload a single returnable round. If you primed it with corned powder, that extra charge comes back separately. A crossbow returns the loaded bolt.",
                c -> gun(c.h) && loaded(c.p,c.h), c -> unload(c));
        recipe("gunsmithing.wadding", "a loaded gun and off-hand cloth or wool", "Spend cloth or wool on a loaded gun. The next shot resists damp and has less spread when aimed at least fifteen degrees down.",
                c -> GunsmithingPerks.supported(c.h) && c.off(".*(cloth|wool)") && loaded(c.p,c.h) && !marked(c.h,"wadding"), c -> { mark(c.h,"wadding","1"); c.o.shrink(1); return true; });
        recipe("hats.feather_in_your_cap", "a feather and one off-hand hat", "Spend one feather on your hat. Wear it to show a plume to party members within 24 m.",
                c -> c.h.is(Items.FEATHER) && OddJobsWaveFourPerks.isHat(c.o) && c.o.getCount() == 1 && !marked(c.o,"feather"), c -> { c.h.shrink(1); mark(c.o,"feather","1"); return true; });
        add("hats.hat_trick", "a hat in hand", "Keep holding the hat. For four seconds catch the first item another player tosses within 3 m.",
                c -> OddJobsWaveFourPerks.isHat(c.h) && !active(c.p,"catchHat"), c -> {
            start(c.p,"catchHat",80);
            return true;
        });
        add("hats.hats_off", "a hat and a bareheaded adult resident", "Give the resident your hat for five points of regard.",
                HatTricks::accepts, HatTricks::give);
        add("seed_spitting.ptooey", "a seed", "Spit at a button or frame.",
                c -> c.hand(".*seeds"), c -> flick(c,false));
        add("seed_spitting.spit_and_sow", "a seed", "Spit onto tilled soil.",
                c -> c.hand(".*seeds") && c.h.getItem() instanceof BlockItem, c -> flick(c,true));
        add("throwing.flick", "flint or pebble", "Flick at a button, displayed bottle or framed item.",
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
    private record Sling(int origin,int hand,ItemStack gun) {}
    private static final Map<ServerPlayer,Sling> drawn = new WeakHashMap<>();

    static int carriedGun(ServerPlayer p) {
        var inv = p.getInventory().items;
        for (int i=9;i<inv.size();i++) {
            var item = inv.get(i);
            if (gun(item) && (!ntgl() || !NtglPerks.sidearm(item))) return i;
        }
        return -1;
    }

    static boolean sling(PerkAction c) {
        int from = carriedGun(c.p);
        var inv = c.p.getInventory();
        if (from < 0 || !c.h.isEmpty()) return false;
        var gun = inv.removeItemNoUpdate(from);
        inv.setItem(inv.selected,gun);
        drawn.put(c.p,new Sling(from,inv.selected,gun));
        return true;
    }

    private static void stow(ServerPlayer p) {
        var sling = drawn.get(p);
        if (sling == null || p.isShiftKeyDown() && p.isAlive() && p.getInventory().selected == sling.hand) return;
        drawn.remove(p);
        var inv = p.getInventory();
        if (!p.isAlive() || inv.getItem(sling.hand) != sling.gun || !inv.getItem(sling.origin).isEmpty()) return;
        inv.setItem(sling.origin,inv.removeItemNoUpdate(sling.hand));
    }

    static void cycle(ServerPlayer p,int delta) {
        if (!(p.getUseItem().getItem() instanceof BowItem) || !(p.isShiftKeyDown() || has(p,"archery.pick_the_shaft"))) return;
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
                && state(p).contains("shaft")) {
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
        for (ItemEntity drop : near(c.p, ItemEntity.class, 6)) {
            var data = drop.getPersistentData();
            if (!data.hasUUID("exile_archer") || !c.p.getUUID().equals(data.getUUID("exile_archer"))) continue;
            drop.setNoPickUpDelay();
            drop.playerTouch(c.p);
            any = true;
        }
        return any;
    }
    static boolean pull(PerkAction c) {
        if (!c.data.hasUUID("line")) return false;
        Entity t=c.l.getEntity(c.data.getUUID("line"));
        if(t==null || !t.isAlive() || t.distanceTo(c.p)>32 || !c.p.hasLineOfSight(t)
                || !(t instanceof ItemEntity || t instanceof Mob m && m.getBbWidth()<1 && FieldAnimals.ours(m,c.p))) return false;
        push(t,c.p.position().subtract(t.position()).normalize().scale(1.25).add(0,.25,0));
        c.data.remove("hook"); return true;
    }
    // Credit the actual recoverable shaft exactly once, even for a piercing shot.
    private static void embed(AbstractArrow arrow, ServerPlayer archer, Mob target) {
        if (arrow.pickup != AbstractArrow.Pickup.ALLOWED
                || !(archer.isShiftKeyDown() || has(archer, "archery.pull_arrows"))) return;
        ItemStack stack = arrow.getPickupItemStackOrigin();
        if (!stack.is(ItemTags.ARROWS)) return;
        var key = "embedded_" + archer.getUUID();
        var data = state(target);
        var shafts = data.getList(key, net.minecraft.nbt.Tag.TAG_COMPOUND);
        shafts.add(stack.copyWithCount(1).save(target.registryAccess()));
        data.put(key, shafts);
        arrow.pickup = AbstractArrow.Pickup.DISALLOWED;
    }

    static void death(LivingDropsEvent e) {
        if (!(e.getSource().getEntity() instanceof ServerPlayer p) || !(e.getEntity() instanceof Mob m)) return;
        var d = state(m);
        var key = "embedded_" + p.getUUID();
        var stacks = d.getList(key, net.minecraft.nbt.Tag.TAG_COMPOUND);
        d.remove(key);
        for (int i = 0; i < stacks.size(); i++)
            recovered(e, p, m, ItemStack.parseOptional(m.registryAccess(), stacks.getCompound(i)));
        // Pre-component saves recorded just the count.
        if (d.hasUUID("archer") && p.getUUID().equals(d.getUUID("archer"))) {
            recovered(e, p, m, new ItemStack(Items.ARROW, d.getInt("arrows")));
            d.remove("arrows");
        }
    }

    private static void recovered(LivingDropsEvent e, ServerPlayer p, Mob m, ItemStack stack) {
        if (stack.isEmpty()) return;
        var drop = new ItemEntity(m.level(), m.getX(), m.getY(), m.getZ(), stack);
        drop.setTarget(p.getUUID());
        drop.getPersistentData().putUUID("exile_archer", p.getUUID());
        e.getDrops().add(drop);
    }

    private static final String SCATTER = "exile_scatter_load";
    private static void warningShot(ServerPlayer p, Entity shot) {
        if (has(p,OddJobsWaveSevenPerks.SPOOK_THE_HORSES) && shot.addTag(SCATTER))
            shot.getPersistentData().putUUID(SCATTER,com.cybersicilian.exile_core.character.Characters.id(p));
    }
    public static boolean warning(Projectile shot) { return shot.getTags().contains(SCATTER); }
    public static boolean takeWarningShot(ServerPlayer p, Projectile shot) {
        if (!shot.removeTag(SCATTER)) return false;
        var tag = shot.getPersistentData();
        if (!tag.hasUUID(SCATTER)) return false;
        UUID who = tag.getUUID(SCATTER);
        tag.remove(SCATTER);
        return com.cybersicilian.exile_core.character.Characters.is(p,who) && shot.level() == p.level()
                && p.isAlive() && !p.isSpectator();
    }
    static void launch(EntityJoinLevelEvent e) {
        if(e.loadedFromDisk() || !(e.getEntity() instanceof AbstractArrow a) || !(a.getOwner() instanceof ServerPlayer p)) return;
        if (!(a instanceof ThrownTrident)) warningShot(p,a);
        if(gun(p.getMainHandItem()) && com.cybersicilian.exile_core.event.CombatEvents.isGun(p.getMainHandItem()))
            round(p,a,p.getMainHandItem());
        var arrow=a.getPickupItemStackOrigin();
        if (marked(arrow, "whistle")) a.addTag(WHISTLE);
        if (marked(arrow, "line")) a.addTag(LINE);
    }
    public static void round(ServerPlayer p,Entity shot,ItemStack gun) {
        warningShot(p,shot);
        var d=state(p);
        if(marked(gun,"grains")) mark(gun,"grains","");
        if(marked(gun,"clean")) mark(gun,"clean","");
        if(marked(gun,"wadding")) mark(gun,"wadding","");
        if(has(p,"gunnery.tracers")) {
            int n=d.getInt("tracer")+1; d.putInt("tracer",n%5);
            if(n==5) {
                Vec3 from = p.getEyePosition(), motion = shot.getDeltaMovement();
                if (motion.lengthSqr() > .0001) {
                    Vec3 end = from.add(motion.normalize().scale(48));
                    var hit = p.level().clip(new net.minecraft.world.level.ClipContext(from, end,
                            net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, p));
                    for (var ally : Fellows.partyNear(p,p.position(),48)) line(ally,from,hit.getLocation());
                }
            }
        }
    }
    static void hit(LivingDamageEvent.Post e) {
        if (e.getNewDamage() > 0 && e.getSource().getDirectEntity() instanceof AbstractArrow arrow
                && arrow.getOwner() instanceof ServerPlayer archer && e.getEntity() instanceof Mob mob)
            embed(arrow, archer, mob);
        if(e.getSource().getEntity() instanceof ServerPlayer p && e.getSource().getDirectEntity()==p
                && e.getNewDamage()>0 && (p.isShiftKeyDown() || has(p,"gunnery.pistol_whip")) && ntgl() && NtglPerks.sidearm(p.getMainHandItem()) && !loaded(p,p.getMainHandItem()))
            e.getEntity().knockback(.65,p.getX()-e.getEntity().getX(),p.getZ()-e.getEntity().getZ());
    }
    private static final String WHISTLE = "exile_whistler";
    public static final String LINE = "exile_line_arrow";
    private static final Map<AbstractArrow, Set<Mob>> listeners = new WeakHashMap<>();

    private static void whistle(AbstractArrow arrow, Vec3 at) {
        if (arrow.isSilent()) return;
        arrow.level().playSound(null, at.x, at.y, at.z, SoundEvents.NOTE_BLOCK_FLUTE.value(), SoundSource.PLAYERS, 1, 2);
        var heard = listeners.computeIfAbsent(arrow, ignored -> Collections.newSetFromMap(new WeakHashMap<>()));
        heard.addAll(arrow.level().getEntitiesOfClass(Mob.class, new AABB(at, at).inflate(16),
                m -> m instanceof net.minecraft.world.entity.monster.Enemy && m.distanceToSqr(at) <= 256));
    }

    static void impact(ProjectileImpactEvent e) {
        if (!(e.getProjectile() instanceof AbstractArrow a) || !(a.getOwner() instanceof ServerPlayer p)) return;
        if (a.removeTag(WHISTLE)) {
            var at = e.getRayTraceResult().getLocation();
            whistle(a, at);
            var heard = listeners.remove(a);
            if (heard != null) for (var m : heard) {
                if (!m.isAlive() || m.level() != a.level()) continue;
                m.setTarget(null);
                m.getNavigation().moveTo(at.x, at.y, at.z, 1.3);
            }
        }
        if (a.removeTag(LINE) && e.getRayTraceResult() instanceof EntityHitResult h) {
            Entity t = h.getEntity();
            if (t instanceof ItemEntity || t instanceof Mob m && m.getBbWidth() < 1 && FieldAnimals.ours(m, p)) {
                state(p).putUUID("line", t.getUUID());
                start(p, "hook", 400);
                if (t instanceof ItemEntity) {
                    // The line catches the stack. Do not damage or destroy it.
                    e.setCanceled(true);
                    if (a.pickup == AbstractArrow.Pickup.ALLOWED)
                        t.spawnAtLocation(a.getPickupItemStackOrigin().copyWithCount(1));
                    a.discard();
                }
            }
        }
    }

    static void flight(EntityTickEvent.Post e) {
        if (!(e.getEntity() instanceof AbstractArrow a) || a.isRemoved() || a.tickCount % 4 != 1
                || !(a.getOwner() instanceof ServerPlayer p)) return;
        if (a.getTags().contains(WHISTLE) && a.getDeltaMovement().lengthSqr() > .02) whistle(a, a.position());
        if (a.getTags().contains(LINE)) line(p, p.getEyePosition(), a.position());
    }

    static boolean flick(PerkAction c,boolean plant) {
        var hit=(BlockHitResult)c.p.pick(14,1,false); var b=hit.getBlockPos();
        if (!plant) {
            var start = c.p.getEyePosition();
            var end = hit.getLocation();
            var item = c.l.getEntitiesOfClass(ItemEntity.class,new AABB(start,end).inflate(.3),
                    i -> i.isAlive() && i.getItem().getCount()==1 && i.getBoundingBox().inflate(.1).clip(start,end).isPresent()
                            && allowed(c.p,i.blockPosition()) && (i.getOwner()==null || i.getOwner()==c.p))
                    .stream().min(java.util.Comparator.comparingDouble(c.p::distanceToSqr)).orElse(null);
            if (item!=null) {
                var v = c.p.getLookAngle();
                item.setDeltaMovement(v.x*.45,-.4,v.z*.45);
                item.hasImpulse=true;
                line(c.p,start,item.position());
                c.h.shrink(1);
                return true;
            }
        }
        if(hit.getType()!=HitResult.Type.BLOCK || !allowed(c.p,b)
                || com.cybersicilian.exile_core.lockpick.Locks.keepsOut(c.l,b,c.p)) return false;
        var s=c.l.getBlockState(b);
        if(plant && s.is(Blocks.FARMLAND) && c.l.isEmptyBlock(b.above()) && allowed(c.p,b.above())) {
            var crop=((BlockItem)c.h.getItem()).getBlock().defaultBlockState();
            if(!crop.canSurvive(c.l,b.above()) || !c.l.setBlockAndUpdate(b.above(),crop)) return false;
            ExileServices.cropTraits().planted(c.l,b.above(),crop,c.h);
        } else if(!plant && s.getBlock() instanceof ButtonBlock button) button.press(s,c.l,b,c.p);
        else if(!plant && s.getBlock() instanceof com.cybersicilian.exile_core.storage.GearRackBlock shelf) {
            if (!shelf.dislodge(c.p,hit)) return false;
        } else if(!plant) {
            var frames=c.l.getEntitiesOfClass(ItemFrame.class,new AABB(b).inflate(.6));
            var frame=frames.stream().filter(f -> !f.getItem().isEmpty() && allowed(c.p,f.blockPosition())
                    && f.getBoundingBox().inflate(.08).clip(c.p.getEyePosition(),hit.getLocation()).isPresent())
                    .min(java.util.Comparator.comparingDouble(c.p::distanceToSqr)).orElse(null);
            if(frame==null || !frame.hurt(c.p.damageSources().playerAttack(c.p),1)) return false;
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
        if (d.getLong("catchHat") > p.level().getGameTime()) HatTricks.catchOne(p);
        if (p.tickCount % 4 == 0 && active(p, "hook") && d.hasUUID("line")) {
            Entity caught = p.serverLevel().getEntity(d.getUUID("line"));
            if (caught != null && caught.distanceTo(p) <= 32) line(p, p.getEyePosition(), caught.position());
        }
        stow(p);
        if (p.tickCount%4 == 0) GunPractice.sight(p);
        if(p.tickCount%10!=0) return;
        if(d.contains("stake") && (p.isShiftKeyDown() || has(p,"archery.range_stake")) && p.getUseItem().getItem() instanceof BowItem
                && d.getString("rangeWorld").equals(p.level().dimension().location().toString())) {
            BlockPos b=BlockPos.of(d.getLong("stake"));
            Cue.show(p,b,new ItemStack(Items.ARROW),(int)Math.round(p.position().distanceTo(b.getCenter())));
        }
        if (marked(p.getItemBySlot(EquipmentSlot.HEAD), "feather"))
            for(var q:Fellows.partyNear(p,p.position(),24)) if(q!=p) Cue.show(q,p.blockPosition().above(),new ItemStack(Items.FEATHER));
        if(Stance.crouchingFor(p) >= (has(p,"gunnery.dig_in") ? 40 : 70) && ntgl() && NtglPerks.heavy(p.getMainHandItem()) && p.level().getBlockState(p.getOnPos()).is(BlockTags.DIRT)) {
            var b=p.blockPosition().relative(p.getDirection());
            if (allowed(p,b) && p.level().isEmptyBlock(b) && !active(p,"dug") && p.level().getBlockState(b.below()).isFaceSturdy(p.level(),b.below(),Direction.UP)) {
                var bank=Blocks.DIRT_PATH.defaultBlockState();
                if(p.getInventory().contains(new ItemStack(Items.DIRT)) && bank.canSurvive(p.level(),b)
                        && p.level().isUnobstructed(bank,b,net.minecraft.world.phys.shapes.CollisionContext.empty())
                        && p.level().setBlockAndUpdate(b,bank)) {
                    p.getInventory().clearOrCountMatchingItems(i->i.is(Items.DIRT),1,p.inventoryMenu.getCraftSlots());
                    start(p,"dug",200);
                }
            }
        }
    }
}
