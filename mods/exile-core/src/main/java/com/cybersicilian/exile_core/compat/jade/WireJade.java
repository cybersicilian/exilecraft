package com.cybersicilian.exile_core.compat.jade;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.wiring.TestLamp;
import com.cybersicilian.exile_core.wiring.WireBundleBlock;
import com.cybersicilian.exile_core.wiring.WireBundleBlockEntity;
import com.cybersicilian.exile_core.wiring.WireGeometry;
import com.cybersicilian.exile_core.wiring.WireReveal;
import java.util.Locale;
import net.minecraft.world.phys.Vec3;
import javax.annotation.Nullable;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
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
public final class WireJade implements IWailaPlugin {
    @Override public void register(IWailaCommonRegistration registration) {
        registration.registerBlockDataProvider(Reading.INSTANCE, WireBundleBlock.class);
    }

    @Override public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(Reading.INSTANCE, WireBundleBlock.class);
    }

    enum Reading implements IBlockComponentProvider, StreamServerDataProvider<BlockAccessor, Component> {
        INSTANCE;
        private static final ResourceLocation UID = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "wire_meter");

        @Override public ResourceLocation getUid() { return UID; }
        @Override public StreamCodec<RegistryFriendlyByteBuf, Component> streamCodec() { return ComponentSerialization.STREAM_CODEC; }

        @Override @Nullable public Component streamData(BlockAccessor accessor) {
            if (!(accessor.getPlayer() instanceof ServerPlayer player)
                    || !(accessor.getBlockEntity() instanceof WireBundleBlockEntity wire)
                    || wire.isSignal() || accessor.getHitResult() == null) return null;
            var look = wire.look();
            if (look.hasFacade() && !WireReveal.reveals(player)) return null;
            var pos = accessor.getPosition();
            var px = accessor.getHitResult().getLocation().subtract(Vec3.atLowerCornerOf(pos)).scale(16);
            var part = WireGeometry.aimed(look, px);
            if (part == null) return null;
            var reading = TestLamp.read(player.serverLevel(), pos, part.colour());
            String id = part.colour().id();
            String colour = Character.toUpperCase(id.charAt(0)) + id.substring(1);
            String flow = String.format(Locale.ROOT, "%s Network  %,d FE/t", colour, reading.flow());
            String charge = reading.capacity() > 0
                    ? String.format(Locale.ROOT, "  ·  Sources  %,d / %,d FE", reading.stored(), reading.capacity()) : "";
            return Component.literal(flow + charge + (reading.cut() ? "  ·  Input Cut" : ""));
        }

        @Override public void appendTooltip(ITooltip tip, BlockAccessor accessor, IPluginConfig config) {
            decodeFromData(accessor).ifPresent(line -> tip.add(line));
        }
    }
}
