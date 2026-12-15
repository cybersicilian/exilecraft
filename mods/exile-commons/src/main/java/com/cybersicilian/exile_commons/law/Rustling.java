package com.cybersicilian.exile_commons.law;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.crime.Crime;
import com.cybersicilian.exile.rules.crime.CrimeKind;
import com.cybersicilian.exile.rules.crime.CrimeUnlocks;
import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.skills.ExileSkills;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.BabyEntitySpawnEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Rustling (#1501, docs/progression/skills-niche-6.md): a town's livestock led off its ground on a lead. An animal is
 * the town's when a player first puts a lead on it standing in that town, outside a player's home, untamed and not a
 * player's ({@link #HERD_TOWN} on it from then). An animal a player bred, or first leashed out of any town, is theirs
 * ({@link #KEPT}) and never the town's, so leading your own herd through town is nothing (co-op: no player's or team's
 * animal is ever rustled). Led past its town's bounds, the animals going together train Rustling (a level a head, at
 * most 8) and are one {@link CrimeKind#THEFT} from the town at {@link #HEAD_WORTH} a head, seen by whoever sees the
 * rustler as a stolen item is ({@link Theft#seen}); the animal is then the rustler's, so it is rustled once.
 *
 * <p>Horse Thief pulls a raider off its mount and puts the thief in the saddle; Long Rope puts five animals on one
 * lead (sneak-use a lead on one of a group), Cattle Drive (99) ten; Sweet Talk (20) counts an animal that follows the
 * food in your hand as led; the skill's bonus quickens your walk while an animal is on your lead.
 *
 * <p>Rebrand (45): shears or dye used on a town's animal where it stands marks it over, and it is the rustler's
 * ({@link #rebrand}): unseen it is no crime, and it walks out of town as their own; seen, it is the theft there and
 * then. Stampede (70): a shot that lands by a town's animals scatters them, and for a minute the town is busy
 * rounding them up ({@link #stampede}): the first of them that rustler leads off is not missed.
 *
 * <p>Cost: a lead put on an animal is one town lookup; once a second, the animals each online player leads are
 * checked against their town's ground (only marked ones, near the player), and with Sweet Talk the animals near
 * someone holding their food.
 */
public final class Rustling {
    /** The Rustling act ({@code act_xp/law.json}). */
    static final ResourceLocation RUSTLE = ExileCommons.id("rustle");
    /** On an animal: the town it is the livestock of. */
    static final String HERD_TOWN = "exile_commons:herd_town";
    /** On an animal: a player's own (bred or caught by one), never any town's. */
    static final String KEPT = "exile_commons:kept";
    /** What a head of livestock is worth to the law, in copper. */
    static final long HEAD_WORTH = 60;
    /** How far a lead reaches, so where the led animals are looked for. */
    private static final double LEAD_REACH = 12;
    private static final int EVERY = 20;
    static final String HORSE_THIEF = "rustling.horse_thief", LONG_ROPE = "rustling.long_rope";
    /** The skill's bonus: speed while leading animals (skills/rustling.json). */
    static final String SPEED = "rustling.speed_leading_animals";
    private static final ResourceLocation LEADING = ExileCommons.id("rustling_leading");
    static final int SWEET_TALK = 20, CATTLE_DRIVE = 99;
    /** Animals one lead takes with Long Rope and with Cattle Drive, and how near the first they must stand. */
    static final int LONG = 5, DRIVE = 10;
    static final double ROPE_REACH = 6, COAX_REACH = 6;

    /** A pen spooked: by whom, and when. One a town; the first animal led off in it uses it up. Not saved. */
    private record Spooked(UUID who, long at) {}

    private static final Map<UUID, Spooked> STAMPEDES = new HashMap<>();

    private Rustling() {}

    static void init(IEventBus modBus) {
        NeoForge.EVENT_BUS.addListener(Rustling::onInteract);
        NeoForge.EVENT_BUS.addListener(Rustling::onBred);
        NeoForge.EVENT_BUS.addListener(Rustling::onTick);
        NeoForge.EVENT_BUS.addListener(Rustling::onImpact);
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> STAMPEDES.clear());
        modBus.addListener((RegisterGameTestsEvent e) -> e.register(RustlingGameTest.class));
    }

    private static void onInteract(PlayerInteractEvent.EntityInteract e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getHand() != InteractionHand.MAIN_HAND) return;
        if (NicheActs.real(p) && ExileSkills.has(p, HORSE_THIEF) && unhorse(p, e.getTarget())) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            return;
        }
        // Rebrand: the shears and the dye still do what they do; the event is left to them.
        if (e.getTarget() instanceof Animal marked && NicheActs.real(p)) rebrand(p, marked, e.getItemStack());
        if (!(e.getTarget() instanceof Animal a) || !e.getItemStack().is(Items.LEAD) || a.isLeashed()) return;
        leashed(p.serverLevel(), a);
        // Long Rope and Cattle Drive: sneaking, the one lead takes the animals standing with it too.
        if (NicheActs.real(p) && p.isSecondaryUseActive() && rope(p) > 1) {
            string(p, a, rope(p));
            if (!p.getAbilities().instabuild) e.getItemStack().shrink(1);
            p.level().playSound(null, a.blockPosition(), SoundEvents.LEASH_KNOT_PLACE, SoundSource.PLAYERS, 0.8F, 1.1F);
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
        }
    }

    // ---- Horse Thief, Long Rope, Cattle Drive, Sweet Talk and the bonus ---------------------------------------------

    static int level(ServerPlayer p) {
        return Skill.byId("rustling").map(s -> ExileSkills.level(p, s)).orElse(0);
    }

    /** How many animals one lead of {@code p}'s takes: ten at Cattle Drive (99), five with Long Rope, else one. */
    static int rope(ServerPlayer p) {
        return level(p) >= CATTLE_DRIVE ? DRIVE : ExileSkills.has(p, LONG_ROPE) ? LONG : 1;
    }

    /**
     * One lead on {@code first} and on the loose animals within {@link #ROPE_REACH} of it, {@code most} in all. Each
     * is judged as a lead put on it is ({@link #leashed}). Returns how many are on the rope.
     */
    static int string(ServerPlayer p, Animal first, int most) {
        ServerLevel level = p.serverLevel();
        first.setLeashedTo(p, true);
        int on = 1;
        for (Animal a : level.getEntitiesOfClass(Animal.class, first.getBoundingBox().inflate(ROPE_REACH),
                o -> o != first && o.isAlive() && !o.isLeashed() && !o.isVehicle())) {
            if (on >= most) break;
            leashed(level, a);
            a.setLeashedTo(p, true);
            on++;
        }
        return on;
    }

    /**
     * Horse Thief: {@code target} is a hostile rider or its mount: the rider is pulled off and {@code p} is in the
     * saddle. The mount is the thief's from then (never a town's), and it trains Rustling; a raider is no one the law
     * avenges, so it is no crime. True when the rider came off.
     */
    static boolean unhorse(ServerPlayer p, Entity target) {
        Entity mount = target instanceof Enemy && target.getVehicle() != null ? target.getVehicle()
                : target.getFirstPassenger() instanceof Enemy ? target : null;
        if (!(mount instanceof Mob) || mount instanceof Enemy || !(mount.getFirstPassenger() instanceof LivingEntity rider)) return false;
        rider.stopRiding();
        rider.knockback(0.8, p.getX() - rider.getX(), p.getZ() - rider.getZ());
        mount.getPersistentData().remove(HERD_TOWN);
        mount.getPersistentData().putBoolean(KEPT, true);
        p.startRiding(mount, true);
        p.level().playSound(null, mount.blockPosition(), SoundEvents.HORSE_SADDLE, SoundSource.PLAYERS, 0.8F, 1.1F);
        NicheActs.credit(p, RUSTLE, null, 1);
        return true;
    }

    /**
     * Sweet Talk (20): the animals near {@code p} that would follow what they hold, as though on a lead. Each is judged
     * as a lead put on it is, so a town's animal coaxed off its ground is rustled like one led.
     */
    static List<Animal> coaxed(ServerPlayer p) {
        ItemStack food = p.getMainHandItem();
        if (food.isEmpty() || level(p) < SWEET_TALK) return List.of();
        ServerLevel level = p.serverLevel();
        List<Animal> near = level.getEntitiesOfClass(Animal.class, p.getBoundingBox().inflate(COAX_REACH),
                a -> a.isAlive() && !a.isLeashed() && a.isFood(food));
        for (Animal a : near) leashed(level, a);
        near.removeIf(a -> townOf(a).isEmpty());
        return near;
    }

    // ---- Rebrand and Stampede ----------------------------------------------------------------------------------------

    /**
     * Rebrand (45): {@code p} uses {@code tool} (shears, a dye) on {@code a}, a town's animal: its mark is gone and it
     * is theirs. Whoever of the town sees it done sees a theft of one head; unseen, it trains Rustling and is nothing
     * to the law. True when the animal was marked over.
     */
    static boolean rebrand(ServerPlayer p, Animal a, ItemStack tool) {
        if (!tool.is(Items.SHEARS) && !(tool.getItem() instanceof DyeItem)) return false;
        ServerLevel level = p.serverLevel();
        if (level(p) >= CrimeUnlocks.REBRAND) leashed(level, a);   // judged as a lead put on it is
        Optional<UUID> town = townOf(a);
        if (!CrimeUnlocks.rebrands(level(p), town.isPresent())) return false;
        a.getPersistentData().remove(HERD_TOWN);
        a.getPersistentData().putBoolean(KEPT, true);
        level.playSound(null, a.blockPosition(), SoundEvents.SHEEP_SHEAR, SoundSource.PLAYERS, 0.8F, 0.8F);
        List<UUID> seen = List.copyOf(Theft.seen(level, p, false));
        if (Witnesses.seenByTownsfolk(level.getServer(), seen, Characters.id(p))) {
            Witnesses.report(level, a.blockPosition(), Crime.of(CrimeKind.THEFT, Characters.id(p), town.get(), HEAD_WORTH), seen);
        } else {
            NicheActs.credit(p, RUSTLE, null, 1);
        }
        return true;
    }

    private static void onImpact(ProjectileImpactEvent e) {
        if (!(e.getProjectile().level() instanceof ServerLevel level) || !(e.getProjectile().getOwner() instanceof ServerPlayer p)
                || !NicheActs.real(p) || e.getRayTraceResult().getType() != HitResult.Type.BLOCK
                || level(p) < CrimeUnlocks.STAMPEDE) return;
        stampede(level, p, e.getRayTraceResult().getLocation());
    }

    /**
     * Stampede (70): {@code p}'s shot lands at {@code at}. If one of a town's animals stands within
     * {@link CrimeUnlocks#STAMPEDE_SPOOK} of it, every animal within {@link CrimeUnlocks#STAMPEDE_REACH} bolts from
     * the shot and that town is busy for {@link CrimeUnlocks#STAMPEDE_TICKS}. Returns how many bolted.
     */
    static int stampede(ServerLevel level, ServerPlayer p, Vec3 at) {
        Optional<UUID> town = Optional.empty();
        for (Animal a : level.getEntitiesOfClass(Animal.class, new AABB(at, at).inflate(CrimeUnlocks.STAMPEDE_SPOOK), Animal::isAlive)) {
            leashed(level, a);
            town = townOf(a);
            if (town.isPresent()) break;
        }
        if (town.isEmpty()) return 0;
        int bolted = 0;
        for (Animal a : level.getEntitiesOfClass(Animal.class, new AABB(at, at).inflate(CrimeUnlocks.STAMPEDE_REACH),
                o -> o.isAlive() && !o.isLeashed() && !o.isVehicle())) {
            Vec3 away = a.position().subtract(at).multiply(1, 0, 1);
            if (away.lengthSqr() < 0.01) away = new Vec3(level.random.nextDouble() - 0.5, 0, level.random.nextDouble() - 0.5);
            away = away.normalize().scale(12);
            a.getNavigation().moveTo(a.getX() + away.x, a.getY(), a.getZ() + away.z, 1.6);
            bolted++;
        }
        if (bolted == 0) return 0;
        STAMPEDES.put(town.get(), new Spooked(Characters.id(p), level.getGameTime()));
        level.playSound(null, net.minecraft.core.BlockPos.containing(at), SoundEvents.HORSE_ANGRY, SoundSource.NEUTRAL, 1F, 0.9F);
        return bolted;
    }

    /** Whether {@code town} is busy with a stampede {@code who} set off; asking uses it up (one animal goes unmissed). */
    private static boolean busy(ServerLevel level, UUID town, UUID who) {
        Spooked s = STAMPEDES.get(town);
        if (s == null) return false;
        if (!CrimeUnlocks.busy(s.at(), level.getGameTime())) {
            STAMPEDES.remove(town);
            return false;
        }
        if (!s.who().equals(who)) return false;
        STAMPEDES.remove(town);
        return true;
    }

    /** The bonus: {@code p} walks faster while an animal is on their lead. Set or taken off once a second. */
    private static void pace(ServerPlayer p, boolean leading) {
        AttributeInstance speed = p.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed == null) return;
        double bonus = leading ? ExileSkills.bonus(p, SPEED) : 0;
        if (bonus <= 0) speed.removeModifier(LEADING);
        else speed.addOrUpdateTransientModifier(new AttributeModifier(LEADING, bonus, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }

    private static void onBred(BabyEntitySpawnEvent e) {
        if (e.getCausedByPlayer() != null && e.getChild() != null) e.getChild().getPersistentData().putBoolean(KEPT, true);
    }

    /** A lead goes on {@code a}: standing in a town, not a player's, it is that town's livestock; out of town, it is kept. */
    static void leashed(ServerLevel level, Animal a) {
        CompoundTag tag = a.getPersistentData();
        if (tag.hasUUID(HERD_TOWN) || tag.getBoolean(KEPT)) return;
        if (a instanceof OwnableEntity pet && pet.getOwnerUUID() != null) return;
        Optional<SettlementData.Town> town = SettlementData.get(level.getServer()).townAt(level, a.blockPosition());
        if (town.isEmpty()) tag.putBoolean(KEPT, true);
        else if (NicheActs.homeOwnerAt(level, a.blockPosition()).isEmpty()) tag.putUUID(HERD_TOWN, town.get().settlement.id);
    }

    /** The town {@code e} is the livestock of, if any. */
    static Optional<UUID> townOf(Entity e) {
        CompoundTag tag = e.getPersistentData();
        return tag.hasUUID(HERD_TOWN) ? Optional.of(tag.getUUID(HERD_TOWN)) : Optional.empty();
    }

    private static void onTick(ServerTickEvent.Post e) {
        if (e.getServer().getTickCount() % EVERY != 0) return;
        for (ServerPlayer p : e.getServer().getPlayerList().getPlayers()) {
            if (!NicheActs.real(p)) continue;
            List<Animal> onLead = p.serverLevel().getEntitiesOfClass(Animal.class, p.getBoundingBox().inflate(LEAD_REACH),
                    a -> a.getLeashHolder() == p);
            pace(p, !onLead.isEmpty());
            List<Animal> led = new ArrayList<>(onLead);
            led.removeIf(a -> townOf(a).isEmpty());
            led.addAll(coaxed(p));
            if (!led.isEmpty()) ledOff(p.serverLevel(), p, led);
        }
    }

    /**
     * {@code p} leads {@code led}: those outside their town's ground are rustled, one theft per town. Returns the head
     * rustled; animals still in town, or nobody's, are nothing.
     */
    static int ledOff(ServerLevel level, ServerPlayer p, List<Animal> led) {
        SettlementData data = SettlementData.get(level.getServer());
        Map<UUID, List<Animal>> byTown = new HashMap<>();
        for (Animal a : led) {
            Optional<SettlementData.Town> town = townOf(a).flatMap(data::town);
            if (town.isEmpty()) {
                a.getPersistentData().remove(HERD_TOWN);   // its town is gone
                continue;
            }
            if (!town.get().contains(level, a.blockPosition())) byTown.computeIfAbsent(town.get().settlement.id, k -> new ArrayList<>()).add(a);
        }
        int head = 0;
        for (Map.Entry<UUID, List<Animal>> en : byTown.entrySet()) {
            List<Animal> herd = en.getValue();
            for (Animal a : herd) {
                a.getPersistentData().remove(HERD_TOWN);
                a.getPersistentData().putBoolean(KEPT, true);
            }
            head += herd.size();
            // Stampede: the town is rounding up the rest, and one of these is not missed.
            int missed = CrimeUnlocks.missed(herd.size(), busy(level, en.getKey(), Characters.id(p)));
            if (missed == 0) continue;
            Crime crime = Crime.of(CrimeKind.THEFT, Characters.id(p), en.getKey(), HEAD_WORTH * missed);
            Witnesses.report(level, herd.get(0).blockPosition(), crime, List.copyOf(Theft.seen(level, p, false)));
        }
        if (head > 0) NicheActs.credit(p, RUSTLE, null, Math.min(8, head));
        return head;
    }
}
