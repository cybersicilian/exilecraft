package com.cybersicilian.exile_core.compat.jade;

import com.cybersicilian.exile.rules.WaterCapture;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.world.capture.CaptureBlock;
import com.cybersicilian.exile_core.world.capture.CaptureBlockEntity;
import com.cybersicilian.exile_core.world.capture.CaptureKind;
import com.cybersicilian.exile_core.world.capture.Catch;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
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
 * A water-capture block on the look-at panel (#475): what it holds, the rate this place gives it, and for a well the
 * water table under it. Figures are the server's ({@link Catch}); Jade alone loads this class.
 */
@WailaPlugin
public final class CaptureJade implements IWailaPlugin {
    static final ResourceLocation UID = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "water_capture");

    @Override
    public void register(IWailaCommonRegistration registration) {
        registration.registerBlockDataProvider(Readout.INSTANCE, CaptureBlockEntity.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(Readout.INSTANCE, CaptureBlock.class);
    }

    /** The kind's ordinal, mB held, the rate and the water table in percent (-1 when the block has none). */
    record Reading(int kind, int stored, int rate, int table) {
        static final StreamCodec<RegistryFriendlyByteBuf, Reading> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Reading::kind, ByteBufCodecs.VAR_INT, Reading::stored,
                ByteBufCodecs.VAR_INT, Reading::rate, ByteBufCodecs.VAR_INT, Reading::table, Reading::new);
    }

    enum Readout implements IBlockComponentProvider, StreamServerDataProvider<BlockAccessor, Reading> {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            decodeFromData(accessor).ifPresent(r -> {
                tooltip.add(Component.translatableWithFallback("exile_core.water.holds", "%s of %s mB. ", r.stored(),
                        WaterCapture.TANK_MB).withStyle(ChatFormatting.AQUA));
                tooltip.add(Catch.rateLine(CaptureKind.values()[r.kind()], r.rate()).copy().withStyle(ChatFormatting.GRAY));
                if (r.table() >= 0)
                    tooltip.add(Component.translatableWithFallback("exile_core.water.table", " (water table %s%%)", r.table())
                            .withStyle(ChatFormatting.GRAY));
            });
        }

        @Override
        @Nullable
        public Reading streamData(BlockAccessor accessor) {
            if (!(accessor.getLevel() instanceof ServerLevel level) || !(accessor.getBlockEntity() instanceof CaptureBlockEntity be)) return null;
            CaptureKind kind = be.kind();
            int table = kind == CaptureKind.WELL ? (int) Math.round(WaterCapture.tableLevel(be.aquiferMb(level)) * 100) : -1;
            return new Reading(kind.ordinal(), be.stored(), Catch.rate(kind, level, accessor.getPosition()), table);
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, Reading> streamCodec() { return Reading.CODEC; }

        @Override
        public ResourceLocation getUid() { return UID; }

        @Override
        public int getDefaultPriority() { return TooltipPosition.BODY; }
    }
}
