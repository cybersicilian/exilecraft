package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.forms.Forms;
import com.cybersicilian.exile_core.forms.Vampire;
import com.cybersicilian.exile_core.sky.LocalSky;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;

/** Shared by ordinary targeting, stealth witnesses and clients drawing a tracked vampire. */
public final class VampireSight {
    private static final String LAST_STRIKE = "exile_revealed_night";
    public static final int HIDDEN = 4, MIRRORLESS = 8;
    private static final int DIM = 7;
    private static final double STILL = 1.0E-4;

    private VampireSight() {}

    static void struck(ServerPlayer p) {
        if (LocalSky.isNightAt(p.level(), p.blockPosition())) {
            PerkAction.state(p).putLong(LAST_STRIKE, LocalSky.localDayAt(p.level(), p.blockPosition()));
            com.cybersicilian.exile_core.forms.BeastSync.refresh(p);
        }
    }

    static boolean hidden(boolean lord, boolean night, boolean revealed, boolean fade, int light, double motion) {
        return lord && night && !revealed || fade && light <= DIM && motion < STILL;
    }

    public static int look(ServerPlayer p) {
        boolean lord = ExileSkills.has(p, VampirePerks.LORD_OF_NIGHT);
        boolean night = lord && LocalSky.isNightAt(p.level(), p.blockPosition());
        boolean revealed = night && PerkAction.state(p).contains(LAST_STRIKE)
                && PerkAction.state(p).getLong(LAST_STRIKE) == LocalSky.localDayAt(p.level(), p.blockPosition());
        boolean fade = ExileSkills.has(p, "vampire.fade");
        int light = fade ? p.level().getMaxLocalRawBrightness(p.blockPosition()) : 15;
        int bits = ExileSkills.has(p, "vampire.no_reflection") ? MIRRORLESS : 0;
        return hidden(lord, night, revealed, fade, light, p.getKnownMovement().lengthSqr()) ? bits | HIDDEN : bits;
    }

    public static boolean unseen(LivingEntity observer, ServerPlayer p) {
        if (observer == p || !Forms.has(p, Vampire.FORM)) return false;
        int bits = look(p);
        if ((bits & HIDDEN) != 0) return true;
        if (observer instanceof Mob && observer.distanceToSqr(p) > 9 && ExileSkills.has(p, "vampire.shadow_walk")
                && p.level().getMaxLocalRawBrightness(p.blockPosition()) <= DIM) return true;
        return (bits & MIRRORLESS) != 0 && reflective(p.level(), observer.getEyePosition(), p.getEyePosition());
    }

    /** Traverse every intersected cell. A water surface separates an immersed eye from a dry one. */
    public static boolean reflective(Level level, Vec3 from, Vec3 to) {
        if (from.distanceToSqr(to) > 256 * 256) return false;
        return Boolean.TRUE.equals(BlockGetter.traverseBlocks(from, to, level, (world, pos) -> {
            if (!world.hasChunkAt(pos)) return Boolean.FALSE;
            var state = world.getBlockState(pos);
            if (state.is(Tags.Blocks.GLASS_BLOCKS) || state.is(Tags.Blocks.GLASS_PANES)
                    || state.getBlock() instanceof SilveredPane) return Boolean.TRUE;
            if (state.is(net.minecraft.world.level.block.Blocks.WATER) && from.y != to.y) {
                var water = state.getFluidState();
                if (water.isSource() && !world.getFluidState(pos.above()).is(FluidTags.WATER)) {
                    double surface = pos.getY() + water.getOwnHeight();
                    double t = (surface - from.y) / (to.y - from.y);
                    if (t >= 0 && t <= 1 && pos.equals(BlockPos.containing(from.lerp(to, t)))) return Boolean.TRUE;
                }
            }
            return null;
        }, unused -> Boolean.FALSE));
    }
}
