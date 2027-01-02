package com.cybersicilian.exile_core.multiblock.panel;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels.Show;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/** Opt-in extension to the last v5 band, so quantities and actual identities change atomically.
 * A peer lacking this channel continues to receive the v5 field layouts without resource details. */
record ResourceFrame(int session, Show view) implements CustomPacketPayload {
    static final Type<ResourceFrame> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID,"panel_contents"));
    static final StreamCodec<RegistryFriendlyByteBuf,ResourceFrame> CODEC=StreamCodec.composite(
            ByteBufCodecs.VAR_INT,ResourceFrame::session,Show.CODEC,ResourceFrame::view,ResourceFrame::new);
    private static final int MARKER=0x435201,MAX_BYTES=96*1024,MAX_ONE=8192;

    @Override public Type<ResourceFrame> type() { return TYPE; }

    static void register(PayloadRegistrar registration) {
        registration.optional().playToClient(TYPE,CODEC,(frame,ctx)->ctx.enqueueWork(()->{
            var access=ctx.player().registryAccess();
            if (frame.session==0) MachinePanels.accept(frame.view,access);
            else PlateSight.accept(new PlateSight.Frame(frame.session,frame.view),access);
        }));
    }

    static void write(RegistryFriendlyByteBuf b,List<PanelResource> contents) {
        if (contents.isEmpty()) return;
        int start=b.writerIndex();
        b.writeMedium(MARKER);
        int size=b.writerIndex(),count=0;
        b.writeByte(0);
        for (var resource:contents) {
            int at=b.writerIndex();
            b.writeUtf(resource.key(),64);
            b.writeEnum(resource.kind());
            b.writeVarInt(resource.port()+1);
            b.writeVarInt(resource.slot());
            b.writeVarInt(resource.amount());
            b.writeVarInt(resource.capacity());
            switch (resource.kind()) {
                case ENERGY -> b.writeResourceLocation(resource.energy());
                case FLUID -> FluidStack.OPTIONAL_STREAM_CODEC.encode(b,resource.fluid());
                case ITEM -> ItemStack.OPTIONAL_STREAM_CODEC.encode(b,resource.item());
            }
            // A very large component must not hide later channels or disconnect a viewer.
            if (b.writerIndex()-at>MAX_ONE || b.writerIndex()-start>MAX_BYTES) b.writerIndex(at);
            else count++;
        }
        b.setByte(size,count);
    }

    static List<PanelResource> read(RegistryFriendlyByteBuf b) {
        if (!b.isReadable()) return List.of();
        if (b.readableBytes()>MAX_BYTES || b.readUnsignedMedium()!=MARKER)
            throw new IllegalArgumentException("Invalid channel band");
        int count=b.readUnsignedByte();
        if (count>PanelResource.MAX) throw new IllegalArgumentException("Too many channels");
        var contents=new ArrayList<PanelResource>(count);
        for (int i=0;i<count;i++) {
            int start=b.readerIndex();
            String key=b.readUtf(64);
            var kind=b.readEnum(PanelResource.Kind.class);
            int port=b.readVarInt()-1,slot=b.readVarInt(),amount=b.readVarInt(),capacity=b.readVarInt();
            var channel=switch (kind) {
                case ENERGY -> PanelResource.energy(key,port,slot,b.readResourceLocation(),amount,capacity);
                case ITEM -> PanelResource.item(key,port,slot,ItemStack.OPTIONAL_STREAM_CODEC.decode(b),amount,capacity);
                case FLUID -> PanelResource.tank(key,port,slot,FluidStack.OPTIONAL_STREAM_CODEC.decode(b),capacity);
            };
            if (channel.amount()!=amount || b.readerIndex()-start>MAX_ONE)
                throw new IllegalArgumentException("Inconsistent machine channel");
            contents.add(channel);
        }
        return List.copyOf(contents);
    }
}
