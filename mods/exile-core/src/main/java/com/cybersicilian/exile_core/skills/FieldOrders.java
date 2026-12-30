package com.cybersicilian.exile_core.skills;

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
import com.cybersicilian.exile_core.defense.TurretBlockEntity;
import com.cybersicilian.exile_core.event.SkillActs;
import com.cybersicilian.exile_core.lockpick.Locks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

final class FieldOrders {
    private static final Map<ServerPlayer,Deque<BlockPos>> trails=new WeakHashMap<>();
    private static final Map<ServerPlayer,List<UUID>> replies = new WeakHashMap<>();

    static void init() {
        com.cybersicilian.exile_core.character.CharacterVerbs.sight(p -> {
            var ids = replies.get(p);
            if (ids == null) return List.of();
            if (!active(p, "rollCall")) {
                replies.remove(p);
                return List.of();
            }
            var live = new ArrayList<Mob>();
            for (var id : ids)
                if (p.serverLevel().getEntity(id) instanceof Mob m && mine(m,p) && m.isAlive()) live.add(m);
            return live;
        });
        SentryOrders.init();
        ConstructOrders.init();
        Artillery.init();
        ServerPerkTicks.add(e -> tick((ServerPlayer)e.getEntity()));
        add("commanding.at_ease", "empty main hand, out of combat", "Call units within 48 blocks to rest or resume orders. Hold food off hand to heal two hearts per ration. Fighting units stay on duty.",
                c -> c.h.isEmpty() && c.target==null && !fighting(c.p), c -> {
            if (!c.data.getBoolean("rest") && near(c.p,Mob.class,48).stream().noneMatch(m -> directed(m,c.p))) return false;
            c.data.putBoolean("rest",!c.data.getBoolean("rest"));
            sound(c.p,SoundEvents.BELL_BLOCK,1); return true;
        });
        add("commanding.colour_party", "your unit and a banner or an empty hand", "Give a banner to a unit with a free off hand. Units on hold and idle constructs within 48 blocks form rings around it. Take the banner back empty-handed.",
                c -> directed(c.mob,c.p) && (c.h.is(ItemTags.BANNERS) && c.mob.getOffhandItem().isEmpty()
                        || c.h.isEmpty() && bearer(c.mob,c.p)), c -> {
            if (c.h.isEmpty()) {
                c.p.setItemInHand(InteractionHand.MAIN_HAND,c.mob.getOffhandItem());
                c.mob.setItemSlot(EquipmentSlot.OFFHAND,ItemStack.EMPTY);
                state(c.mob).remove("bannerOwner");
                if (c.data.hasUUID("standard") && c.mob.getUUID().equals(c.data.getUUID("standard"))) c.data.remove("standard");
                return true;
            }
            state(c.mob).putUUID("bannerOwner", Characters.id(c.p));
            c.mob.setItemSlot(EquipmentSlot.OFFHAND,c.h.split(1)); c.mob.setGuaranteedDrop(EquipmentSlot.OFFHAND);
            c.data.putUUID("standard",c.mob.getUUID()); return true;
        });
        add("summoning.roll_call", "both hands empty", "Clap to locate your constructs.",
                c -> c.h.isEmpty() && c.o.isEmpty(), c -> {
            sound(c.p,SoundEvents.WOODEN_TRAPDOOR_CLOSE,2);
            var ids = new ArrayList<UUID>();
            for (var m : units(c.p)) {
                ids.add(m.getUUID());
                sound(m,SoundEvents.IRON_GOLEM_STEP,1);
                if (m.distanceToSqr(c.p) > 48 * 48) {
                    var pos = m.blockPosition();
                    FeatKit.tellSelf(c.p, m.getName().getString()+" · "+pos.getX()+" "+pos.getY()+" "+pos.getZ());
                }
            }
            replies.put(c.p, ids);
            start(c.p, "rollCall", 100);
            return true;
        });
        add("summoning.heel", "your construct", "Toggle following your footsteps.",
                c -> mine(c.mob,c.p) && c.h.isEmpty(), c -> {
            var d=state(c.mob); d.putBoolean("heel",!d.getBoolean("heel"));
            if (d.getBoolean("heel")) {
                Servants.follow(c.mob);
                c.mob.clearRestriction();
                com.cybersicilian.exile_core.compat.golems.Golems.command(c.mob, "FOLLOW", c.p.blockPosition());
            }
            d.remove("borrower"); return true;
        });
        add("summoning.wind_the_key", "your construct, empty hand", "Wind it for another minute or mend a permanent unit.",
                c -> mine(c.mob,c.p) && c.h.isEmpty(), c -> {
            if(!ready(c.mob,"winding",600)) return false;
            Servants.wind(c.mob); sound(c.mob,SoundEvents.IRON_GOLEM_REPAIR,1); return true;
        });
        add("summoning.on_loan", "an ally beside your construct", "Lend the closest unit for one fight.",
                c -> c.ally(), c -> {
            var unit=near(c.p,Mob.class,5).stream().filter(m->mine(m,c.p) && !active(m,"loan"))
                    .min(Comparator.comparingDouble(c.p::distanceToSqr)).orElse(null);
            if(unit==null) return false;
            state(unit).putUUID("borrower",c.target.getUUID()); start(unit,"loan",2400);
            state(unit).remove("combat"); glance(c.p,unit); return true;
        });
    }
    /** Explicit commands can reach every loaded unit without loading or simulating distant chunks. */
    static List<Mob> units(ServerPlayer p) {
        var result = new ArrayList<Mob>();
        for (var e : p.serverLevel().getAllEntities())
            if (e instanceof Mob m && m.isAlive() && mine(m,p)) result.add(m);
        return result;
    }

