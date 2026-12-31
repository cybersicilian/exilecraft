package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.character.Characters;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.tags.*;
import net.minecraft.world.Container;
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
import com.cybersicilian.exile_core.lockpick.Locks;
import static com.cybersicilian.exile_core.skills.FeatKit.*;
import net.minecraft.world.entity.animal.horse.*;
import net.minecraft.world.entity.animal.camel.Camel;
import net.minecraft.world.entity.animal.armadillo.Armadillo;
import net.minecraft.world.entity.animal.axolotl.Axolotl;
import net.minecraft.world.entity.animal.sniffer.Sniffer;
import net.minecraft.world.entity.animal.frog.Frog;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.entity.monster.*;
import net.neoforged.neoforge.event.entity.EntityMountEvent;

public final class FeatAnimals {
    public static void spray(Squid squid) {
        if (squid.level() instanceof ServerLevel) start(squid, "spray", 40);
    }
    static void init() {
        NeoForge.EVENT_BUS.addListener(FeatAnimals::ride);
        NeoForge.EVENT_BUS.addListener(FeatAnimals::touch);
        NeoForge.EVENT_BUS.addListener(FeatAnimals::drop);
        ServerPerkTicks.add(e -> tick((ServerPlayer) e.getEntity()));
        act("milk_hand", "Call milk animals with an empty bucket.", c -> c.h.is(Items.BUCKET),
                c -> gather(c.p, false));
        act("shearer", "Call woolly sheep with shears.", c -> c.h.is(Items.SHEARS),
                c -> gather(c.p, true));
        act("hive_ear", "Listen at a tree.",
                c -> c.block && (c.s.is(BlockTags.LOGS) || c.s.getBlock() instanceof BeehiveBlock), c -> {
                    // Follow this trunk and its branches, never another tree across a gap.
                    var queue = new ArrayDeque<BlockPos>();
                    var seen = new HashSet<BlockPos>();
                    queue.add(c.b);
                    while (!queue.isEmpty() && seen.size() < 512) {
                        var b = queue.removeFirst();
                        if (!seen.add(b) || !b.closerThan(c.b, 16) || !c.l.hasChunkAt(b)) continue;
                        var block = c.l.getBlockState(b);
                        if (block.getBlock() instanceof BeehiveBlock
                                && c.l.getBlockEntity(b) instanceof net.minecraft.world.level.block.entity.BeehiveBlockEntity hive
                                && !hive.isEmpty()) return guide(c.p, b);
                        if (block.is(BlockTags.LOGS))
                            for (Direction side : Direction.values()) queue.add(b.relative(side));
                    }
                    return c.say("No bees.");
                });
        act("ant_track", "Follow the ants.", c -> true, c -> food(c));
        act("rat_friend", "Look for rat runs at a wall.", c -> c.block, c -> passage(c));
        act("turtle_friend", "Hold a swimming turtle with an empty hand.",
                c -> c.h.isEmpty() && c.mob instanceof Turtle && c.p.isInWater(), c -> {
                    start(c.p, "tow", 400);
                    c.data.putUUID("shell", c.mob.getUUID());
                    return true;
                });
        act("squid_ink", "Catch ink from a startled squid in a bottle.",
                c -> c.mob instanceof Squid && c.h.is(Items.GLASS_BOTTLE), c -> {
                    if (!active(c.mob, "spray") || !c.mob.hasLineOfSight(c.p)) return false;
                    state(c.mob).remove("spray");
                    c.h.shrink(1);
                    ItemStack ink = named(c.mob instanceof GlowSquid ? Items.GLOW_INK_SAC : Items.INK_SAC, "Bottled squid ink");
                    give(c.p, ink);
                    return true;
                });
        act("camel_friend", "Ask a camel to kneel.",
                c -> c.mob instanceof Camel && !c.mob.isVehicle() && c.mob.onGround(), c -> {
                    ((Camel) c.mob).sitDown();
                    return true;
                });
        act("sniffer_friend", "Point a nearby sniffer at soil.", c -> c.edit() && c.s.is(BlockTags.DIRT), c -> {
            for (Sniffer m : near(c.p, Sniffer.class, 12))
                if (!m.isBaby() && ready(m, "sniffer_friend", 2400)) {
                    walk(m, c.b);
                    pinForDig(m, c.b);
                    return true;
                }
            return false;
        });
        act("panda_friend", "Ask a panda for some bamboo.",
                c -> c.mob instanceof Panda && c.mob.getMainHandItem().is(Items.BAMBOO), c -> {
                    give(c.p, c.mob.getMainHandItem().split(1));
                    fx(c.p, MobEffects.DIG_SPEED, 1200);
                    return true;
                });
        act("llama_friend", "Ask a llama to follow or stay.", c -> c.mob instanceof Llama && owns(c.mob, c.p), c -> {
            start(c.mob, "pack", active(c.mob, "pack") ? 0 : 12000);
            return true;
        });
        act("villager_s_cat", "Ask a stray cat to find a town.", c -> c.mob instanceof Cat && wild(c.mob), c -> {
            var v = c.l.getPoiManager().find(t
                    -> t.is(net.minecraft.world.entity.ai.village.poi.PoiTypes.MEETING),
                    b -> true, c.b, 96, net.minecraft.world.entity.ai.village.poi.PoiManager.Occupancy.ANY);
            if (v.isEmpty())
                return false;
            walk(c.mob, v.get());
            return guide(c.p, v.get());
        });
        act("scarecrow", "Stretch your arms in a field.", c -> still(c.p), c -> {
            start(c.p, "scarecrow", 1200);
            return true;
        });
        act("shepherd_s_eye", "Count animals of the same kind.", c -> c.mob instanceof Animal, c -> {
            int n = (int) near(c.p, Animal.class, 32).stream().filter(a -> a.getType() == c.mob.getType()).count();
            String key = "flock:" + kind(c.mob);
            int old = c.data.getInt(key);
            c.data.putInt(key, n);
            return c.say(n + " " + label(c.mob) + (old > n ? " · " + (old - n) + " missing" : ""));
        });
        act("hoof_pick", "Tend a mount with an empty hand.",
                c -> c.mob instanceof AbstractHorse && c.h.isEmpty() && FieldAnimals.ours(c.mob, c.p), c -> {
                    boolean stone=c.mob.getPersistentData().contains(STONE);
                    if(stone)c.mob.getPersistentData().remove(STONE);
                    if(c.mob.removeEffect(MobEffects.MOVEMENT_SLOWDOWN) || stone)
                        return c.say(stone ? "Stone removed" : "Hooves clear");
                    if (c.mob.getHealth() < c.mob.getMaxHealth() && ready(c.mob, "hoofCare", 1200)) {
                        c.mob.heal(4);
                        return true;
                    }
                    return c.say(rough(c.mob) ? "Stone underfoot" : "Hooves clear");
                });
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.tick.EntityTickEvent.Post e) -> {
            if (e.getEntity() instanceof Sniffer m && !m.level().isClientSide && active(m, "digHere")) {
                BlockPos b = BlockPos.of(state(m).getLong("digAt"));
                if (m.blockPosition().closerThan(b, 2.5)) {
                    start(m, "digHere", 0);
                    m.transitionTo(Sniffer.State.DIGGING);
                }
            }
        });
    }
    static boolean gather(ServerPlayer p, boolean fleece) {
        boolean found = false;
        for (Animal a : near(p, Animal.class, 16)) {
            if (a.isBaby() || a.isLeashed() || !FieldAnimals.ours(a, p)) continue;
            if (fleece ? a instanceof Sheep sheep && !sheep.isSheared()
                    : a instanceof Cow || a instanceof net.minecraft.world.entity.animal.goat.Goat) {
                if (a.distanceTo(p) > 2) a.getNavigation().moveTo(p, 1.1);
                else a.getNavigation().stop();
                glance(p, a);
                found = true;
            }
        }
        return found;
    }
    static void pinForDig(Mob m, BlockPos b) {
        state(m).putLong("digAt", b.asLong());
        start(m, "digHere", 200);
    }
    static void walk(Mob m, BlockPos b) {
        m.getNavigation().moveTo(b.getX() + .5, b.getY() + 1, b.getZ() + .5, 1);
    }
    static boolean passage(PerkAction c) {
        if (c.face.getAxis().isVertical() || !c.s.isSolid()) return false;
        var side=c.face.getClockWise();
        int attempts=0;
        for(int i=0;i<=4;i++) for(int sign:new int[]{1,-1}) for(int depth=0;depth<=3;depth++){
            if(i==0 && sign<0)continue;
            var b=c.b.relative(side,i*sign).relative(c.face.getOpposite()).below(depth);
            if (!c.l.hasChunkAt(b) || !c.l.isEmptyBlock(b) || !c.l.isEmptyBlock(b.above())
                    || !c.l.getBlockState(b.below()).isSolid() || !allowed(c.p,b)) continue;
            if(++attempts>4)return false;
            if(CampWildlife.trail(c.p,b,false))return true;
        }
        return false;
    }
    static boolean food(PerkAction c) {
        for (var e : near(c.p, ItemEntity.class, 14))
            if (e.getItem().has(DataComponents.FOOD))
                return CampWildlife.trail(c.p,e.blockPosition(),true);
        for (int dx=-1;dx<=1;dx++) for (int dz=-1;dz<=1;dz++) {
            var chunk=c.l.getChunkSource().getChunkNow(c.p.chunkPosition().x+dx,c.p.chunkPosition().z+dz);
            if(chunk==null)continue;
            for (var b : chunk.getBlockEntitiesPos())
                if (close(c.p, b, 14) && allowed(c.p, b) && !Locks.keepsOut(c.l, b, c.p)
                        && c.l.getBlockEntity(b) instanceof Container box)
                    for (int i = 0; i < box.getContainerSize(); i++)
                        if (box.getItem(i).has(DataComponents.FOOD))
                            return CampWildlife.trail(c.p,b,true);
        }
        return false;
    }
    private static final String STONE = "exile_hoof_stone";

    /** Only a damaging landing on loose stone or a spike can lodge a stone. Normal gravel is safe. */
    private static void hoofInjury(LivingDamageEvent.Post e) {
        if (!(e.getEntity() instanceof AbstractHorse horse) || horse.level().isClientSide()
                || e.getNewDamage() <= 0 || !horse.isAlive()) return;
        var hit = e.getSource();
        if (hit.is(net.minecraft.world.damagesource.DamageTypes.STALAGMITE)
                || hit.is(net.minecraft.world.damagesource.DamageTypes.FALL) && horse.getBlockStateOn().is(Blocks.GRAVEL)) {
            if (!horse.getPersistentData().contains(STONE)) horse.getPersistentData().putInt(STONE, 0);
        }
    }

    static int nextHoofLoad(int load, boolean moving) {
        return Math.min(200, load + (moving ? 1 : 0));
    }

    /** Warn before ten seconds of weight-bearing movement, then limp briefly until the stone works loose. */
    private static void hoof(ServerPlayer rider, AbstractHorse horse) {
        var data = horse.getPersistentData();
        if (!data.contains(STONE) || horse.getControllingPassenger() != rider) return;
        if (feat(rider, "hoof_pick") && ready(rider, "hoof", 100)) tellSelf(rider, "Stone in hoof");
        int load = nextHoofLoad(data.getInt(STONE), horse.onGround()
                && (horse.getKnownMovement().horizontalDistanceSqr() > .001
                || horse.getDeltaMovement().horizontalDistanceSqr() > .001));
        if (load < 200) data.putInt(STONE, load);
        else {
            data.remove(STONE);
            horse.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100, 0));
        }
    }

    static boolean rough(Mob m) {
        return m.getBlockStateOn().is(Blocks.GRAVEL) || m.getBlockStateOn().is(Blocks.POINTED_DRIPSTONE);
    }
    static void ride(EntityMountEvent e) {
        if (!(e.getEntityMounting() instanceof ServerPlayer p)
                || !(e.getEntityBeingMounted() instanceof AbstractHorse h))
            return;
        if (feat(p, "horse_whisper") && !h.isTamed()) {
            if (e.isDismounting() && !p.isShiftKeyDown())
                state(h).putUUID("thrownRider", Characters.id(p));
            if (e.isMounting() && state(h).hasUUID("thrownRider")
                    && Characters.is(p, state(h).getUUID("thrownRider")) && h.tameWithName(p))
                state(h).remove("thrownRider");
        }
        if (e.isMounting() && p.isSprinting() && feat(p, "mounting_leap"))
            push(h, p.getDeltaMovement());
    }
    static void touch(PlayerInteractEvent.EntityInteract e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !(e.getTarget() instanceof Animal m))
            return;
        if (feat(p, "milk_hand") && e.getItemStack().is(Items.BUCKET)
                || feat(p, "shearer") && m instanceof Sheep && e.getItemStack().is(Items.SHEARS)) {
            m.getNavigation().stop();
            m.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 8, false, false));
        }
    }
    static void drop(net.neoforged.neoforge.event.entity.item.ItemTossEvent e) {
        if (e.getPlayer() instanceof ServerPlayer p && feat(p, "allay_friend"))
            for (var a : near(p, net.minecraft.world.entity.animal.allay.Allay.class, 16))
                if (a.hasLineOfSight(e.getEntity())) {
                    a.getNavigation().moveTo(e.getEntity(), 1.3);
                    start(e.getEntity(), "retrieve", 200);
                    var delivery = state(e.getEntity());
                    delivery.putUUID("returnTo", Characters.id(p));
                    delivery.putUUID("retriever", a.getUUID());
                    break;
                }
    }
    static void tick(ServerPlayer p) {
        if (p.getVehicle() instanceof AbstractHorse h) {
            if (feat(p, "mule_sense") && owns(h, p) && h.onGround()
                    && h.getDeltaMovement().horizontalDistanceSqr() > .001) {
                BlockPos b = BlockPos.containing(h.position().add(h.getDeltaMovement().multiply(1, 0, 1).normalize()));
                if (p.level().isEmptyBlock(b.below()) && p.level().isEmptyBlock(b.below(2))) {
                    push(h, Vec3.ZERO);
                    h.setZza(0);
                }
            }
            hoof(p, h);
            if (feat(p, "hoof_pick") && rough(h) && ready(p, "hoof", 100))
                tellSelf(p, "Stone underfoot");
            if (feat(p, "calm_seat")) {
                h.setStanding(false);
                if (h.isOnFire() && ready(h, "steadySeat", 600)) {
                    h.clearFire();
                    fx(h, MobEffects.FIRE_RESISTANCE, 100);
                }
            }
        }
        if (active(p, "tow") && state(p).hasUUID("shell")
                && p.serverLevel().getEntity(state(p).getUUID("shell")) instanceof Turtle t) {
            if (!p.isInWater() || !p.getMainHandItem().isEmpty() || p.distanceTo(t) > 5)
                start(p, "tow", 0);
            else
                push(p, t.position().subtract(p.position()).scale(.2).add(t.getDeltaMovement()));
        }
        if (!still(p) && active(p, "scarecrow"))
            start(p, "scarecrow", 0);
        if (p.tickCount % 20 != 0)
            return;
        if (feat(p, "broody")) {
            ItemStack egg =
                    p.getInventory().items.stream().filter(i -> i.is(Items.EGG)).findFirst().orElse(ItemStack.EMPTY);
            if (egg.isEmpty())
                state(p).remove("brood");
            else if (!state(p).contains("brood"))
                start(p, "brood", 24000);
            else if (!active(p, "brood")) {
                Chicken chick = EntityType.CHICKEN.create(p.level());
                if (chick != null) {
                    chick.setBaby(true);
                    chick.moveTo(p.position());
                    if (p.level().addFreshEntity(chick))
                        egg.shrink(1);
                }
                state(p).remove("brood");
            }
        }
        if (feat(p, "allay_friend"))
            for (ItemEntity i : near(p, ItemEntity.class, 16)) {
                if (!active(i, "retrieve")) continue;
                var delivery = state(i);
                if (delivery.hasUUID("returnTo") && Characters.is(p, delivery.getUUID("returnTo"))
                        && delivery.hasUUID("retriever")
                        && p.serverLevel().getEntity(delivery.getUUID("retriever")) instanceof net.minecraft.world.entity.animal.allay.Allay helper
                        && helper.isAlive() && helper.distanceToSqr(i) <= 9) {
                    delivery.remove("retrieve");
                    i.teleportTo(p.getX(), p.getY(), p.getZ());
                    i.playerTouch(p);
                }
            }
        if (!any(p, "frog_friend", "fox_friend", "crow_friend", "bat_friend", "cat_friend", "dog_friend", "owl_friend",
                    "toad_friend", "axolotl_friend", "armadillo_friend", "llama_friend", "scarecrow"))
            return;
        boolean sleep = p.isSleeping() || FeatRest.virtual(p);
        boolean camp = sleep || close(p, home(p), 16)
                || any(p, "frog_friend", "crow_friend", "bat_friend", "cat_friend", "owl_friend", "toad_friend")
                        && find(p, 7, FeatKit::hearth) != null;
        var list = near(p, Mob.class, 16);
        boolean danger = list.stream().anyMatch(m -> m instanceof Enemy);
        boolean cats = false, frogs = false;
        for (Mob m : list) {
            if (camp && m instanceof Cat cat && feat(p, "cat_friend") && FieldAnimals.ours(m, p)) {
                cats = true;
                if (m.distanceTo(p) > 2)
                    m.getNavigation().moveTo(p, 1);
                else
                    cat.setLying(true);
            }
            if (m instanceof Llama && owns(m, p) && active(m, "pack") && m.distanceTo(p) > 4 && feat(p, "llama_friend"))
                m.getNavigation().moveTo(p, 1.1);
            if (!wild(m))
                continue;
            if (feat(p, "fox_friend") && m instanceof Fox && !m.getMainHandItem().isEmpty()) {
                m.getNavigation().moveTo(p, 1.3);
                if (m.distanceTo(p) < 3)
                    give(p, m.getMainHandItem().split(1));
            }
            if (feat(p, "dog_friend") && m instanceof Wolf && p.serverLevel().isVillage(p.blockPosition())
                    && wild(m) && m.getTarget() == null) {
                m.getNavigation().moveTo(p, 1);
                for (Mob threat : list)
                    if (threat instanceof Enemy && threat.getTarget() == p && threat.distanceTo(m) < 8)
                        flee(threat, p);
            }
            if (feat(p, "armadillo_friend") && m instanceof Armadillo a) {
                if (a.isScared()) a.rollOut();
                if (p.isHolding(Items.BRUSH) && !a.isBaby()) {
                    glance(p, a);
                    a.getNavigation().moveTo(p, 1);
                }
            }
            if (feat(p, "axolotl_friend") && p.isInWater() && m instanceof Axolotl a) {
                a.getNavigation().moveTo(p, 1);
                if (p.isShiftKeyDown() && still(p) && a.distanceTo(p) <= 5) {
                    a.setPlayingDead(true);
                    if (ready(p, "playDead", 600)) fx(p, MobEffects.REGENERATION, 160);
                }
            }
            if (active(p, "scarecrow") && (FieldAnimals.bird(m) || m instanceof Rabbit))
                flee(m, p);
            if (camp && m instanceof Frog && feat(p, "frog_friend")) {
                frogs = true;
                m.getNavigation().moveTo(p, 1);
            }
            if (camp && m instanceof Bat a && feat(p, "bat_friend") && !p.level().canSeeSky(p.blockPosition())) {
                if (a.distanceTo(p) > 3)
                    push(a, p.position().subtract(a.position()).normalize().scale(.25));
                else
                    a.setResting(true);
                if (danger && p.isSleeping() && !feat(p, "heavy_sleeper"))
                    p.stopSleepInBed(true, true);
                if (danger && !feat(p, "heavy_sleeper") && FeatRest.virtual(p)) {
                    start(p, "asleep", 0);
                    p.serverLevel().updateSleepingPlayerList();
                }
            }
        }
        for (Mob m : list)
            if (cats && m instanceof Creeper || frogs && m instanceof Slime)
                flee(m, p);
        if (!camp)
            return;
        CampWildlife.camp(p,danger);
    }
}
