package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.BossFinisher.Clips;
import com.cybersicilian.exile_frontier.boss.BossFinisher.Grip;
import com.cybersicilian.exile_frontier.boss.BossFinisher.Rung;
import com.cybersicilian.exile_frontier.boss.BossFinisher.Spec;
import com.cybersicilian.exile_frontier.boss.fx.BossParticles;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Every built boss's finisher ({@code docs/bosses/finishers.md}), by its entity type's path. A boss whose fight lands
 * gets its row here and a {@code finisher().free()} where its verb lands. The clip names are its "action" controller's:
 * the built four have their own ({@code finisher_mark}, {@code _seize}, {@code _kill}, {@code _break}, composed in
 * {@code tools/textures/boss_drafts/boss_finishers.py}, whose IMPACTS match the ticks here; #2056), the rest borrow
 * their fight's clips until they have theirs.
 */
final class BossFinishers {
    private BossFinishers() {
    }

    private static final Map<String, Spec> BY_TYPE = Map.of(
            // Rung Out: it sinks over them and they hang in its hoop under the bells; any bell knocked off lets go.
            "tolling_ring", new Spec("tolling_ring", Rung.EARLY, 3.5, 0.0, Grip.at(0.0, -1.5),
                    new Clips("finisher_mark", "finisher_seize", 20, "finisher_kill", 20, "finisher_break"),
                    IntStream.range(0, 8).mapToObj(TollingRingEntity::bell).toList(),
                    (level, at) -> {
                        level.sendParticles(fx("tolling_ring", "peal"), at.x, at.y + 0.5, at.z, 6, 0.3, 0.3, 0.3, 0.2);
                        level.sendParticles(fx("tolling_ring", "flake"),
                                at.x, at.y + 1.0, at.z, 24, 0.6, 0.8, 0.6, 0.1);
                        sound(level, at, SoundEvents.BELL_BLOCK, 5.0F, 0.4F);
                    }),
            // Cast in Place: the tongs clap shut on them and it pours; a quench or the left tongs broken lets go.
            "foundry_keeper", new Spec("foundry_keeper", Rung.EARLY, 1.6, 2.7,
                    Grip.bone("left_tongs", "finisher_seize", 5, 2.2, 2.0),
                    new Clips("finisher_mark", "finisher_seize", 5, "finisher_kill", 24, "finisher_break"),
                    List.of("left_tongs"),
                    (level, at) -> {
                        level.sendParticles(fx("foundry_keeper", "spatter"), at.x, at.y, at.z, 14, 0.4, 0.6, 0.4, 0.15);
                        level.sendParticles(fx("foundry_keeper", "flare"), at.x, at.y, at.z, 30, 0.4, 0.8, 0.4, 0.02);
                        sound(level, at, SoundEvents.LAVA_EXTINGUISH, 2.0F, 0.6F);
                    }),
            // Hammered: pinned before its roaring chest door, then the maul; choking a flue or the maul broken lets go.
            "slag_regent", new Spec("slag_regent", Rung.MID, 1.8, 2.2, Grip.at(1.7, 1.4),
                    new Clips("finisher_mark", "finisher_seize", 10, "finisher_kill", SlagRegentEntity.SLAM_IMPACT,
                            "finisher_break"),
                    List.of("maul"),
                    (level, at) -> {
                        level.sendParticles(fx("slag_regent", "clinker"), at.x, at.y, at.z, 40, 0.8, 0.4, 0.8, 0.15);
                        sound(level, at, SoundEvents.ANVIL_LAND, 2.0F, 0.5F);
                        sound(level, at, SoundEvents.GENERIC_EXPLODE.value(), 1.2F, 0.7F);
                    }),
            // Apogee: a gust lifts them into the eye over its rings and the storm glass calls the bolt; shatter
            // the glass.
            "gale_orrery", new Spec("gale_orrery", Rung.MID, 4.0, 0.0, Grip.at(0.0, 4.5),
                    new Clips("finisher_mark", "finisher_seize", 3, "finisher_kill",
                            GaleOrreryEntity.STRIKE_TELEGRAPH_TICKS, "finisher_break"),
                    List.of("glass"),
                    (level, at) -> {
                        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
                        if (bolt != null) {
                            bolt.moveTo(at.x, at.y, at.z);
                            bolt.setVisualOnly(true);
                            level.addFreshEntity(bolt);
                        }
                        level.sendParticles(fx("gale_orrery", "static"),
                                at.x, at.y + 1.0, at.z, 30, 0.5, 1.0, 0.5, 0.2);
                        sound(level, at, SoundEvents.LIGHTNING_BOLT_THUNDER, 3.0F, 0.8F);
                    }),
            // Spun Up: her web shot binds them in silk under her and she bites; snapping any of her pegs lets go.
            "splinter_matriarch", new Spec("splinter_matriarch", Rung.EARLY, 3.0, 0.0, Grip.at(1.4, -1.2),
                    new Clips(null, "web_shot", 21, "bite", 6, "stagger"),
                    List.of(),
                    (level, at) -> {
                        level.sendParticles(fx("splinter_matriarch", "silk"),
                                at.x, at.y + 1.0, at.z, 30, 0.4, 0.8, 0.4, 0.05);
                        level.sendParticles(fx("splinter_matriarch", "venom"),
                                at.x, at.y + 1.2, at.z, 16, 0.3, 0.4, 0.3, 0.1);
                        sound(level, at, SoundEvents.WOOL_PLACE, 2.0F, 0.6F); // her silk, then her bite
                        sound(level, at, SoundEvents.AMETHYST_CLUSTER_BREAK, 3.0F, 0.6F);
                    }),
            // Subsume: it gulps them to its middle beside the nucleus; 3% struck there from inside spits them out.
            "ooze_regent", com.cybersicilian.exile_frontier.boss.ooze.OozeFinisher.SPEC,
            // Hoof-Pinned: it rears and grinds them under a forehoof; any push that moves it skids the hoof off.
            "selenarch", com.cybersicilian.exile_frontier.boss.selenarch.SelenarchFinisher.SPEC,
            // Digested: its swallow, faster; breaking a door or a heavy blow cuts them out.
            "gleam_consort", com.cybersicilian.exile_frontier.boss.consort.ConsortFinisher.SPEC,
            // Stopped: time locked on them alone, the pendulum swinging through; striking its wheel frees them.
            "escapement", com.cybersicilian.exile_frontier.boss.escapement.EscapementFinisher.SPEC,
            // Knighted: held up on her sword over the court; unseating any rider drops them.
            "dread_queen", com.cybersicilian.exile_frontier.boss.dreadqueen.DreadQueenFinisher.SPEC);

    /** The late bosses' finishers (Map.of takes ten pairs, and BY_TYPE has them). */
    private static final Map<String, Spec> LATE = Map.of(
            // Held Note: one held note under the heart until they shatter; a beam returned to its bell frees them.
            "prism_choir", com.cybersicilian.exile_frontier.boss.prism.PrismChoirFinisher.SPEC,
            // Drawn In: the Draw pulls them into the awake face; a star carried home during it breaks the draw.
            "hollow_star", com.cybersicilian.exile_frontier.boss.hollowstar.HollowStarFinisher.SPEC,
            // Foreseen, Unison, Last Word: the three Echoes', each freed by its own verb.
            "remembered_fall", com.cybersicilian.exile_frontier.boss.echoes.EchoFinishers.FORESEEN,
            "broken_chord", com.cybersicilian.exile_frontier.boss.echoes.EchoFinishers.UNISON,
            "first_voice", com.cybersicilian.exile_frontier.boss.echoes.EchoFinishers.LAST_WORD,
            // Counted Out: he counts them down and the pods put them back to nothing; stand on their mark to undo it.
            "archon", com.cybersicilian.exile_frontier.boss.archon.ArchonFinisher.SPEC,
            // Fired: coiled in kiln-glass beads and fired white; breaking a coil bead from its back lets go (#3104).
            "crucible_wyrm", com.cybersicilian.exile_frontier.boss.wyrm.WyrmFinisher.SPEC,
            // Earthed: lifted as its lightning rod for the stroke; breaking either claw's forearm drops them (#3105).
            "arc_tyrant", com.cybersicilian.exile_frontier.boss.tyrant.TyrantFinisher.SPEC,
            // Weighed: the heavy pan comes down on them; a blow that swings the beam frees them.
            "anu", com.cybersicilian.exile_frontier.boss.anu.AnuFinisher.SPEC,
            // Entomb: the grave fire drags them under where his staff points; shutting any lid throws them out.
            "dread_lich", com.cybersicilian.exile_frontier.boss.dreadlich.DreadLichFinisher.SPEC);

    /** Past the late ten (Map.of's limit). */
    private static final Map<String, Spec> MORE = Map.of(
            // Taken Under: it pours into the floor dragging them down, stretched; strike any open seam (#2999).
            "sapper_leviathan", com.cybersicilian.exile_frontier.boss.leviathan.LeviathanFinisher.SPEC,
            // Stooped On: it drops onto them and drives its beak down; anyone above its stall line draws it off (#3001).
            "iron_harrier", com.cybersicilian.exile_frontier.boss.harrier.HarrierFinisher.SPEC,
            // Clamshelled: the bucket lifts them and the ball swings into it; a knot with the bucket springs it (#3000).
            "crane_foreman", com.cybersicilian.exile_frontier.boss.foreman.ForemanFinisher.SPEC,
            // Fed to the Worm: the crane's hook lowers them into the jaws; spring the reins (knot two booms) (#2074).
            "concord_engine", com.cybersicilian.exile_frontier.boss.concord.ConcordFinisher.SPEC,
            // Overrun: the head rears and the train pours over them; break any open coupling (#3078).
            "hundredcar", com.cybersicilian.exile_frontier.boss.hundredcar.HundredcarFinisher.SPEC,
            // Curtain Call: lifted on her spike and reaped along her shadow; move the light off them (#2069).
            "vohr_ym_terat", com.cybersicilian.exile_frontier.boss.vohr.VohrFinisher.SPEC,
            // Rolled: it rolls shut round them and grinds; blows on its soft underside spring it open (#3096).
            "mossback_engine", com.cybersicilian.exile_frontier.boss.mossback.MossbackFinisher.SPEC,
            // Heat Ball: the swarm balls them and cooks; a blow on her as she dances its count scatters it (#3093).
            "thrummother", com.cybersicilian.exile_frontier.boss.thrummother.ThrumFinisher.SPEC,
            // Forgotten: a cage of ribs closes and they fade; anyone on their side stepping close breaks it.
            "lich_lord", com.cybersicilian.exile_frontier.boss.lichlord.LichLordFinisher.SPEC);

    static @Nullable Spec of(EntityType<?> type) {
        ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(type);
        if (!ExileFrontier.MOD_ID.equals(id.getNamespace())) return null;
        Spec spec = BY_TYPE.get(id.getPath());
        if (spec == null) spec = LATE.get(id.getPath());
        return spec != null ? spec : MORE.get(id.getPath());
    }

    /** A boss's own particle (boss_particles/<boss>.json), never a vanilla stand-in (#2061). */
    private static SimpleParticleType fx(String boss, String name) {
        return BossParticles.of(boss).get(name);
    }

    private static void sound(ServerLevel level, Vec3 at, SoundEvent sound, float volume, float pitch) {
        level.playSound(null, at.x, at.y, at.z, sound, SoundSource.HOSTILE, volume, pitch);
    }
}
