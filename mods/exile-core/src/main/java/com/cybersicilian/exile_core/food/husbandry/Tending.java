package com.cybersicilian.exile_core.food.husbandry;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.data.ActXpTable;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import java.util.Comparator;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;

/**
 * Who tends a livestock machine (#2605, docs/progression/DESIGN-CALLS.md "Husbandry machines and XP"): the nearest
 * player standing within {@link #REACH} blocks of its post as it works. A machine running on its own trains nobody, as
 * every machine (ExileXp: fake players train nothing); a hand at the pens while it runs earns Husbandry for what the
 * round took, at the act's row ({@code exile_core:tend_parlour}, {@code exile_core:tend_abattoir} in
 * {@code exile/act_xp/exile_core.json}), a smaller pay than the same work by hand.
 */
public final class Tending {
    /** How near the post a player must stand to tend the machine. */
    public static final double REACH = 6;
    /** The most a single round pays for, however much it took. */
    public static final int MAX_LEVEL = 8;
    public static final ResourceLocation PARLOUR = act("tend_parlour"), ABATTOIR = act("tend_abattoir");

    private Tending() {}

    private static ResourceLocation act(String path) { return ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, path); }

    /** The tender: the nearest real, living, non-spectator player within {@link #REACH} of the post; null when none. */
    @Nullable
    public static ServerPlayer tender(FormedMachine m, ServerLevel level) {
        Vec3 post = Vec3.atCenterOf(m.controllerPos());
        return level.players().stream()
                .filter(p -> !(p instanceof FakePlayer) && p.isAlive() && !p.isSpectator())
                .filter(p -> p.position().distanceToSqr(post) <= REACH * REACH)
                .min(Comparator.comparingDouble(p -> p.position().distanceToSqr(post)))
                .orElse(null);
    }

    /** Pays the tender, if there is one, for {@code taken} things the round took; returns the XP given. */
    public static long pay(FormedMachine m, ServerLevel level, ResourceLocation act, int taken) {
        if (taken <= 0) return 0;
        ServerPlayer p = tender(m, level);
        return p == null ? 0 : ActXpTable.award(p, act, null, Math.min(taken, MAX_LEVEL));
    }
}
