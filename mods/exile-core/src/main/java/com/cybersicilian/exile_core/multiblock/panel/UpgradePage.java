package com.cybersicilian.exile_core.multiblock.panel;

import com.cybersicilian.exile.rules.multiblock.upgrade.RackTree.Fault;
import com.cybersicilian.exile_core.ExileCore;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/** One visible directory page. A ticket refers to this particular open watch and set of
 * hardware. Client actions carry an index into the page, never an arbitrary world address. */
public record UpgradePage(BlockPos host,long ticket,int page,int total,long capacity,long used,
                          int direct,boolean available,boolean startHere,List<Entry> entries,Fault fault,BlockPos faultAt,
                          Feedback feedback) implements CustomPacketPayload {
    public static final int LIMIT=10;
    public static final String PAGE="rack_page", ENABLE="rack_enable", PRIORITY="rack_priority";
    public enum Feedback { NONE, STALE, DENIED, UNAVAILABLE }
    public record Entry(BlockPos at,Direction face,String name,int age,int distance,double watts,
                        Fault fault,QueueView.Status state,boolean working,boolean enabled,
                        int priority,boolean adjustable) {
        public Entry {
            if (age<0 || age>5 || distance< -1 || !Double.isFinite(watts) || watts<0 && watts!=-1
                    || priority<0 || priority>3 || name.length()>160)
                throw new IllegalArgumentException("Invalid upgrade reading");
        }
    }
    public UpgradePage {
        entries=List.copyOf(entries);
        if (total<0 || page<0 || page>last(total) || direct<0 || direct>total || used<0 || used>capacity
                || entries.size()!=Math.min(LIMIT,total-page*LIMIT))
            throw new IllegalArgumentException("Invalid upgrade page");
    }
    public static int last(int total) { return total<=0?0:(total-1)/LIMIT; }
    public static boolean action(String key) { return PAGE.equals(key) || ENABLE.equals(key) || PRIORITY.equals(key); }

    private static final Type<UpgradePage> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID,"upgrade_directory"));
    static final StreamCodec<RegistryFriendlyByteBuf,UpgradePage> CODEC=StreamCodec.of(UpgradePage::write,UpgradePage::read);
    private static void write(RegistryFriendlyByteBuf b,UpgradePage p) {
        b.writeBlockPos(p.host);
        b.writeLong(p.ticket);
        b.writeVarInt(p.page);
        b.writeVarInt(p.total);
        b.writeVarLong(p.capacity);
        b.writeVarLong(p.used);
        b.writeVarInt(p.direct);
        b.writeBoolean(p.available);
        b.writeBoolean(p.startHere);
        b.writeVarInt(p.entries.size());
        for (var e:p.entries) {
            b.writeBlockPos(e.at);
            b.writeEnum(e.face);
            b.writeUtf(e.name,160);
            b.writeByte(e.age);
            b.writeVarInt(e.distance);
            b.writeDouble(e.watts);
            b.writeEnum(e.fault);
            b.writeEnum(e.state);
            b.writeBoolean(e.working);
            b.writeBoolean(e.enabled);
            b.writeByte(e.priority);
            b.writeBoolean(e.adjustable);
        }
        b.writeEnum(p.fault);
        b.writeBlockPos(p.faultAt);
        b.writeEnum(p.feedback);
    }
    private static UpgradePage read(RegistryFriendlyByteBuf b) {
        var root=b.readBlockPos();
        long ticket=b.readLong();
        int page=b.readVarInt(),total=b.readVarInt();
        long capacity=b.readVarLong(),used=b.readVarLong();
        int direct=b.readVarInt();
        boolean available=b.readBoolean(),startHere=b.readBoolean();
        int count=b.readVarInt();
        if (count<0 || count>LIMIT) throw new IllegalArgumentException("Upgrade page exceeds cabinet");
        var entries=new ArrayList<Entry>(count);
        for (int i=0;i<count;i++) entries.add(new Entry(b.readBlockPos(),b.readEnum(Direction.class),
                b.readUtf(160),b.readUnsignedByte(),b.readVarInt(),b.readDouble(),b.readEnum(Fault.class),
                b.readEnum(QueueView.Status.class),b.readBoolean(),b.readBoolean(),b.readUnsignedByte(),b.readBoolean()));
        return new UpgradePage(root,ticket,page,total,capacity,used,direct,available,startHere,entries,
                b.readEnum(Fault.class),b.readBlockPos(),b.readEnum(Feedback.class));
    }

    public static volatile Consumer<UpgradePage> display=p->{};
    @Override public Type<UpgradePage> type() { return TYPE; }
    static void register(PayloadRegistrar r) {
        r.playToClient(TYPE,CODEC,(msg,ctx)->ctx.enqueueWork(()->display.accept(msg)));
    }
}
