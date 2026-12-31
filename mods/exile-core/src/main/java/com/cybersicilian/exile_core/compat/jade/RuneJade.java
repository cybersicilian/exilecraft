package com.cybersicilian.exile_core.compat.jade;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.compat.ars.runes.RuneBlock;
import com.cybersicilian.exile_core.compat.ars.runes.RuneEntity;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import snownee.jade.api.*;
import snownee.jade.api.config.IPluginConfig;

/** Send just the authorized lines, never the parchment or its owner identifier. */
@WailaPlugin("ars_nouveau")
public final class RuneJade implements IWailaPlugin {
    @Override public void register(IWailaCommonRegistration registration) {
        registration.registerBlockDataProvider(Lines.INSTANCE,RuneBlock.class);
    }
    @Override public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(Lines.INSTANCE,RuneBlock.class);
    }

    enum Lines implements IBlockComponentProvider, StreamServerDataProvider<BlockAccessor,List<Component>> {
        INSTANCE;
        private static final ResourceLocation ID=ResourceLocation.fromNamespaceAndPath(ExileCore.MODID,"rune");
        private static final StreamCodec<RegistryFriendlyByteBuf,List<Component>> CODEC=
                ComponentSerialization.STREAM_CODEC.apply(ByteBufCodecs.list(18));

        @Override public void appendTooltip(ITooltip tooltip,BlockAccessor accessor,IPluginConfig config) {
            decodeFromData(accessor).ifPresent(lines->lines.forEach(line->tooltip.add(line)));
        }
        @Override @Nullable public List<Component> streamData(BlockAccessor accessor) {
            if(!(accessor.getPlayer() instanceof ServerPlayer p)
                    || !(accessor.getBlockEntity() instanceof RuneEntity rune))return null;
            var lines=rune.inspection(p);
            return lines.isEmpty()?null:lines;
        }
        @Override public StreamCodec<RegistryFriendlyByteBuf,List<Component>> streamCodec() {return CODEC;}
        @Override public ResourceLocation getUid() {return ID;}
        @Override public int getDefaultPriority() {return TooltipPosition.BODY;}
    }
}
