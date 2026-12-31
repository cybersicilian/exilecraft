package com.cybersicilian.exile_core.compat.ars;

import com.cybersicilian.exile.rules.scene.V3;
import com.cybersicilian.exile.rules.spellcraft.Flight;
import com.cybersicilian.exile.rules.spellcraft.FlightPath.*;
import java.util.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.network.PacketDistributor;

/** One bounded set of strokes per volley tick. No caster identity, book, inscription or custom name. */
public record FlightFrame(Flight flight,int age,List<Trace> traces) implements CustomPacketPayload {
    static final Type<FlightFrame> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("exile_core","flight_frame"));
    static final StreamCodec<FriendlyByteBuf,FlightFrame> CODEC=StreamCodec.of((b,m) -> {
        var anchor=m.traces.getFirst().to();
        b.writeUtf(m.flight.encode(),19); b.writeVarInt(m.age);
        b.writeDouble(anchor.x()); b.writeDouble(anchor.y()); b.writeDouble(anchor.z());
        b.writeCollection(m.traces,(buf,t) -> {
            buf.writeByte(t.lane()); buf.writeEnum(t.mark());
            write(buf,t.from().sub(anchor)); write(buf,t.to().sub(anchor));
        });
    }, b -> {
        Flight flight=Flight.decode(b.readUtf(19)).orElse(Flight.DEFAULT);
        int age=b.readVarInt();
        var anchor=new V3(b.readDouble(),b.readDouble(),b.readDouble());
        List<Trace> traces=b.readCollection(FriendlyByteBuf.limitValue(ArrayList::new,64),buf -> {
            int lane=buf.readUnsignedByte();
            Mark mark=buf.readEnum(Mark.class);
            return new Trace(lane,anchor.add(read(buf)),anchor.add(read(buf)),mark);
        });
        return new FlightFrame(flight,age,List.copyOf(traces));
    });
    public Type<FlightFrame> type() { return TYPE; }
    private static void write(FriendlyByteBuf b,V3 v) {
        b.writeFloat((float)v.x()); b.writeFloat((float)v.y()); b.writeFloat((float)v.z());
    }
    private static V3 read(FriendlyByteBuf b) { return new V3(b.readFloat(),b.readFloat(),b.readFloat()); }

    static void show(ServerLevel world,Flight flight,int age,List<Trace> strokes) {
        if (strokes.isEmpty()) return;
        var at=strokes.getFirst().to();
        PacketDistributor.sendToPlayersNear(world,null,at.x(),at.y(),at.z(),80,
                new FlightFrame(flight,age,strokes.subList(0,Math.min(64,strokes.size()))));
    }
}
