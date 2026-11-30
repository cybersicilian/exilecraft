package com.cybersicilian.exile_tinkers.forge;

import com.cybersicilian.exile.rules.forging.ForgeHeat;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * Item component {@code exile_tinkers:heat}: a piece of metal's temperature at a game time. Nothing ticks; the heat
 * now is worked out from the stamp ({@link ForgeHeat#cooled}). {@code retention} is the smith's heat retention
 * (Smithing's {@code smithing.heat_retention}) when it was last heated, which slows its cooling.
 */
public record Heat(float celsius, long since, float retention) {
    public static final Codec<Heat> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.FLOAT.fieldOf("celsius").forGetter(Heat::celsius),
            Codec.LONG.fieldOf("since").forGetter(Heat::since),
            Codec.FLOAT.optionalFieldOf("retention", 0.0F).forGetter(Heat::retention)
    ).apply(i, Heat::new));
    public static final StreamCodec<ByteBuf, Heat> STREAM = StreamCodec.composite(
            ByteBufCodecs.FLOAT, Heat::celsius,
            ByteBufCodecs.VAR_LONG, Heat::since,
            ByteBufCodecs.FLOAT, Heat::retention,
            Heat::new);

    /** The temperature at {@code gameTime}. */
    public double at(long gameTime) {
        return ForgeHeat.cooled(celsius, Math.max(0, gameTime - since), retention);
    }

    /** A stack's temperature now; the air's when it carries no heat. */
    public static double of(ItemStack stack, long gameTime) {
        Heat heat = stack.get(Forge.HEAT.get());
        return heat == null ? ForgeHeat.AMBIENT : heat.at(gameTime);
    }

    /** How near {@code temp} is to {@code workTemp}, 0 at the air's heat to 1 once hot enough to work: a heat dial. */
    public static double workShare(double temp, double workTemp) {
        double span = workTemp - ForgeHeat.AMBIENT;
        return span <= 0 ? 1.0 : Math.max(0.0, Math.min(1.0, (temp - ForgeHeat.AMBIENT) / span));
    }

    /** Sets a stack's heat, or clears it when the metal has cooled to the touch. */
    public static void set(ItemStack stack, double celsius, long gameTime, double retention) {
        if (celsius < ForgeHeat.COLD) {
            stack.remove(Forge.HEAT.get());
        } else {
            stack.set(Forge.HEAT.get(), new Heat((float) celsius, gameTime, (float) retention));
        }
    }

    /** Drops the heat data of a stack that has cooled, so cold ingots stack again. */
    public static void settle(ItemStack stack, long gameTime) {
        @Nullable Heat heat = stack.get(Forge.HEAT.get());
        if (heat != null && heat.at(gameTime) < ForgeHeat.COLD) {
            stack.remove(Forge.HEAT.get());
        }
    }
}
