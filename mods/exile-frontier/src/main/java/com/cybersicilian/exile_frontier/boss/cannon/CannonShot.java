package com.cybersicilian.exile_frontier.boss.cannon;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.hints.ExileHints;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;

/**
 * The Stellar Cannon's shot (#1962). The frame fires when it stands on the crown, holds the Starlit Lens, and the four
 * chargers within {@link CannonChargers#REACH} blocks hold the four different Reach keys. The keys stay in the
 * chargers, so the gun can fire again once the night the last shot opened has passed (the Hollow Star's repeat table,
 * docs/bosses/20-hollow-star.md § After the first kill).
 *
 * <p>Firing sets the world flag {@value #FLAG}, fires the hint trigger {@value #HINT} for everyone at the Cannon, and
 * posts {@link StellarCannonFiredEvent}, which is where the rift and the score hang. The first time anyone there sees
 * it, S4 plays ({@link CannonScene}, #3251) and the beam goes up at the scene's shot; otherwise it goes up at once.
 */
public final class CannonShot {
    /** The world flag ({@link FoundryData}) a fired Cannon sets; #1961's acolytes read it. */
    public static final String FLAG = "cannon_fired";
    /** The hint trigger the leads and the Act 10 node listen for (docs/leads-plot.md). */
    public static final String HINT = "exile_frontier:cannon_fired";
    /** Everyone this close to the muzzle is at the Cannon: they see the shot and earn it. */
    public static final int AUDIENCE = 160;
    /** The rift stays open for one night; the gun cools for a full day. */
    public static final long COOLING = 24000L;
    /** The cradles stand on the cap, seven above the crown; the walking level is one above the crown. */
    static final int CRADLE_ABOVE_DECK = 6;

    /** What still stops the gun; empty when it can fire. */
    public enum Missing {
        CROWN, LENS, KEYS, COOLING
    }

    private CannonShot() {
    }

    /** The rule, apart from the world: the first thing missing, if any. */
    public static Optional<Missing> missing(boolean onCrown, boolean lens, Set<CannonKey> keys, long now, long lastFired) {
        if (!onCrown) return Optional.of(Missing.CROWN);
        if (!lens) return Optional.of(Missing.LENS);
        if (keys.size() < CannonKey.values().length) return Optional.of(Missing.KEYS);
        if (lastFired != Long.MIN_VALUE && now - lastFired < COOLING) return Optional.of(Missing.COOLING);
        return Optional.empty();
    }

    /** A player asks the frame to fire. True when it fired; otherwise they cue what is missing. */
    public static boolean tryFire(ServerLevel level, BlockPos frame, boolean lens, ServerPlayer player) {
        CannonData data = CannonData.get(level.getServer());
        Map<BlockPos, CannonKey> loaded = data.loadedNear(frame, CannonChargers.REACH);
        Optional<Missing> m = missing(CannonChargers.inCannon(level, frame), lens, CannonData.keys(loaded),
                level.getGameTime(), data.lastFired());
        if (m.isPresent()) {
            switch (m.get()) {
                case CROWN -> Cue.no(player, frame, Why.PLACE);
                case LENS -> BuiltInRegistries.ITEM.getOptional(CannonRegistry.STARLIT_LENS)
                        .ifPresentOrElse(l -> Cue.want(player, frame, l), () -> Cue.no(player, frame, Why.MISSING));
                case KEYS -> Cue.want(player, frame, Arrays.stream(CannonKey.values()).map(CannonChargers::keyStack).toArray(ItemStack[]::new));
                case COOLING -> Cue.no(player, frame, Why.TIME);
            }
            return false;
        }
        fire(level, muzzle(loaded.keySet(), frame), player);
        return true;
    }

    /** The bore's centre at the crown's walking height: the middle of the loaded cradles, six below them. */
    static BlockPos muzzle(Set<BlockPos> cradles, BlockPos fallback) {
        if (cradles.isEmpty()) return fallback;
        long x = 0, z = 0;
        int y = Integer.MAX_VALUE;
        for (BlockPos p : cradles) {
            x += p.getX();
            z += p.getZ();
            y = Math.min(y, p.getY());
        }
        return new BlockPos((int) Math.round((double) x / cradles.size()), y - CRADLE_ABOVE_DECK,
                (int) Math.round((double) z / cradles.size()));
    }

    /**
     * Fires: flag, record, hints, the S4 scene (or, when nobody is shown it, the beam at once), then the event.
     * Public so a stage function or test can fire it.
     */
    public static void fire(ServerLevel level, BlockPos muzzle, ServerPlayer firer) {
        FoundryData flags = FoundryData.get(level.getServer());
        boolean first = !flags.hasFlag(FLAG);
        flags.setFlag(FLAG);
        CannonData.get(level.getServer()).fired(level.getGameTime());

        List<ServerPlayer> audience = level.getPlayers(p -> p.blockPosition().closerThan(muzzle, AUDIENCE));
        if (!audience.contains(firer)) {
            audience = new java.util.ArrayList<>(audience);
            audience.add(firer);
        }
        for (ServerPlayer p : audience) {
            ExileHints.fire(p, HINT, "stellar_cannon");
        }
        // S4 lights the chargers and the bore first and fires the beam at its own shot; with no scene to wait for
        // (none on file, or everyone here has seen it) the beam goes up now.
        if (!CannonScene.play(level, muzzle, firer, audience)) {
            blast(level, muzzle);
        }
        Cue.done(level, muzzle);
        NeoForge.EVENT_BUS.post(new StellarCannonFiredEvent(level, muzzle, firer, first, audience));
    }

    /** The shot itself, seen and heard: the blast at the muzzle and the beam up the polar axis. */
    static void blast(ServerLevel level, BlockPos muzzle) {
        level.playSound(null, muzzle, SoundEvents.WARDEN_SONIC_BOOM, SoundSource.BLOCKS, 8.0F, 0.5F);
        level.playSound(null, muzzle, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 8.0F, 0.6F);
        level.playSound(null, muzzle, SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 8.0F, 0.5F);
        for (int dy = 0; dy < 256; dy += 2) {
            level.sendParticles(ParticleTypes.END_ROD, muzzle.getX() + 0.5, muzzle.getY() + dy, muzzle.getZ() + 0.5,
                    6, 1.5, 1.0, 1.5, 0.02);
        }
        level.sendParticles(ParticleTypes.FLASH, muzzle.getX() + 0.5, muzzle.getY() + 2, muzzle.getZ() + 0.5, 4, 2, 2, 2, 0);
    }
}
