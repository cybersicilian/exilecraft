package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_frontier.ExileFrontier;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * The Ring's two notes (docs/bosses/01-tolling-ring.md § Attacks): the <b>toll</b> hits everyone touching the world,
 * the <b>Hush</b> everyone off it. From 75% health (and through every later phase) the phrase is fixed so it can be
 * learned: Toll, Toll, Hush. The tells differ in every channel at once: a low swell or a high glassy ping, bronze
 * ripples at the feet or Resonance-white ones at the head, bells swinging or turning their mouths out (#2168, #561).
 * An echo (Dissonant) rings the note it echoes. Every note strikes alike: the phases add verbs, not damage.
 *
 * <p>Anyone in the fight outside the toll line ({@link TollingRingLine}) when a note lands is caught by the
 * <b>Peal</b> instead, the same hit whether they are on the ground or off it; their tell is the line's own sparks
 * round them as well as the note's (#2592).
 */
final class TollingRingNotes {
    enum Note { TOLL, HUSH }

    /** Entity event: a Hush's tell. */
    static final byte HUSH_EVENT = 74;
    static final float DAMAGE = 6.0F;
    /** The Hush joins the phrase below this share of health. */
    static final float HUSH_FROM = 0.75F;

    private final TollingRingEntity ring;
    /** Notes rung since the Hush joined the phrase. */
    private int phrase;
    private Note told = Note.TOLL;
    /** Notes struck since it was made: its passives shiver the ground once for each (#2717). */
    private int struck;
    /** A peal round the hoop (the phase beat's, the Last Hour's): notes left. */
    private int pealLeft;

    TollingRingNotes(TollingRingEntity ring) {
        this.ring = ring;
    }

    private boolean hushes() {
        return ring.phase() >= 2 || ring.getHealth() <= ring.getMaxHealth() * HUSH_FROM;
    }

    /** The note told and not yet struck (the echo rings it again). */
    Note told() {
        return told;
    }

    /** The Ring's own damage type {@code name} (data/exile_frontier/damage_type), dealt by the Ring. */
    static DamageSource damage(TollingRingEntity ring, String name) {
        ResourceKey<DamageType> key = ResourceKey.create(Registries.DAMAGE_TYPE, ExileFrontier.id(name));
        return new DamageSource(ring.level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)
                .getHolderOrThrow(key), ring);
    }

    /** The Ring's sound {@code exile_frontier:boss.tolling_ring.<name>} (sounds.json; vanilla stand-ins until #2489's art). */
    static SoundEvent sound(String name) {
        return SoundEvent.createVariableRangeEvent(ExileFrontier.id("boss.tolling_ring." + name));
    }

    /** The tell, {@code TELEGRAPH_TICKS} before the note lands: it picks the phrase's next note and shows it. */
    void telegraph(ServerLevel level) {
        Note next = hushes() && phrase % 3 == 2 ? Note.HUSH : Note.TOLL;
        if (hushes()) phrase++;
        tell(level, next);
    }

    /** Shows {@code note}'s tell, the note to strike next (the Last Hour's strokes name theirs). */
    void tell(ServerLevel level, Note note) {
        told = note;
        if (told == Note.TOLL) {
            ring.playSound(SoundEvents.BELL_BLOCK, 3.0F, 0.5F);
            if (!ring.holdsDraw()) { // Hollow holds the draw: the clip waits for the release, on time for the late toll
                level.broadcastEntityEvent(ring, TollingRingEntity.TOLL_EVENT);
                ring.parts().play("toll");
            }
        } else {
            ring.playSound(SoundEvents.BELL_RESONATE, 3.0F, 2.0F);
            ring.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 3.0F, 1.6F);
            level.broadcastEntityEvent(ring, HUSH_EVENT);
        }
        for (Player p : ring.playersInReach()) {
            if (ring.line().outside(p)) circle(level, p, "line", p.getY() + 1.0, 2.0); // past the line: the Peal
            double y = told == Note.TOLL ? p.getY() + 0.1 : p.getEyeY() + 0.35; // at the feet: jump; at the head: don't
            circle(level, p, told == Note.TOLL ? "mark" : "strike", y, 1.5);
        }
    }

    /** A ring of the Ring's particle {@code fx} round {@code p} at height {@code y}. */
    private static void circle(ServerLevel level, Player p, String fx, double y, double radius) {
        for (int i = 0; i < 16; i++) {
            double a = i * Math.PI / 8.0;
            level.sendParticles(TollingRingEntity.FX.get(fx), p.getX() + Math.cos(a) * radius, y,
                    p.getZ() + Math.sin(a) * radius, 1, 0, 0, 0, 0);
        }
    }

    int struck() {
        return struck;
    }

    /** Strikes {@code note} for its usual damage. Returns true if anyone was in reach and nobody was caught. */
    boolean strike(ServerLevel level, Note note) {
        return strike(level, note, 0.0F);
    }

    /**
     * Strikes {@code note}: {@code share} of each caught player's health (the Last Hour's 25%, the Hour's 40%), or
     * {@link #DAMAGE} when 0. Anyone outside the line is caught by the Peal, on the ground or off it. Returns true if
     * anyone was in reach and nobody was caught.
     */
    boolean strike(ServerLevel level, Note note, float share) {
        struck++;
        boolean hush = note == Note.HUSH;
        ring.playSound(hush ? SoundEvents.BELL_RESONATE : SoundEvents.BELL_BLOCK, 5.0F, hush ? 1.8F : 0.8F);
        BossImpact.shake(level, ring.position(), 24.0, hush ? 0.15F : 0.3F, 8);
        boolean anyone = false, caught = false;
        for (Player p : ring.playersInReach()) {
            anyone = true;
            boolean peal = ring.line().outside(p);
            if (!peal && grounded(p) == hush) continue;
            caught = true;
            float amount = share > 0.0F ? p.getMaxHealth() * share : DAMAGE;
            p.hurt(damage(ring, peal ? "peal" : hush ? "hush" : "toll"), amount);
            level.sendParticles(TollingRingEntity.FX.get("peal"), p.getX(), p.getY() + (hush ? 1.6 : 0.5), p.getZ(), 8,
                    0.5, 0.3, 0.5, 0.05);
            if (peal) {
                level.sendParticles(TollingRingEntity.FX.get("line"), p.getX(), p.getY() + 1.0, p.getZ(), 12,
                        0.4, 0.6, 0.4, 0.15);
                level.playSound(null, p.getX(), p.getY(), p.getZ(), sound("peal"), ring.getSoundSource(), 2.0F, 1.0F);
            }
        }
        return anyone && !caught;
    }

    /** Every bell still on the hoop rings out once round it, a note every two ticks, falling in pitch. */
    void pealRound() {
        pealLeft = TollingRingBells.COUNT * 2;
    }

    /** The peal round the hoop, a tick of it. */
    void peal(ServerLevel level) {
        if (pealLeft <= 0) return;
        pealLeft--;
        if (pealLeft % 2 != 0) return;
        int i = TollingRingBells.COUNT - 1 - pealLeft / 2;
        Vec3 at = ring.parts().restAt(TollingRingEntity.bell(i));
        if (at == null || ring.parts().broken(TollingRingEntity.bell(i)) || ring.bellAway(i)) {
            return; // only silence where it hung
        }
        level.sendParticles(TollingRingEntity.FX.get("spark"), at.x, at.y, at.z, 6, 0.2, 0.25, 0.2, 0.12);
        level.sendParticles(TollingRingEntity.FX.get("peal"), at.x, at.y - 0.4, at.z, 1, 0.0, 0.0, 0.0, 0.0);
        ring.playSound(SoundEvents.BELL_BLOCK, 2.5F, 1.4F - i * 0.1F);
    }

    /**
     * Touching the world (01-tolling-ring.md § Arena): standing, in a fluid, on a ladder or vine, or riding. The toll
     * catches these and the Hush everyone else.
     */
    static boolean grounded(Player p) {
        return p.onGround() || p.isInLiquid() || p.onClimbable() || p.isPassenger();
    }
}
