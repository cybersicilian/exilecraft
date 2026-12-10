package com.cybersicilian.exile_core.compat.jade;

import com.cybersicilian.exile.rules.Irrigation;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.world.FieldWater;
import com.cybersicilian.exile_core.world.FiniteWorldTable;
import com.cybersicilian.exile_core.world.RoomClimates;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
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
 * A dry place's field on the look-at panel (#475): looking at a crop on farmland where the outdoor band is dry says
 * whether it is parched (and the share of its pace it keeps) or watered (and the water each stage drinks). Crops in
 * moderate and wet places, and dry-band crops, show nothing. The rule is {@link Irrigation}, read by
 * {@link FieldWater#fieldAt}; the figures are the server's. Jade alone loads this class, so the pack runs without Jade.
 */
@WailaPlugin
public final class FieldJade implements IWailaPlugin {
    static final ResourceLocation UID = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "field_water");

    @Override
    public void register(IWailaCommonRegistration registration) {
        registration.registerBlockDataProvider(Readout.INSTANCE, Block.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(Readout.INSTANCE, Block.class);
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
}
