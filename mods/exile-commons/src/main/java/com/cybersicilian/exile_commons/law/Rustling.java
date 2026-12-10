package com.cybersicilian.exile_commons.law;

import com.cybersicilian.exile.rules.crime.Crime;
import com.cybersicilian.exile.rules.crime.CrimeKind;
import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.event.NicheActs;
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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.event.entity.living.BabyEntitySpawnEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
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
 * <p>Cost: a lead put on an animal is one town lookup; once a second, the animals each online player leads are
 * checked against their town's ground (only marked ones, near the player).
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

    private Rustling() {}

    static void init(IEventBus modBus) {
        NeoForge.EVENT_BUS.addListener(Rustling::onInteract);
        NeoForge.EVENT_BUS.addListener(Rustling::onBred);
        NeoForge.EVENT_BUS.addListener(Rustling::onTick);
        modBus.addListener((RegisterGameTestsEvent e) -> e.register(RustlingGameTest.class));
    }

    private static void onInteract(PlayerInteractEvent.EntityInteract e) {
        if (e.getEntity() instanceof ServerPlayer p && e.getTarget() instanceof Animal a && e.getItemStack().is(Items.LEAD)
                && !a.isLeashed()) leashed(p.serverLevel(), a);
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
            List<Animal> led = p.serverLevel().getEntitiesOfClass(Animal.class, p.getBoundingBox().inflate(LEAD_REACH),
                    a -> a.getLeashHolder() == p && townOf(a).isPresent());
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
            Crime crime = Crime.of(CrimeKind.THEFT, Characters.id(p), en.getKey(), HEAD_WORTH * herd.size());
            Witnesses.report(level, herd.get(0).blockPosition(), crime, List.copyOf(Theft.seen(level, p, false)));
        }
        if (head > 0) NicheActs.credit(p, RUSTLE, null, Math.min(8, head));
        return head;
    }
}