    static boolean mine(Mob m,ServerPlayer p) {
        return m!=null && (Servants.servantOf(m,p) || m.getType().is(SkillActs.MINIONS)
                && m instanceof OwnableEntity owner && p.getUUID().equals(owner.getOwnerUUID()));
    }
    private static boolean directed(Mob m,ServerPlayer p) {
        return m!=null && m.isAlive() && (mine(m,p) || OrderDrills.underOrders(m,p));
    }

    private static boolean bearer(Mob m,ServerPlayer p) {
        if (!m.getOffhandItem().is(ItemTags.BANNERS)) return false;
        var u=state(m);
        if (u.hasUUID("bannerOwner")) return u.getUUID("bannerOwner").equals(Characters.id(p));
        var d=state(p);
        return d.hasUUID("standard") && m.getUUID().equals(d.getUUID("standard"));
    }

    private static void feed(ServerPlayer p,Mob unit) {
        var food=p.getOffhandItem();
        if (unit.getHealth()>=unit.getMaxHealth() || !food.has(DataComponents.FOOD) || !ready(unit,"ration",100)) return;
        var remains = food.get(DataComponents.FOOD).usingConvertsTo().map(ItemStack::copy).orElse(ItemStack.EMPTY);
        food.shrink(1);
        if (!remains.isEmpty()) give(p,remains);
        unit.heal(4);
        sound(unit,SoundEvents.GENERIC_EAT,1);
    }

    private static BlockPos slot(Mob bearer,int index) {
        double angle=index%8*Math.PI/4;
        int r=3+3*(index/8);
        return bearer.blockPosition().offset((int)Math.round(r*Math.cos(angle)),0,(int)Math.round(r*Math.sin(angle)));
    }

