package com.cybersicilian.exile_core.contamination;

import com.cybersicilian.exile.rules.body.Sickness;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.body.SicknessSources;
import com.mojang.serialization.Codec;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.attachment.AttachmentType;

/**
 * Potassium iodide prophylaxis (#2889; docs/progression/nuclear-science.md): eating an item in {@link #TABLETS}
 * ({@code nuclearscience:iodinetablet}) blocks radioiodine uptake for {@value #DURATION_TICKS} ticks (5 real minutes),
 * cutting incoming {@link Sickness#RADIATION_SICKNESS} exposure gain in {@link SicknessSources#expose} to
 * {@value #DOSE_FACTOR}x. The cure brew treats after a dose; the tablet guards before one.
 */
public final class IodineGuard {
    /** Items that grant potassium iodide uptake blocking when eaten ({@code #exile_core:iodine_tablets}). */
    public static final TagKey<Item> TABLETS = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "iodine_tablets"));

    /**
     * Duration of uptake blocking in ticks (5 minutes): the same as the Radiation Resistance effect the tablet itself
     * shows (Voltaic's {@code ItemIodineTablet}, 6,000 ticks), so the timer on screen tells the truth.
     */
    public static final long DURATION_TICKS = 6_000L;

    /** Exposure gain multiplier while potassium iodide holds (65% reduction). */
    public static final double DOSE_FACTOR = 0.35;

    /** Game tick until which the player's thyroid is saturated with stable iodine. */
    public static final Supplier<AttachmentType<Long>> UNTIL = GrazeDose.TYPES.register("iodine_until",
            () -> AttachmentType.builder(() -> 0L).serialize(Codec.LONG).build());

    private IodineGuard() {}

    /** Registers the radiation-dose damper on {@link SicknessSources}. */
    static void init() {
        SicknessSources.damping(Sickness.RADIATION_SICKNESS, IodineGuard::doseFactor);
    }

    /** Starts or refreshes potassium iodide protection on {@code player}. */
    public static void take(ServerPlayer player) {
        long until = player.serverLevel().getGameTime() + DURATION_TICKS;
        player.setData(UNTIL, until);
        player.serverLevel().playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME,
                SoundSource.PLAYERS, 0.5f, 1.4f);
    }

    /** Clears protection (tests). */
    public static void clear(ServerPlayer player) {
        player.setData(UNTIL, 0L);
    }

    /** Whether potassium iodide protection currently holds on {@code player}. */
    public static boolean active(ServerPlayer player) {
        return player.hasData(UNTIL) && player.getData(UNTIL) > player.serverLevel().getGameTime();
    }

    /** Incoming radiation exposure multiplier for {@code player}. */
    public static double doseFactor(ServerPlayer player) {
        return active(player) ? DOSE_FACTOR : 1.0;
    }
}
