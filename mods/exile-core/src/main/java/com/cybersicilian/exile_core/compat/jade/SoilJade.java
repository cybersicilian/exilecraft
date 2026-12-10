package com.cybersicilian.exile_core.compat.jade;

import com.cybersicilian.exile.rules.SoilNutrients;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.soil.SoilFertility;
import com.cybersicilian.exile_core.soil.SoilTable;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.StreamServerDataProvider;
import snownee.jade.api.TooltipPosition;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.config.IPluginConfig;

/**
 * A soil's readout on the look-at panel (#2633): looking at any soil the {@link SoilTable} names (farmland, Immersive
 * Weathering's farmlands, Dynamic Trees' rooty soil) shows what it holds now, each of N, P and K as a share of full,
 * green at or above the soil's comfort level, gold below it (growth slows), red when spent (growth stops); its pH
 * (#979) and, when lime or acid rain has moved it, the soil's own; then the share of its own base it grows at full pace
 * above, and how it drains an amendment's surplus. The figures are the
 * server's, recovered to today. Jade alone loads this class, so the pack runs without Jade.
 */
@WailaPlugin
public final class SoilJade implements IWailaPlugin {
    static final ResourceLocation UID = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "soil");

    @Override
    public void register(IWailaCommonRegistration registration) {
        registration.registerBlockDataProvider(Readout.INSTANCE, Block.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(Readout.INSTANCE, Block.class);
    }

    /** The soil's pH now and its own (#979). */
    record Ph(double now, double own) {
        static final StreamCodec<RegistryFriendlyByteBuf, Ph> CODEC = StreamCodec.composite(
                ByteBufCodecs.DOUBLE, Ph::now, ByteBufCodecs.DOUBLE, Ph::own, Ph::new);
    }

    /** What the soil holds now, the comfort level it grows at full pace above, its comfort share, drainage and pH. */
    record Reading(SoilNutrients now, SoilNutrients comfortLevel, double comfort, double drainage, Ph ph) {
        static final StreamCodec<RegistryFriendlyByteBuf, SoilNutrients> NPK = StreamCodec.composite(
                ByteBufCodecs.DOUBLE, SoilNutrients::nitrogen, ByteBufCodecs.DOUBLE, SoilNutrients::phosphorus,
                ByteBufCodecs.DOUBLE, SoilNutrients::potassium, SoilNutrients::new);
        static final StreamCodec<RegistryFriendlyByteBuf, Reading> CODEC = StreamCodec.composite(
                NPK, Reading::now, NPK, Reading::comfortLevel, ByteBufCodecs.DOUBLE, Reading::comfort,
                ByteBufCodecs.DOUBLE, Reading::drainage, Ph.CODEC, Reading::ph, Reading::new);
    }

    enum Readout implements IBlockComponentProvider, StreamServerDataProvider<BlockAccessor, Reading> {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            decodeFromData(accessor).ifPresent(r -> {
                MutableComponent npk = Component.empty()
                        .append(nutrient("n", "N", r.now().nitrogen(), r.comfortLevel().nitrogen())).append("  ")
                        .append(nutrient("p", "P", r.now().phosphorus(), r.comfortLevel().phosphorus())).append("  ")
                        .append(nutrient("k", "K", r.now().potassium(), r.comfortLevel().potassium()));
                tooltip.add(npk);
                tooltip.add(ph(r.ph()));
                tooltip.add(Component.translatableWithFallback("exile_core.jade.soil.comfort", "Full pace above %s%% of its own",
                        Math.round(r.comfort() * 100)).withStyle(ChatFormatting.GRAY));
                tooltip.add(drainage(r.drainage()).withStyle(ChatFormatting.GRAY));
            });
        }

        /** "N 42", toned against the comfort level. */
        private static Component nutrient(String key, String fallback, double have, double comfort) {
            ChatFormatting tone = have <= 0.0005 ? ChatFormatting.RED : have + 0.0005 < comfort ? ChatFormatting.GOLD : ChatFormatting.GREEN;
            return Component.translatableWithFallback("exile_core.jade.soil." + key, fallback + " %s", Math.round(have * 100)).withStyle(tone);
        }

        /**
         * "pH 6.5", or "pH 6.9 (own 6.5)" when lime has moved it, or "pH 5.2, soured (own 6.5)" when acid rain has
         * lowered it a quarter or more (#978): green from 6 (every crop at full pace on the default table), gold from 5
         * (the fussier crops slow), red below (most crops slow hard).
         */
        private static Component ph(Ph ph) {
            ChatFormatting tone = ph.now() >= 6 ? ChatFormatting.GREEN : ph.now() >= 5 ? ChatFormatting.GOLD : ChatFormatting.RED;
            String now = String.format(Locale.ROOT, "%.1f", ph.now());
            if (Math.abs(ph.now() - ph.own()) < 0.05) {
                return Component.translatableWithFallback("exile_core.jade.soil.ph", "pH %s", now).withStyle(tone);
            }
            String own = String.format(Locale.ROOT, "%.1f", ph.own());
            if (ph.now() <= ph.own() - 0.25) {
                return Component.translatableWithFallback("exile_core.jade.soil.ph_soured", "pH %s, soured (own %s)", now, own).withStyle(tone);
            }
            return Component.translatableWithFallback("exile_core.jade.soil.ph_moved", "pH %s (own %s)", now, own).withStyle(tone);
        }

        /** How the soil drains a surplus: fast (sand), as most do, or slowly (clay), with its figure. */
        private static MutableComponent drainage(double d) {
            String figure = d == Math.rint(d) ? String.valueOf((long) d) : String.valueOf(d);
            String kind = d > 1.05 ? "fast" : d < 0.95 ? "slow" : "even";
            String fallback = switch (kind) {
                case "fast" -> "Drains amendments fast (x%s)";
                case "slow" -> "Holds amendments (drains x%s)";
                default -> "Drains amendments at an even pace (x%s)";
            };
            return Component.translatableWithFallback("exile_core.jade.soil.drains_" + kind, fallback, figure);
        }

        @Override
        @Nullable
        public Reading streamData(BlockAccessor accessor) {
            if (!(accessor.getLevel() instanceof ServerLevel level)) return null;
            return SoilTable.INSTANCE.soil(accessor.getBlockState())
                    .map(soil -> new Reading(SoilFertility.nutrients(level, accessor.getPosition(), soil), soil.comfortLevel(),
                            soil.comfort(), soil.drainage(), new Ph(SoilFertility.ph(level, accessor.getPosition(), soil), soil.ph())))
                    .orElse(null);
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, Reading> streamCodec() { return Reading.CODEC; }

        @Override
        public ResourceLocation getUid() { return UID; }

        @Override
        public int getDefaultPriority() { return TooltipPosition.BODY; }
    }
}
