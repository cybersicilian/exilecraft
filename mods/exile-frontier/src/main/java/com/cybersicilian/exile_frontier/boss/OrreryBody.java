package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.fx.BossParticles;
import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Gale Orrery's body as parts (#1953; split out of {@link GaleOrreryEntity}, #2164): Monster Expansion's part
 * hitboxes on its model's bones, and what each break does. The storm glass shatters and lets the storm loose, the gale
 * ring's slabs tear off and weaken every gust, the arm planets snap off (or derail on a broken track and fly loose
 * early), the vane snaps and takes the lance with it, and the fine rings' segments open gaps ({@link OrreryRings}).
 */
final class OrreryBody {
    private static final BossParticles.Set FX = BossParticles.of("gale_orrery");
    /** The gale ring's slabs, which carry the gusts; each broken one takes its share of every gust's strength. */
    static final List<String> SLABS = List.of("segment_0", "segment_1", "segment_2", "segment_3", "segment_4",
            "segment_5", "segment_6", "segment_7");
    /** The arm planets, in their look order (0 the green, 1 the blue with its moon, as {@link OrreryPlanetEntity}). */
    static final List<String> PLANETS = List.of("planet_a", "planet_b");
    /** What's left of a gust with every slab gone. */
    private static final double BARE_GUST = 0.4;
    /**
     * Its body as hitboxes: the storm glass a weak spot (1.5) that shatters at 6% of its health taken, letting the storm
     * loose and leaving the clockwork's heart bare (2.0); the gale ring's eight brass slabs, hard (0.6), each breaking off
     * at 2.5% of its health taken; the two arm planets (0.8), knocked off at 5% each, before half health, so they
     * never fly loose; the plumb bob, plain, the target low enough for a blade; the weathervane (0.8), snapped off at
     * 3%; the gimbal's eight gilt segments and the
     * tracks' eight wire quarters, hard (0.6) but fine, snapping at 2% and 1.5%.
     */
    static final BossParts.Spec SPEC = new BossParts.Spec(
            ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, "gale_orrery"), 1.0F,
            hitboxes(), zones(), Blocks.RAW_GOLD_BLOCK.defaultBlockState(), SoundEvents.ANVIL_LAND, SoundEvents.ANVIL_DESTROY);

    private static List<BossParts.Hitbox> hitboxes() {
        List<BossParts.Hitbox> out = new ArrayList<>(List.of(BossParts.Hitbox.of(GaleOrreryEntity.GLASS),
                BossParts.Hitbox.of("bob"), BossParts.Hitbox.of(GaleOrreryEntity.VANE_PART)));
        for (String bone : SLABS) out.add(BossParts.Hitbox.of(bone));
        for (String bone : PLANETS) out.add(BossParts.Hitbox.of(bone));
        for (String bone : OrreryRings.ALL) out.add(BossParts.Hitbox.of(bone));
        return out;
    }

    private static List<BossParts.Zone> zones() {
        List<BossParts.Zone> out = new ArrayList<>(List.of(
                BossParts.Zone.breaks(GaleOrreryEntity.GLASS, 1.5F, 0.06F, 2.0F).chips(Blocks.GLASS.defaultBlockState()),
                BossParts.Zone.weak("bob", 1.0F), BossParts.Zone.breaks(GaleOrreryEntity.VANE_PART, 0.8F, 0.03F, 0.0F)));
        for (String bone : SLABS) out.add(BossParts.Zone.breaks(bone, 0.6F, 0.025F, 0.0F));
        for (String bone : PLANETS) out.add(BossParts.Zone.breaks(bone, 0.8F, 0.05F, 0.0F));
        for (String bone : OrreryRings.GIMBAL) out.add(BossParts.Zone.breaks(bone, 0.6F, 0.02F, 0.0F));
        for (List<String> track : OrreryRings.TRACKS) {
            for (String bone : track) out.add(BossParts.Zone.breaks(bone, 0.6F, 0.015F, 0.0F));
        }
        return out;
    }

    private final GaleOrreryEntity orrery;

    OrreryBody(GaleOrreryEntity orrery) {
        this.orrery = orrery;
    }

    /**
     * A slab tears off on a gasp of wind; a planet snaps off its arm; the glass bursts and the storm spills out; a gimbal
     * segment snaps with a ring of chain, a track's wire with a twang.
     */
    void broken(ServerLevel level, String zone, Vec3 at) {
        if (GaleOrreryEntity.GLASS.equals(zone)) {
            level.sendParticles(FX.get("stormcloud"), at.x, at.y, at.z, 60, 1.2, 1.2, 1.2, 0.25);
            level.sendParticles(FX.get("static"), at.x, at.y, at.z, 50, 1.0, 1.0, 1.0, 0.4);
            level.playSound(null, at.x, at.y, at.z, SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 4.0F, 0.6F);
            level.playSound(null, at.x, at.y, at.z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.HOSTILE, 2.0F, 1.6F);
            letStormLoose(level, at);
        } else if (SLABS.contains(zone)) {
            level.sendParticles(FX.get("gale"), at.x, at.y, at.z, 24, 0.6, 0.6, 0.6, 0.15);
            level.playSound(null, at.x, at.y, at.z, SoundEvents.PHANTOM_SWOOP, SoundSource.HOSTILE, 2.0F, 1.5F);
        } else if (PLANETS.contains(zone)) {
            level.sendParticles(FX.get("static"), at.x, at.y, at.z, 30, 0.5, 0.5, 0.5, 0.2);
            level.playSound(null, at.x, at.y, at.z, SoundEvents.BEACON_DEACTIVATE, SoundSource.HOSTILE, 2.0F, 1.4F);
        } else if (GaleOrreryEntity.VANE_PART.equals(zone)) {
            orrery.unlockVane(); // a lance it was aiming goes with it (OrreryLance checks the vane as it would fly)
            level.sendParticles(FX.get("cog"), at.x, at.y, at.z, 16, 0.6, 0.3, 0.6, 0.1);
            level.playSound(null, at.x, at.y, at.z, SoundEvents.ANVIL_BREAK, SoundSource.HOSTILE, 2.0F, 1.5F);
        } else if (OrreryRings.GIMBAL.contains(zone)) {
            level.sendParticles(FX.get("filings"), at.x, at.y, at.z, 10, 0.4, 0.2, 0.4, 0.05);
            level.playSound(null, at.x, at.y, at.z, SoundEvents.CHAIN_BREAK, SoundSource.HOSTILE, 2.0F, 1.6F);
        } else if (OrreryRings.ALL.contains(zone)) {
            level.sendParticles(FX.get("static"), at.x, at.y, at.z, 8, 0.4, 0.1, 0.4, 0.1);
            level.playSound(null, at.x, at.y, at.z, SoundEvents.TRIPWIRE_DETACH, SoundSource.HOSTILE, 2.0F, 0.8F);
        }
    }

    /**
     * A planet still on its arm that runs onto a broken quarter of its track derails: it leaves the arm and flies loose
     * there and then, the release's planet come early.
     */
    void derail(ServerLevel level) {
        int look = OrreryRings.derailing(orrery, PLANETS);
        if (look < 0) return;
        Vec3 at = OrreryRings.at(orrery, PLANETS.get(look), 0);
        if (at == null) return;
        orrery.parts().shatter(PLANETS.get(look), true); // off its arm, not broken: it flies on
        level.sendParticles(FX.get("static"), at.x, at.y, at.z, 30, 0.5, 0.3, 0.5, 0.3);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.GRINDSTONE_USE, SoundSource.HOSTILE, 2.5F, 1.3F);
        loosePlanet(level, look, at, orrery.getTarget());
    }

    /**
     * The storm out of the broken glass, drifting over the fight on its own (Ian, 2026-12-03: "The storm should run loose
     * when the glass is broken"). It is never saved, so an Orrery whose glass is broken lets it out again when it has none.
     */
    void letStormLoose(ServerLevel level, Vec3 at) {
        LooseStormEntity storm = FrontierRegistries.LOOSE_STORM.get().create(level);
        if (storm != null) {
            storm.loose(orrery, at);
            level.addFreshEntity(storm);
        }
    }

    boolean stormLoose() {
        return !orrery.level().getEntitiesOfClass(LooseStormEntity.class, orrery.getBoundingBox().inflate(96.0),
                s -> s.from(orrery)).isEmpty();
    }

    /** Each gust's strength left: all of it with the ring whole, {@link #BARE_GUST} with every slab broken. */
    double gustShare() {
        long whole = SLABS.stream().filter(s -> !orrery.parts().broken(s)).count();
        return BARE_GUST + (1.0 - BARE_GUST) * whole / SLABS.size();
    }

    /** Both planets off their arms (not broken): a save past the release, so their hitboxes don't return. */
    void planetsGone() {
        for (String planet : PLANETS) orrery.parts().shatter(planet, true);
    }

    /** The release: the planets still on their arms fly loose (one broken off earlier stays gone), arms and hitboxes bare. */
    void spawnPlanets(ServerLevel level, @Nullable LivingEntity target) {
        List<Integer> loose = new ArrayList<>();
        for (int look = 0; look < PLANETS.size(); look++) {
            if (!orrery.parts().broken(PLANETS.get(look))) loose.add(look);
            orrery.parts().shatter(PLANETS.get(look), true);
        }
        for (int i = 0; i < loose.size(); i++) {
            double a = i * Math.PI * 2.0 / loose.size();
            loosePlanet(level, loose.get(i), orrery.position().add(Math.cos(a) * 4.5, 0.0, Math.sin(a) * 4.5), target);
        }
    }

    /** Planet {@code look} flying loose from {@code at}, its orbit round the Orrery taken up from there. */
    private void loosePlanet(ServerLevel level, int look, Vec3 at, @Nullable LivingEntity target) {
        OrreryPlanetEntity planet = FrontierRegistries.ORRERY_PLANET.get().create(level);
        if (planet == null) return;
        planet.moveTo(at.x, at.y, at.z, 0.0F, 0.0F);
        planet.setOrbit(orrery, Math.atan2(at.z - orrery.getZ(), at.x - orrery.getX()), look);
        planet.setTarget(target);
        level.addFreshEntity(planet);
    }
}
