package com.cybersicilian.exile_frontier.boss;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;

/**
 * The Ring's two notes (docs/bosses/01-tolling-ring.md § Attacks): the <b>toll</b> hits everyone touching the world,
 * the <b>Hush</b> everyone off it. From 75% health (and through every later phase) the phrase is fixed so it can be
 * learned: Toll, Toll, Hush. The tells differ in every channel at once: a low swell or a high glassy ping, bronze
 * ripples at the feet or Resonance-white ones at the head, bells swinging or turning their mouths out (#2168, #561).
 * An echo (Dissonant) rings the note it echoes. Every note strikes alike: the phases add verbs, not damage.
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

    /** The tell, {@code TELEGRAPH_TICKS} before the note lands: it picks the phrase's next note and shows it. */
    void telegraph(ServerLevel level) {
        told = hushes() && phrase % 3 == 2 ? Note.HUSH : Note.TOLL;
        if (hushes()) phrase++;
        if (told == Note.TOLL) {
            ring.playSound(SoundEvents.BELL_BLOCK, 3.0F, 0.5F);
            level.broadcastEntityEvent(ring, TollingRingEntity.TOLL_EVENT);
            ring.parts().play("toll");
        } else {
            ring.playSound(SoundEvents.BELL_RESONATE, 3.0F, 2.0F);
            ring.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 3.0F, 1.6F);
            level.broadcastEntityEvent(ring, HUSH_EVENT);
        }
        for (Player p : ring.playersInReach()) {
            double y = told == Note.TOLL ? p.getY() + 0.1 : p.getEyeY() + 0.35; // at the feet: jump; at the head: don't
            String fx = told == Note.TOLL ? "mark" : "strike";
            for (int i = 0; i < 16; i++) {
                double a = i * Math.PI / 8.0;
                level.sendParticles(TollingRingEntity.FX.get(fx), p.getX() + Math.cos(a) * 1.5, y,
                        p.getZ() + Math.sin(a) * 1.5, 1, 0, 0, 0, 0);
            }
        }
    }

    /** Strikes {@code note}. Returns true if anyone was in reach and nobody was caught. */
    boolean strike(ServerLevel level, Note note) {
        boolean hush = note == Note.HUSH;
        ring.playSound(hush ? SoundEvents.BELL_RESONATE : SoundEvents.BELL_BLOCK, 5.0F, hush ? 1.8F : 0.8F);
        BossImpact.shake(level, ring.position(), 24.0, hush ? 0.15F : 0.3F, 8);
        boolean anyone = false, caught = false;
        for (Player p : ring.playersInReach()) {
            anyone = true;
            if (grounded(p) == hush) continue;
            caught = true;
            p.hurt(ring.damageSources().mobAttack(ring), DAMAGE);
            level.sendParticles(TollingRingEntity.FX.get("peal"), p.getX(), p.getY() + (hush ? 1.6 : 0.5), p.getZ(), 8,
                    0.5, 0.3, 0.5, 0.05);
        }
        return anyone && !caught;
    }

    /**
     * Touching the world (01-tolling-ring.md § Arena): standing, in a fluid, on a ladder or vine, or riding. The toll
     * catches these and the Hush everyone else.
     */
    static boolean grounded(Player p) {
        return p.onGround() || p.isInLiquid() || p.onClimbable() || p.isPassenger();
    }
}