    static boolean fighting(ServerPlayer p) {
        return p.getLastHurtByMob()!=null && p.tickCount-p.getLastHurtByMobTimestamp()<120
                || p.getLastHurtMob()!=null && p.tickCount-p.getLastHurtMobTimestamp()<120;
    }
    static void tick(ServerPlayer p) {
        if(p.tickCount%10!=0) return;
        var d=state(p);
        boolean rest=d.getBoolean("rest") && has(p,"commanding.at_ease");
        if(rest && fighting(p)) { rest=false; d.remove("rest"); }
        var standard=d.hasUUID("standard") && has(p,"commanding.colour_party") && p.serverLevel().getEntity(d.getUUID("standard")) instanceof Mob m
                && directed(m,p) && bearer(m,p) && m.distanceToSqr(p)<=48*48?m:null;
        boolean heel=has(p,"summoning.heel");
        boolean trained=has(p,"summoning.custom_chassis") || has(p,"summoning.familiar");
        if(!trained && !rest && standard==null && !heel && !has(p,"summoning.on_loan") && !has(p,"commanding.at_ease")) return;
        var trail=trails.computeIfAbsent(p,k->new ArrayDeque<>());
        if(!p.blockPosition().equals(trail.peekLast())) {
            if(trail.size()>=32) trail.removeFirst();
            trail.add(p.blockPosition());
        }
        int i=0;
        var local=near(p,Mob.class,48);
        if(standard!=null) local.sort(Comparator.comparingInt(Entity::getId));
        for(var unit:local) {
            boolean struck=unit.getLastHurtByMob()!=null && unit.tickCount-unit.getLastHurtByMobTimestamp()<120;
            boolean resting=rest && !struck && unit.getTarget()==null;
            if(OrderDrills.underOrders(unit,p)) {
                if (resting) {
                    OrderDrills.give(unit,p,true,unit.blockPosition());
                    feed(p,unit);
                } else if (standard!=null && unit!=standard) OrderDrills.give(unit,p,false,slot(standard,i++));
                else OrderDrills.clear(unit);
                continue;
            }
            if(!mine(unit,p)) continue;
            var u=state(unit);
            if(u.hasUUID("borrower")) {
                if(active(unit,"loan") && has(p,"summoning.on_loan") && p.serverLevel().getEntity(u.getUUID("borrower")) instanceof ServerPlayer q
                        && Fellows.sameParty(p,q) && q.isAlive() && (!u.contains("combat") || active(unit,"combat"))) {
                    if(fighting(q)) {
                        start(unit,"combat",140);
                        LivingEntity foe=q.getLastHurtMobTimestamp()>q.getLastHurtByMobTimestamp()?q.getLastHurtMob():q.getLastHurtByMob();
                        if(foe instanceof Mob enemy && !mine(enemy,p) && !mine(enemy,q) && unit.canAttack(enemy)) unit.setTarget(enemy);
                    } else unit.getNavigation().moveTo(q,1.2);
                    continue;
                }
                u.remove("borrower"); u.remove("loan"); unit.setTarget(null); unit.getNavigation().moveTo(p,1.2);
            }
            if(resting) {
                unit.getNavigation().stop(); unit.setTarget(null);
                if(unit instanceof TamableAnimal pet) pet.setInSittingPose(true);
                start(unit,"resting",15);
                feed(p,unit);
                continue;
            }
            if(u.contains("resting") && unit instanceof TamableAnimal pet) { pet.setInSittingPose(pet.isOrderedToSit()); u.remove("resting"); }
            if(trained)ConstructOrders.command(p,unit);
            if(unit.getTarget()!=null) continue;
            if(heel && u.getBoolean("heel")) {
                var steps=new ArrayList<>(trail);
                int best=0;
                for(int j=1;j<steps.size();j++) if(unit.distanceToSqr(steps.get(j).getCenter())<=unit.distanceToSqr(steps.get(best).getCenter())) best=j;
                var next=steps.get(Math.min(steps.size()-1,best+1));
                var door=p.level().getBlockState(next);
                if(door.getBlock() instanceof DoorBlock doorBlock && door.is(BlockTags.WOODEN_DOORS) && allowed(p,next)
                        && unit.distanceToSqr(next.getCenter())<5 && !Locks.keepsOut(p.serverLevel(),next,p))
                    doorBlock.setOpen(p,p.level(),door,next,true);
                unit.getNavigation().moveTo(next.getX()+.5,next.getY(),next.getZ()+.5,1.25);
            } else if(standard!=null && standard!=unit) {
                BlockPos pos=slot(standard,i++);
                unit.getNavigation().moveTo(pos.getX()+.5,pos.getY(),pos.getZ()+.5,1);
            }
        }
    }
}
