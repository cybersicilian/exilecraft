package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.anim.Beats;
import com.cybersicilian.exile_core.anim.WorkBeat;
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
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.critters.CritterNet;
import com.cybersicilian.exile_core.sky.LocalSky;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.animal.horse.Llama;

final class FieldAnimals {
    // A direct camera packet keeps the body at the launch point. ServerPlayer.setCamera would move it.
    private record Flight(Animal bird,long until) {}
    private static final Map<ServerPlayer,Flight> flights=new WeakHashMap<>();
    static boolean scout(ServerPlayer p,Animal bird) {
        var d=state(bird);
        if(!d.hasUUID("fedBy") || !Characters.is(p,d.getUUID("fedBy")) || bird.isPassenger()
                || p.getCamera()!=p || flights.containsKey(p) || active(bird,"scout"))return false;
        var dest=p.position().add(p.getLookAngle().multiply(1,0,1).normalize().scale(14));
        var next=BlockPos.containing(dest);
        if(!p.level().hasChunkAt(next) || !p.level().getWorldBorder().isWithinBounds(next))return false;
        if(!bird.getNavigation().moveTo(dest.x,dest.y+(bird instanceof Parrot?3:0),dest.z,1.6))return false;
        start(bird,"scout",160);
        flights.put(p,new Flight(bird,p.level().getGameTime()+80));
        p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetCameraPacket(bird));
        return true;
    }
    private static void flight(ServerPlayer p){
        var f=flights.get(p);
        if(f==null)return;
        if(p.level()==f.bird.level() && p.level().getGameTime()<f.until && p.isAlive() && f.bird.isAlive()
                && p.distanceToSqr(f.bird)<1024 && p.getCamera()==p && p.hurtTime==0)return;
        flights.remove(p);
        p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetCameraPacket(p.getCamera()));
    }

    static boolean bird(Mob m) { return m instanceof Parrot || m instanceof Chicken || kind(m).matches("(?:.*_)?(?:[a-z]*bird|crow|owl|hawk|duck|raven|emu|roadrunner|penguin|falcon|eagle|gull|goose|peacock|turkey|ostrich|pigeon|finch|sparrow|flamingo|vulture|cassowary|pelican|toucan)(?:_.*)?"); }
    static boolean ours(Mob m,ServerPlayer p) {
        return !(m instanceof OwnableEntity o) || o.getOwnerUUID()==null || p.getUUID().equals(o.getOwnerUUID());
    }
    /** A train is only available when its head is being led by this player. Never take another owner’s tail. */
    static boolean availableTrain(Llama tail, ServerPlayer p) {
        Llama current = tail;
        for (int n = 0; n < 8 && current != null && ours(current, p); n++) {
            if (current.isLeashed()) return current.getLeashHolder() == p;
            current = current.getCaravanHead();
        }
        return false;
    }
    static boolean stock(PerkAction c) { return c.mob instanceof Animal && ours(c.mob,c.p); }
    static void init() {
        ServerPerkTicks.add(e -> {if(!flights.isEmpty())flight((ServerPlayer)e.getEntity());});
        ServerPerkTicks.add(e->tick((ServerPlayer)e.getEntity()));
        NeoForge.EVENT_BUS.addListener(FieldAnimals::target);
        NeoForge.EVENT_BUS.addListener(FieldAnimals::eat);
        NeoForge.EVENT_BUS.addListener(FieldAnimals::track);
        NeoForge.EVENT_BUS.addListener(FieldAnimals::lure);
        NeoForge.EVENT_BUS.addListener(FieldAnimals::mobTick);
        add("bird_feeding.birdsong", "an empty hand or wheat seeds", "Whistle to bring free birds within 24 m to you.",
                c -> (c.h.isEmpty() || c.h.is(Items.WHEAT_SEEDS)) && BirdCalls.canCall(c.p), c -> BirdCalls.whistle(c.p));
        add("bird_feeding.perch", "empty hand and a free bird you fed", "Pick up a bird you fed. Crouch on the ground to set it down.",
                c -> stock(c) && bird(c.mob) && c.h.isEmpty() && !c.p.isVehicle() && !c.mob.isPassenger()
                        && BirdCalls.fed(c.mob,c.p) && BirdCalls.free(c.mob,c.p), c -> {
            if(!c.mob.startRiding(c.p,true)) return false;
            c.p.swing(net.minecraft.world.InteractionHand.MAIN_HAND,true); start(c.mob,"perch",1200);
            state(c.mob).putBoolean("carriedBird",true); return true;
        });
        add("caravaneering.hitch_on", "a lead, a free llama and a train you lead", "Hold a lead and select a free llama within 8 m of your caravan’s tail.",
                c -> stock(c) && c.mob instanceof Llama && c.h.is(Items.LEAD), c -> {
            for(Llama tail:near(c.mob,Llama.class,8)) if(!tail.hasCaravanTail() && availableTrain(tail, c.p)) {
                var llama=(Llama)c.mob;
                if(llama.inCaravan() || llama.isLeashed() || llama.hasCaravanTail()) return false;
                llama.joinCaravan(tail); return true;
            } return false;
        });
        add("fishing.read_the_rise", "fishing rod", "Watch for feeding rings before casting. Try other water if there are none.",
                c -> c.h.getItem() instanceof FishingRodItem, FishingGround::rise);
        add("fishing.unhook", "cast line and rod", "Release the line and recover any live bait on your rod.",
                c -> c.p.fishing!=null, FishingGround::release);
        add("fishing.dip_net", "bug net and off-hand bucket", "Scoop a shallow fish with its water. A water bucket also works.",
                c -> c.h.is(CritterNet.NETS) && (c.o.is(Items.BUCKET) || c.o.is(Items.WATER_BUCKET)) && c.mob instanceof AbstractFish, FishingGround::dip);
        add("fishing.bait_bucket", "fish bucket and off-hand rod", "Bait the next cast with a live fish.",
                c -> c.hand("(cod|salmon|tropical_fish)_bucket") && c.o.getItem() instanceof FishingRodItem, c -> {
            if(marked(c.o,"bait")) return false;
            mark(c.o,"bait",name(c.h)); return c.make(new ItemStack(Items.WATER_BUCKET));
        });
        add("fishing.mend_nets", "damaged bug net and off-hand string", "Mend your hand net with one string.",
                c -> c.h.is(CritterNet.NETS) && c.h.isDamaged() && c.o.is(Items.STRING), c -> repair(c));
        add("foraging.cupped_hands", "empty hands", "Cup a critter. Repeat to release it early.",
                WildSurvey::canCup, WildSurvey::cup);
        QuarrySigns.register();
        add("hunting.read_the_scat", "ground near a game trail", "Search the ground for droppings and follow the freshest print.",
                c -> c.block, QuarrySigns::scat);
        add("hunting.mud_up", "mud", "Coat yourself in mud to mask your scent.",
                c -> c.block && c.at("mud|muddy_mangrove_roots"), c -> c.buff("mud",24000));
        StockHandling.register();
        add("husbandry.bee_line", "a bee", "Watch its route home.",
                c -> c.mob instanceof Bee bee && bee.getHivePos()!=null, c -> {
            var home=((Bee)c.mob).getHivePos(); line(c.p,c.mob.position(),home.getCenter());
            NavigationPerks.lead(c.p,home,600); return true;
        });
        add("husbandry.ear_notch", "shears", "Notch your stock. The mark keeps them out of other keepers’ herds.",
                c -> stock(c) && c.h.is(Items.SHEARS) && !state(c.mob).contains("brand") && allowed(c.p,c.mob.blockPosition()), c -> brand(c));
        add("naturalist.open_hand", "food", "Offer food to nearby animals.",
                c -> !c.h.isEmpty(), c -> c.buff("feed",200));
        add("naturalist.foster", "a baby animal", "Find an adult of its kind to foster it.",
                c -> stock(c) && c.mob.isBaby(), c -> {
            for(Animal mother:near(c.mob,Animal.class,10)) if(!mother.isBaby() && mother.getType()==c.mob.getType() && ours(mother,c.p)) {
                state(c.mob).putUUID("mother",mother.getUUID()); glance(c.p,mother); return true;
            } return false;
        });
        add("naturalist.messenger_bird", "a tamed bird and one item", "Send to the nearest ally, or hold paper bearing a party member’s name off hand.",
                c -> !c.h.isEmpty() && c.mob instanceof TamableAnimal t && t.isOwnedBy(c.p) && bird(t), c -> {
            if (c.mob.isVehicle() || active(c.mob,"flight")) return false;
            String name = c.o.is(Items.PAPER) && c.o.has(DataComponents.CUSTOM_NAME) ? label(c.o) : "";
            var partners = Fellows.partyNear(c.p,c.p.position(),96).stream()
                    .filter(p -> p != c.p && p.isAlive())
                    .filter(p -> name.isEmpty() || p.getGameProfile().getName().equalsIgnoreCase(name)
                            || label(p).equalsIgnoreCase(name))
                    .sorted(Comparator.comparingDouble(p -> p.distanceToSqr(c.p))).toList();
            if (partners.isEmpty() || !name.isEmpty() && partners.size() != 1) return false;
            var friend = partners.getFirst();
            var parcel = new ItemEntity(c.l, c.mob.getX(), c.mob.getY(), c.mob.getZ(), c.h.copyWithCount(1));
            parcel.setTarget(friend.getUUID());
            if (!parcel.startRiding(c.mob,true) || !c.l.addFreshEntity(parcel)) {
                parcel.stopRiding();
                parcel.discard();
                return false;
            }
            if (c.mob.isPassenger()) c.mob.stopRiding();
            ((TamableAnimal)c.mob).setOrderedToSit(false);
            c.h.shrink(1);
            var order = state(c.mob);
            order.putUUID("deliver",friend.getUUID());
            order.putUUID("sender",c.p.getUUID());
            order.putUUID("parcel",parcel.getUUID());
            start(c.mob,"flight",600);
            return c.say("→ " + label(friend));
        });
        add("pest_control.find_the_hole", "vermin droppings", "Follow the trail back to the nest entrance.",
                c -> c.block, PestTrails::follow);
        add("petting.offer_a_hand", "an empty hand", "Let the animal sniff your hand.",
                c -> stock(c) && c.h.isEmpty(), c -> calm(c));
        add("petting.belly_rub", "a tamed pet", "Rub its belly and have it stay.",
                c -> c.mob instanceof TamableAnimal t && t.isOwnedBy(c.p), c -> {
            ((TamableAnimal)c.mob).setOrderedToSit(true);
            Cue.motes(c.l,c.mob.position(),ParticleTypes.HEART,6,.3); return calm(c);
        });
        add("riding.whistle_up", "", "Call your last mount.",
                c -> c.data.hasUUID("mount"), c -> {
            sound(c.p,SoundEvents.NOTE_BLOCK_FLUTE.value(),1.6f);
            return c.l.getEntity(c.data.getUUID("mount")) instanceof Mob m && !m.isVehicle() && ours(m,c.p)
                    && m.getNavigation().moveTo(c.p,1.4);
        });
        add("rustling.rebrand", "shears", "Replace a stock notch. This does not transfer tame ownership.",
                c -> stock(c) && c.h.is(Items.SHEARS) && state(c.mob).contains("brand"), c -> brand(c));
        add("vampire.lull", "a frightened animal", "Hum to calm it.",
                c -> stock(c), c -> calm(c));
        add("vampire.taste", "a wounded creature", "Taste its blood to learn its last meal and recent whereabouts.",
                c -> c.mob != null && com.cybersicilian.exile_core.forms.Vampire.drinkable(c.mob)
                        && c.mob.getHealth()<c.mob.getMaxHealth() && c.p.distanceToSqr(c.mob) <= 9,
                c -> history(c,c.mob));
        add("werewolf.nose_down", "", "Sniff for recent tracks.",
                c -> c.block, FieldAnimals::trail);
        add("werewolf.howl", "", "Howl for nearby wolves.",
                c -> true, c -> {
            sound(c.p,SoundEvents.WOLF_HOWL,1);
            for(Wolf w:near(c.p,Wolf.class,40)) { sound(w,SoundEvents.WOLF_HOWL,1.3f); glance(c.p,w); }
            return true;
        });
        add("werewolf.play_bow", "a wild wolf", "Bow and play.",
                c -> c.mob instanceof Wolf w && !w.isTame(), c -> {
            calm(c); c.mob.getNavigation().moveTo(c.p,1.2); push(c.mob,new Vec3(0,.36,0)); return true;
        });
    }

    static boolean repair(PerkAction c) {
        c.h.setDamageValue(Math.max(0,c.h.getDamageValue()-Math.max(1,c.h.getMaxDamage()/4)));
        c.o.shrink(1); return true;
    }
    static boolean calm(PerkAction c) {
        c.mob.setTarget(null); c.mob.getNavigation().stop(); c.mob.setLastHurtByMob(null);
        state(c.mob).putUUID("friend",c.p.getUUID()); start(c.mob,"calm",200); return true;
    }
    static boolean brand(PerkAction c) {
        var d=state(c.mob);
        String line=StockHandling.line(c.mob);
        d.putUUID("keeper",c.p.getUUID());
        d.putString("brand",label(c.p)); c.mob.setCustomName(Component.literal(label(c.p)+" · "+line));
        Beats.beat(c.p, WorkBeat.SHEAR, "husbandry");
        c.mob.setCustomNameVisible(true); c.h.hurtAndBreak(1,c.p,EquipmentSlot.MAINHAND); return true;
    }
    static boolean history(PerkAction c,Mob m) {
        var d=state(m);
        String food = d.contains("meal") ? d.getString("meal") : "No recorded meal";
        List<String> places = new ArrayList<>();
        for (String key : List.of("den", "lastTrack", "track")) {
            if (!d.contains(key)) continue;
            String place = BlockPos.of(d.getLong(key)).toShortString();
            if (!places.contains(place)) places.add(place);
        }
        return c.say(food + " · " + (places.isEmpty() ? "No recorded trail" : String.join(" → ", places)));
    }
    static boolean trail(PerkAction c) {
        for(Animal m:near(c.p,Animal.class,32)) {
            var d=state(m);
            if(!d.contains("track")) continue;
            BlockPos at=BlockPos.of(d.getLong("track"));
            if(!at.closerThan(c.b,8)) continue;
            line(c.p,c.b.getCenter(),at.getCenter());
            return c.say(label(m)+" · "+(c.now-d.getLong("passed"))/20+"s");
        } return false;
    }
    private static void fed(ServerPlayer p,Animal a,ItemStack item) {
        meal(a,item);
        if(bird(a))state(a).putUUID("fedBy",com.cybersicilian.exile_core.character.Characters.id(p));
    }
    static void meal(Mob m, ItemStack item) {
        var d=state(m);
        d.putString("meal",label(item));
        d.putLong("ate",m.level().getGameTime());
        d.remove("passedMeal");
    }
    private static void eat(LivingEntityUseItemEvent.Finish e) {
        if(e.getEntity() instanceof Mob m && !m.level().isClientSide && e.getItem().has(DataComponents.FOOD))
            meal(m,e.getItem());
    }
    private static void track(PlayerInteractEvent.EntityInteract e) {
        if(e.getEntity() instanceof ServerPlayer p && e.getTarget() instanceof Animal a
                && (a.isFood(e.getItemStack()) || a instanceof Parrot && e.getItemStack().is(ItemTags.PARROT_FOOD))){
            boolean wild = bird(a) && (!(a instanceof OwnableEntity o) || o.getOwnerUUID() == null);
            var before=e.getItemStack().copy();
            var stack=e.getItemStack();
            int age=a.getAge();
            boolean love=a.isInLove();
            p.server.tell(new net.minecraft.server.TickTask(p.server.getTickCount()+1,()->{
                if(a.isAlive() && (stack.getCount()<before.getCount() || !love && a.isInLove()
                        || age<0 && a.getAge()>age+2 || wild && a instanceof Parrot parrot && parrot.isOwnedBy(p))) {
                    fed(p,a,before);
                    if (wild) NicheActs.fedBird(p,a);
                }
            }));
        }
    }
    private static void target(LivingChangeTargetEvent e) {
        if(!(e.getNewAboutToBeSetTarget() instanceof ServerPlayer p) || !(e.getEntity() instanceof Mob m)) return;
        if(active(m,"murmuration")) { e.setNewAboutToBeSetTarget(null); return; }
        if(m instanceof Animal && (active(m,"calm") || state(m).hasUUID("friend") && p.getUUID().equals(state(m).getUUID("friend")))
            || NightPerks.unalarmed(m,p))
            e.setNewAboutToBeSetTarget(null);
    }
    private static void lure(net.neoforged.neoforge.event.entity.item.ItemTossEvent e) {
        if(!(e.getPlayer() instanceof ServerPlayer p)) return;
        var drop=e.getEntity(); var s=drop.getItem();
        if((s.is(ItemTags.PARROT_FOOD) || s.is(ItemTags.CHICKEN_FOOD) || s.is(ItemTags.VILLAGER_PLANTABLE_SEEDS)) && has(p,"bird_feeding.scatter_seed")) state(drop).putString("lure","birds");
        else if((s.is(ItemTags.FISHES) || s.is(com.cybersicilian.exile_core.fishing.Tackle.FISH_MEAL.get())
                || is(s,".*fish_scraps?|cut_bait|.*fish_slice|cod_slice|salmon_slice")) && has(p,"fishing.chum")) state(drop).putString("lure","fish");
        else if(is(s,".*cheese.*") && has(p,"pest_control.bait")) state(drop).putString("lure","pest");
        else if (WolfKin.sharing(p) && WolfKin.ownKill(p, s)) state(drop).putString("lure","wolves");
        else if((s.has(DataComponents.FOOD) || s.is(Items.WHEAT) || s.is(ItemTags.CHICKEN_FOOD)) && has(p,"hunting.bait_pile")) state(drop).putString("lure","game");
        else return;
        state(drop).putUUID("host",p.getUUID());
    }
    static void attract(ItemEntity drop) {
        var d=state(drop);
        String lure=d.getString("lure");
        if(lure.isEmpty()) return;
        for(Mob m:near(drop,Mob.class,16)) {
            if(!switch(lure) {
                case "birds" -> drop.onGround() && bird(m) && !m.isPassenger()
                        && (!(m instanceof OwnableEntity pet) || pet.getOwnerUUID() == null);
                case "fish" -> m instanceof AbstractFish && drop.isInWater();
                case "pest" -> drop.onGround() && m.getType().is(NicheActs.VERMIN) && !active(m,"smoked");
                case "wolves" -> m instanceof Wolf w && !w.isTame() && w.isFood(drop.getItem()) && w.hasLineOfSight(drop);
                case "game" -> drop.onGround() && m instanceof Animal a && QuarrySigns.game(a) && a.isFood(drop.getItem())
                        && Math.abs(LocalSky.solarTickOfDayAt(drop.level(),drop.blockPosition())-12000)<1800;
                default -> false;
            }) continue;
            if ("birds".equals(lure)) {
                m.getNavigation().moveTo(drop.getX(),drop.getY(),drop.getZ(),1.15);
                if (!m.onGround()) {
                    if (m.distanceToSqr(drop) < 4 && m.getY() > drop.getY() && m.hasLineOfSight(drop))
                        m.getMoveControl().setWantedPosition(drop.getX(), drop.getY(), drop.getZ(), 1);
                    continue;
                }
            } else {
                if (lure.equals("pest")) m.setTarget(null);
                m.getNavigation().moveTo(drop,1.15);
            }
            if(m.distanceTo(drop)<1.5 && !drop.getItem().isEmpty()) {
                if ("birds".equals(lure) && d.hasUUID("host") && m.hasLineOfSight(drop)
                        && drop.level().getPlayerByUUID(d.getUUID("host")) instanceof ServerPlayer feeder) {
                    state(m).putUUID("fedBy", Characters.id(feeder));
                    NicheActs.fedBird(feeder,m);
                }
                meal(m,drop.getItem());
                if (m instanceof AbstractFish) start(m,"feeding",160);
                if (m instanceof Wolf w && lure.equals("wolves") && d.hasUUID("host"))
                    WolfKin.remember(w, d.getUUID("host"));
                var remainder = drop.getItem().copy();
                remainder.shrink(1);
                if (remainder.isEmpty()) drop.discard(); else drop.setItem(remainder);
                break;
            }
        }
    }
    static void mobTick(net.neoforged.neoforge.event.tick.EntityTickEvent.Post e) {
        if(!(e.getEntity().level() instanceof ServerLevel l) || e.getEntity().tickCount%20!=0) return;
        if (e.getEntity() instanceof net.minecraft.world.entity.decoration.ItemFrame frame) {
            if ((frame.tickCount/20 + frame.getId()) % 16 == 0) Diorama.call(frame);
            return;
        }
        if (e.getEntity() instanceof Display.ItemDisplay stone && stone.getPersistentData().contains(GemAdornments.DISPLAY)) {
            var site = FieldMarks.get(l).sites.get(stone.getPersistentData().getLong(GemAdornments.DISPLAY));
            if (site == null || !site.hasUUID("entity") || !stone.getUUID().equals(site.getUUID("entity"))) stone.discard();
            return;
        }
        if (e.getEntity() instanceof Display.ItemDisplay bone && bone.getPersistentData().contains("exile_bone_pile")) {
            var at = BlockPos.of(bone.getPersistentData().getLong("exile_bone_pile"));
            if (!FieldMarks.markedAt(l,at,"bones")) bone.discard();
            return;
        }
        if(e.getEntity() instanceof ItemEntity i && i.getPersistentData().contains("exile_actions")) { attract(i); return; }
        if(!(e.getEntity() instanceof Mob m)) return;
        if (m.getTarget() instanceof ServerPlayer target && VampireSight.unseen(m, target)) {
            m.setTarget(null);
            m.getNavigation().stop();
        }
        if (m instanceof Wolf w && !w.isTame()) WolfKin.tick(l, w);
        if(m instanceof AbstractFish fish) FishingGround.graze(fish);
        if (m.getType().is(NicheActs.VERMIN)) PestTrails.track(l,m);
        if(m instanceof Animal || m.getType().is(NicheActs.VERMIN)) {
            var d=state(m);
            if(!d.contains("den")) d.putLong("den",m.blockPosition().asLong());
            if(m instanceof Animal a && m.tickCount%200==0) QuarrySigns.rest(l,a,d);
        }
        if (m.tickCount % 200 == 0 && (m instanceof Animal || m.getType().is(NicheActs.VERMIN)
                || com.cybersicilian.exile_core.forms.Vampire.drinkable(m)
                && (m.getPersistentData().contains("exile_actions") || l.players().stream().anyMatch(
                        p -> p.distanceToSqr(m) <= 32 * 32 && ExileSkills.has(p, "vampire.taste"))))) {
            var data = state(m);
            long here = m.blockPosition().asLong();
            if (data.contains("track") && data.getLong("track") != here) data.putLong("lastTrack", data.getLong("track"));
            data.putLong("track", here);
            data.putLong("passed", l.getGameTime());
        }
        if(!m.getPersistentData().contains("exile_actions")) return;
        var d=state(m);
        if(d.contains("seated") && !active(m,"seated")) {
            if(m.getPose()==Pose.SITTING) m.setPose(Pose.STANDING);
            d.remove("seated");
        }
        if(active(m,"listening")) m.getNavigation().stop();
        if(d.contains("cupped") && (!active(m,"cupped") || !(m.getVehicle() instanceof Player))) {
            if(m.getVehicle() instanceof Player) m.stopRiding();
            d.remove("cupped");
        }
        if(d.contains("perch") && (!active(m,"perch") || !(m.getVehicle() instanceof Player rider)
                || d.getBoolean("carriedBird") && rider.isShiftKeyDown() && rider.onGround())) {
            if(m.getVehicle() instanceof Player) m.stopRiding();
            d.remove("perch"); d.remove("carriedBird");
        }
        if(d.hasUUID("mother") && m.isBaby() && l.getEntity(d.getUUID("mother")) instanceof Animal mother) {
            if(m.distanceTo(mother)>3) m.getNavigation().moveTo(mother,1);
            else m.heal(.25f);
        }
        if(d.hasUUID("deliver")) {
            var t=l.getPlayerByUUID(d.getUUID("deliver"));
            boolean arrived = t != null && t.isAlive() && !t.isSpectator() && m.distanceTo(t)<2;
            if (arrived || t == null || !t.isAlive() || t.isSpectator() || !active(m,"flight")) {
                for (Entity passenger : m.getPassengers()) if (passenger instanceof ItemEntity parcel
                        && (!d.hasUUID("parcel") || d.getUUID("parcel").equals(parcel.getUUID()))) {
                    parcel.stopRiding();
                    if (!arrived && d.hasUUID("sender")) parcel.setTarget(d.getUUID("sender"));
                    parcel.setNoPickUpDelay();
                }
                d.remove("deliver");
                d.remove("sender");
                d.remove("parcel");
                d.remove("flight");
            } else m.getNavigation().moveTo(t,1.4);
        }
    }
    static void tick(ServerPlayer p) {
        if(p.tickCount%20!=0) return;
        if(active(p,"mud") && p.isInWaterRainOrBubble()) state(p).remove("mud");
        if(p.getVehicle() instanceof Mob m && has(p,"riding.whistle_up")) state(p).putUUID("mount",m.getUUID());
        boolean feed=active(p,"feed"), sugar=has(p,"rustling.sugar_lump") && p.getMainHandItem().is(Items.SUGAR);
        boolean perch=has(p,"standing_still.statue") && p.getDeltaMovement().horizontalDistanceSqr()<.0001;
        boolean flush=has(p,"hunting.flushed_birds");
        if(!feed && !sugar && !perch && !flush) return;
        for(Animal a:near(p,Animal.class,9)) {
            if(!ours(a,p) || a.isPassenger() || a.isVehicle()) continue;
            if(bird(a)) {
                if(flush) QuarrySigns.flush(p,a);
                if(perch && a.distanceTo(p)<2 && !p.isVehicle() && a.startRiding(p,true)) start(a,"perch",100);
            }
            var h=p.getMainHandItem();
            if(sugar || feed && a.isFood(h)) {
                a.getNavigation().moveTo(p,1);
                if(feed && a.isFood(h) && a.distanceTo(p)<2) {
                    fed(p,a,h); h.shrink(1); a.heal(3); state(p).remove("feed"); break;
                }
            }
        }
    }
}
