package com.cybersicilian.exile_core.compat.jade;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.compat.create.LineMeter;
import javax.annotation.Nullable;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.neoforged.fml.ModList;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.StreamServerDataProvider;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.config.IPluginConfig;

@WailaPlugin
public final class LineJade implements IWailaPlugin {
    @Override public void register(IWailaCommonRegistration registration) {
        if (ModList.get().isLoaded("create")) registration.registerBlockDataProvider(Reading.INSTANCE, Block.class);
    }

    @Override public void registerClient(IWailaClientRegistration registration) {
        if (ModList.get().isLoaded("create")) registration.registerBlockComponent(Reading.INSTANCE, Block.class);
    }

    enum Reading implements IBlockComponentProvider, StreamServerDataProvider<BlockAccessor, Component> {
        INSTANCE;
        private static final ResourceLocation UID = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "line_meter");

        @Override public ResourceLocation getUid() { return UID; }
        @Override public StreamCodec<RegistryFriendlyByteBuf, Component> streamCodec() { return ComponentSerialization.STREAM_CODEC; }

        @Override @Nullable public Component streamData(BlockAccessor accessor) {
            return accessor.getPlayer() instanceof ServerPlayer p && accessor.getBlockState().hasBlockEntity()
                    ? LineMeter.reading(p, accessor.getPosition()) : null;
        }

        @Override public void appendTooltip(ITooltip tip, BlockAccessor accessor, IPluginConfig config) {
            decodeFromData(accessor).ifPresent(line -> tip.add(line));
        }
    }
}
