package com.cybersicilian.exile_core.progress;

import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.hints.ExileHints;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

/**
 * A cannon fired ({@value #TRIGGER}, subject: the round's entity id): a Create Big Cannons round enters the world and a
 * player sits in the seat of a CBC cannon (mount or carriage) within {@value #REACH} blocks of it. CBC's rounds carry no
 * owner, so the seat says who fired, as Siegecraft's crew XP reads it ({@code SkillActs.onRound}). A cannon fired by
 * redstone with nobody seated counts for no one. Fires at most once a second per player (an autocannon's burst).
 */
final class CannonShots {
    static final String TRIGGER = "exile_core:cannon_fired";
    static final String CBC = "createbigcannons";
    static final double REACH = 24;
    static final long GAP = 20;

    private CannonShots() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener(CannonShots::onRound);
    }

    static void onRound(EntityJoinLevelEvent e) {
        if (e.loadedFromDisk() || e.getLevel().isClientSide() || !(e.getEntity() instanceof Projectile round)) return;
        if (!CBC.equals(BuiltInRegistries.ENTITY_TYPE.getKey(round.getType()).getNamespace())) return;
        ServerPlayer gunner = null;
        double best = Double.MAX_VALUE;
        for (Entity cannon : e.getLevel().getEntities(round, round.getBoundingBox().inflate(REACH),
                x -> CBC.equals(BuiltInRegistries.ENTITY_TYPE.getKey(x.getType()).getNamespace())
                        && x.getControllingPassenger() instanceof ServerPlayer p && !(p instanceof FakePlayer))) {
            double d = cannon.distanceToSqr(round);
            if (d < best) { best = d; gunner = (ServerPlayer) cannon.getControllingPassenger(); }
        }
        if (gunner != null && NicheActs.rationed(gunner, "cannon_fired_hint", GAP))
            ExileHints.fire(gunner, TRIGGER, BuiltInRegistries.ENTITY_TYPE.getKey(round.getType()).toString());
    }
}
