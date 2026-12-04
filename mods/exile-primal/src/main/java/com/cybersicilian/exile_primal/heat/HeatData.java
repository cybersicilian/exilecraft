package com.cybersicilian.exile_primal.heat;

import com.cybersicilian.exile_primal.PrimalRegistry;
import com.cybersicilian.primal.rules.Heat;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * An item's heat: the temperature it had at a game tick. It cools from there by itself ({@link Heat#cooled}), so a
 * hot ingot in a chest needs no ticking and stacks of cold items never carry it. Any item can be hot; Primal heats
 * metal stock, workpieces and finished parts.
 */
public record HeatData(float temperature, long at) {
    public static final Codec<HeatData> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.FLOAT.fieldOf("temperature").forGetter(HeatData::temperature),
            Codec.LONG.fieldOf("at").forGetter(HeatData::at)
    ).apply(i, HeatData::new));
    public static final StreamCodec<ByteBuf, HeatData> STREAM = StreamCodec.composite(
            ByteBufCodecs.FLOAT, HeatData::temperature, ByteBufCodecs.VAR_LONG, HeatData::at, HeatData::new);

    /** The temperature now. */
    public double now(long gameTime) {
        return Heat.cooled(temperature, gameTime - at);
    }

    // ---- on stacks ----------------------------------------------------------------------------------------------

    /** The stack's temperature now (the air's when it carries no heat). */
    public static double of(ItemStack stack, @Nullable Level level) {
        HeatData h = stack.get(PrimalRegistry.HEAT.get());
        if (h == null || level == null) {
            return Heat.AMBIENT;
        }
        return h.now(level.getGameTime());
    }

    /** Sets the stack's temperature as of now; below {@link Heat#COLD} the heat data comes off. */
    public static void set(ItemStack stack, double temperature, Level level) {
        if (temperature < Heat.COLD) {
            stack.remove(PrimalRegistry.HEAT.get());
        } else {
            stack.set(PrimalRegistry.HEAT.get(), new HeatData((float) temperature, level.getGameTime()));
        }
    }

    /** Takes the heat data off a stack that has gone cold, so it stacks with cold ones again. True when it did. */
    public static boolean settle(ItemStack stack, Level level) {
        HeatData h = stack.get(PrimalRegistry.HEAT.get());
        if (h != null && h.now(level.getGameTime()) < Heat.COLD) {
            stack.remove(PrimalRegistry.HEAT.get());
            return true;
        }
        return false;
    }

    public static boolean hot(ItemStack stack, Level level, double above) {
        return of(stack, level) >= above;
    }
}
