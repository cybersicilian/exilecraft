package com.cybersicilian.exile_core.compat.jade;

import com.cybersicilian.exile.rules.CropBand;
import com.cybersicilian.exile.rules.Irrigation;
import com.cybersicilian.exile.rules.RoomClimate;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.world.CropBands;
import com.cybersicilian.exile_core.world.FieldWater;
import com.cybersicilian.exile_core.world.FiniteWorldTable;
import com.cybersicilian.exile_core.world.RoomClimates;
import java.util.ArrayList;
import java.util.List;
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
 * Field and crop climate lines on the look-at panel (#475, #3309):
 * <ul>
 *   <li>{@link Readout}: a crop on farmland where the outdoor band is dry says whether it is parched (and the share of
 *       its pace it keeps) or watered (and the water each stage drinks).</li>
 *   <li>{@link BandReadout}: any crop with a climate band ({@link CropBands}) shows its band, whether it fits here (or
 *       the growth pace it keeps outside the band), whether it is drought-hardy, and whether watering helps.</li>
 * </ul>
 * Jade alone loads this class, so the pack runs without Jade.
 */
@WailaPlugin
public final class FieldJade implements IWailaPlugin {
    static final ResourceLocation UID = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "field_water");
    static final ResourceLocation BAND_UID = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "crop_band");

    @Override
    public void register(IWailaCommonRegistration registration) {
        registration.registerBlockDataProvider(Readout.INSTANCE, Block.class);
        registration.registerBlockDataProvider(BandReadout.INSTANCE, Block.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(Readout.INSTANCE, Block.class);
        registration.registerBlockComponent(BandReadout.INSTANCE, Block.class);
    }

    /** Parched with the percent of its pace it keeps, or watered with the mB each stage draws. */
    record Reading(boolean parched, int figure) {
        static final StreamCodec<RegistryFriendlyByteBuf, Reading> CODEC = StreamCodec.composite(
                ByteBufCodecs.BOOL, Reading::parched, ByteBufCodecs.VAR_INT, Reading::figure, Reading::new);
    }

    enum Readout implements IBlockComponentProvider, StreamServerDataProvider<BlockAccessor, Reading> {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            decodeFromData(accessor).ifPresent(r -> {
                if (r.parched()) {
                    tooltip.add(Component.translatableWithFallback("exile_core.jade.field.parched",
                            "Parched: grows at %s%%", r.figure()).withStyle(ChatFormatting.GOLD));
                    tooltip.add(Component.translatableWithFallback("exile_core.jade.field.parched.how",
                            "Water within 4 blocks brings it to full pace").withStyle(ChatFormatting.GRAY));
                } else {
                    tooltip.add(Component.translatableWithFallback("exile_core.jade.field.watered",
                            "Watered: each stage drinks %s mB", r.figure()).withStyle(ChatFormatting.AQUA));
                }
            });
        }

        @Override
        @Nullable
        public Reading streamData(BlockAccessor accessor) {
            if (!(accessor.getLevel() instanceof ServerLevel level)) return null;
            Irrigation.Field field = FieldWater.fieldAt(level, accessor.getPosition(), accessor.getBlockState());
            Irrigation.Tuning t = FiniteWorldTable.INSTANCE.irrigation();
            if (field == Irrigation.Field.PARCHED)
                return new Reading(true, (int) Math.round(Irrigation.growth(field, t) * 100));
            if (field == Irrigation.Field.WATERED)
                return new Reading(false, Irrigation.stageDraw(RoomClimates.outdoor(level, accessor.getPosition()), t));
            return null;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, Reading> streamCodec() { return Reading.CODEC; }

        @Override
        public ResourceLocation getUid() { return UID; }

        @Override
        public int getDefaultPriority() { return TooltipPosition.BODY; }
    }

    /**
     * Crop climate band reading synced from the server (#3309). {@code bits} packs warmth mask (0..4), wetness mask
     * (5..7), and flags (8 = inBand, 9 = greenhouse, 10 = droughtHardy, 11 = waterHelps).
     */
    record BandReading(String bandId, int growthPct, int bits) {
        static final int WET_SHIFT = 5, IN_BAND = 1 << 8, GREENHOUSE = 1 << 9, DROUGHT_HARDY = 1 << 10, WATER_HELPS = 1 << 11;

        static final StreamCodec<RegistryFriendlyByteBuf, BandReading> CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, BandReading::bandId,
                ByteBufCodecs.VAR_INT, BandReading::growthPct,
                ByteBufCodecs.VAR_INT, BandReading::bits,
                BandReading::new);

        static BandReading of(CropBands.Readout r) {
            CropBand band = r.band();
            int bits = 0;
            for (RoomClimate.Warmth w : band.warmth()) bits |= 1 << w.ordinal();
            for (RoomClimate.Wetness w : band.wetness()) bits |= 1 << (WET_SHIFT + w.ordinal());
            if (r.inBand()) bits |= IN_BAND;
            if (r.greenhouse()) bits |= GREENHOUSE;
            if (r.droughtHardy()) bits |= DROUGHT_HARDY;
            if (r.waterHelps()) bits |= WATER_HELPS;
            return new BandReading(band.id(), r.growthPct(), bits);
        }

        boolean inBand() { return (bits & IN_BAND) != 0; }
        boolean greenhouse() { return (bits & GREENHOUSE) != 0; }
        boolean droughtHardy() { return (bits & DROUGHT_HARDY) != 0; }
        boolean waterHelps() { return (bits & WATER_HELPS) != 0; }

        Component label() {
            MutableComponent name = Component.translatableWithFallback("exile_core.crop_band." + bandId, bandId);
            List<Component> parts = new ArrayList<>(2);
            List<Component> warm = new ArrayList<>();
            RoomClimate.Warmth[] allWarm = RoomClimate.Warmth.values();
            for (RoomClimate.Warmth w : allWarm) {
                if ((bits & (1 << w.ordinal())) != 0) {
                    warm.add(Component.translatableWithFallback("exile_core.crop_band.warmth." + w.id(), w.id()));
                }
            }
            if (!warm.isEmpty() && warm.size() < allWarm.length) parts.add(joinOr(warm));
            List<Component> wet = new ArrayList<>();
            RoomClimate.Wetness[] allWet = RoomClimate.Wetness.values();
            for (RoomClimate.Wetness w : allWet) {
                if ((bits & (1 << (WET_SHIFT + w.ordinal()))) != 0) {
                    wet.add(Component.translatableWithFallback("exile_core.crop_band.wetness." + w.id(), w.id()));
                }
            }
            if (!wet.isEmpty() && wet.size() < allWet.length) parts.add(joinOr(wet));
            if (parts.isEmpty()) return name;
            MutableComponent detail = Component.empty();
            for (int i = 0; i < parts.size(); i++) {
                if (i > 0) detail.append(", ");
                detail.append(parts.get(i));
            }
            return name.append(" (").append(detail).append(")");
        }

        private static Component joinOr(List<Component> list) {
            MutableComponent out = Component.empty();
            for (int i = 0; i < list.size(); i++) {
                if (i > 0) out.append(i == list.size() - 1 ? " or " : ", ");
                out.append(list.get(i));
            }
            return out;
        }
    }

    enum BandReadout implements IBlockComponentProvider, StreamServerDataProvider<BlockAccessor, BandReading> {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            decodeFromData(accessor).ifPresent(r -> {
                Component label = r.label();
                if (r.greenhouse()) {
                    tooltip.add(Component.translatableWithFallback("exile_core.jade.crop_band.greenhouse",
                            "Climate: %s - in band (greenhouse)", label).withStyle(ChatFormatting.GREEN));
                } else if (r.inBand()) {
                    if (r.droughtHardy()) {
                        tooltip.add(Component.translatableWithFallback("exile_core.jade.crop_band.in_band_drought",
                                "Climate: %s - in band, drought-hardy", label).withStyle(ChatFormatting.GREEN));
                    } else {
                        tooltip.add(Component.translatableWithFallback("exile_core.jade.crop_band.in_band",
                                "Climate: %s - in band", label).withStyle(ChatFormatting.GREEN));
                    }
                } else {
                    if (r.droughtHardy()) {
                        tooltip.add(Component.translatableWithFallback("exile_core.jade.crop_band.out_drought",
                                "Climate: %s - out of band, grows at %s%% (drought-hardy)", label, r.growthPct())
                                .withStyle(ChatFormatting.GOLD));
                    } else {
                        tooltip.add(Component.translatableWithFallback("exile_core.jade.crop_band.out",
                                "Climate: %s - out of band, grows at %s%%", label, r.growthPct())
                                .withStyle(ChatFormatting.GOLD));
                    }
                    if (r.waterHelps()) {
                        tooltip.add(Component.translatableWithFallback("exile_core.jade.crop_band.water_helps",
                                "Water it to read one band wetter").withStyle(ChatFormatting.GRAY));
                    }
                }
            });
        }

        @Override
        @Nullable
        public BandReading streamData(BlockAccessor accessor) {
            if (!(accessor.getLevel() instanceof ServerLevel level)) return null;
            CropBands.Readout readout = CropBands.readout(level, accessor.getPosition(), accessor.getBlockState());
            return readout == null ? null : BandReading.of(readout);
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, BandReading> streamCodec() { return BandReading.CODEC; }

        @Override
        public ResourceLocation getUid() { return BAND_UID; }

        @Override
        public int getDefaultPriority() { return TooltipPosition.BODY; }
    }
}
