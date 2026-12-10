package com.cybersicilian.exile_core.compat.ars;

import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.api.PollutionAccess;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.hollingsworth.arsnouveau.api.registry.RitualRegistry;
import com.hollingsworth.arsnouveau.api.ritual.AbstractRitual;
import com.hollingsworth.arsnouveau.api.util.SourceUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * The Ritual of Cleansing (docs/progression/magic-industry.md, seam 3; #558, #2989): Ars' ritual brazier, the pack's one
 * ritual system, burns Resonance from the Source jars within {@value #JAR_REACH} blocks and takes air pollution out of
 * its own chunk ({@link PollutionAccess#addAir}, negative), {@value #AIR_PER_R} air per R burned. Every
 * {@value #PULSE_TICKS} ticks it burns up to {@value #BURN} R, no more than the chunk's air still needs. It ends when the
 * chunk is clean or the jars can't pay; air drifting in from the neighbours keeps it burning until then. Started over
 * clean air, it refuses with the "done" mark. Ars registers its tablet ({@code exile_core:ritual_cleansing}) from
 * {@link RitualRegistry}, so {@link #init()} runs in the mod constructor, before item registration.
 */
public final class CleansingRitual extends AbstractRitual {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("exile_core", "ritual_cleansing");
    /** Air taken out per R burned: a heavy chunk (about 430 air) costs about 860 R, under a tenth of a full jar. */
    public static final double AIR_PER_R = 0.5;
    /** The most R one pulse burns: 240 R a minute, about 120 air, against a kiln's 2 a minute. */
    public static final int BURN = 20;
    public static final int PULSE_TICKS = 100;
    /** How far the brazier reaches for jars, as Ars' own Source-drawing rituals do. */
    public static final int JAR_REACH = 6;
    /** Below this the chunk counts as clean. */
    static final double CLEAN = 1.0;

    public static void init() {
        RitualRegistry.registerRitual(new CleansingRitual());
    }

    @Override
    public ResourceLocation getRegistryName() { return ID; }

    @Override
    public String getLangName() { return "Cleansing"; }

    @Override
    public String getLangDescription() {
        return "Burns Resonance from the jars near the brazier to clear the air of its chunk, until the air is clean or the jars run dry.";
    }

    @Override
    public boolean canStart(@Nullable Player player) {
        Level level = getWorld();
        BlockPos at = getPos();
        if (level == null || at == null || level.isClientSide()) return true;
        if (air(level, at) >= CLEAN) return true;
        if (player instanceof ServerPlayer sp) Cue.no(sp, at, Why.DONE);   // the air here is already clean
        return false;
    }

    @Override
    protected void tick() {
        if (!(getWorld() instanceof ServerLevel level) || getPos() == null || isDone()) return;
        if (level.getGameTime() % PULSE_TICKS != 0) return;
        BlockPos at = getPos();
        int burned = pulse(level, at);
        if (burned <= 0) setFinished();
    }

    /**
     * One pulse at the brazier at {@code at}: burns what the chunk still needs, up to {@link #BURN}, from the jars in
     * reach, and clears that much air. Returns the R burned: 0 when the air is clean or the jars couldn't pay.
     */
    public static int pulse(ServerLevel level, BlockPos at) {
        double air = air(level, at);
        if (air < CLEAN) return 0;
        int want = (int) Math.min(BURN, Math.ceil(air / AIR_PER_R));
        if (SourceUtil.takeSourceMultipleWithParticles(at, level, JAR_REACH, want) == null) return 0;
        ExileServices.pollution().addAir(level, at, -want * AIR_PER_R);
        return want;
    }

    private static double air(Level level, BlockPos at) {
        return ExileServices.pollution().airAt(level, at);
    }
}
