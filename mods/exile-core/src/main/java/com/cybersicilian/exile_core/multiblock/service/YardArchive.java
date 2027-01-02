package com.cybersicilian.exile_core.multiblock.service;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.FrameGuide;
import com.cybersicilian.exile_core.multiblock.form.BlockChoices;
import com.cybersicilian.exile_core.net.ToClient;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Optional companion to the existing, act-filtered design listing. The original
 * guide codec and request stay unchanged. Only patterns and core ratings are transmitted. */
public record YardArchive(List<YardGuide> rows) implements CustomPacketPayload {
    private static final Type<YardArchive> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(
            ExileCore.MODID,"service_guides_v2"));
    static final StreamCodec<FriendlyByteBuf,YardArchive> CODEC = StreamCodec.of(YardArchive::encode,YardArchive::read);
    public static volatile Consumer<List<YardGuide>> onList = rows -> {};
    private static final int BUDGET = 384 * 1024, LIMIT = 128;

    public YardArchive {
        rows=List.copyOf(rows);
        if(rows.size()>LIMIT || rows.stream().map(YardGuide::host).distinct().count()!=rows.size())
            throw new IllegalArgumentException("Invalid service guide listing");
    }
    @Override public Type<YardArchive> type() { return TYPE; }

    public static void init(IEventBus bus) {
        bus.addListener((RegisterPayloadHandlersEvent e)->e.registrar("1").optional().playToClient(
                TYPE,CODEC,(packet,ctx)->ctx.enqueueWork(()->onList.accept(packet.rows()))));
    }

    public static void offer(ServerPlayer player,FrameGuide.Listing listing) {
        if(ToClient.canReceive(player,TYPE))
            ToClient.send(player,available(listing.rows(),ServiceBook.current(),ServiceYards::definition));
    }

    public static ResourceLocation family(FrameGuide frame) {
        var original=com.cybersicilian.exile_core.multiblock.form.FrameDrawings.original(frame.id());
        var key=com.cybersicilian.exile_core.multiblock.form.RetrofitPlans.is(original)
                ? ResourceLocation.tryParse(frame.family()) : ResourceLocation.tryBuild(original.getNamespace(),frame.family());
        return key==null?original:key;
    }

    static YardArchive available(List<FrameGuide> unlocked,ServiceBook.Table table,
                                 Function<ResourceLocation,ServiceYards.Plan> lookup) {
        var views=new LinkedHashMap<ResourceLocation,YardGuide>();
        int bytes=0;
        for(var frame:unlocked) {
            var host=family(frame);
            if(views.containsKey(host) || !table.hosts().contains(host))continue;
            var plan=lookup.apply(host);
            if(plan==null)continue;
            var modules=table.caps().entrySet().stream()
                    .filter(e->e.getValue().name().equals(plan.assembly()) && e.getValue().hosts().contains(host))
                    .map(Map.Entry::getKey).sorted().toList();
            if(modules.isEmpty())continue;
            try {
                var view=YardGuide.of(host,plan,modules)
                        .withRatings(YardRating.cores(host,plan,modules,table));
                // A large resource pack must not make the ordinary book unusable.
                int cost=estimate(view);
                if(bytes+cost>BUDGET || views.size()>=LIMIT)continue;
                views.put(host,view);
                bytes+=cost;
            } catch(IllegalArgumentException bad) {
                ExileCore.LOGGER.warn("Skipping invalid optional service diagram {}: {}",host,bad.getMessage());
            }
        }
        return new YardArchive(List.copyOf(views.values()));
    }

    private static int estimate(YardGuide g) {
        int n=32+g.name().length()*3+weight(g.host())+6*g.spots().size();
        for(var id:g.modules())n+=weight(id);
        for(var id:g.high())n+=weight(id);
        for(var r:g.ratings())n+=weight(r.core())+20+8*(r.standard().size()+r.graded().size());
        for(var row:g.palette().values()) {
            n+=6;
            for(var id:row.options())n+=weight(id);
        }
        return n;
    }
    private static int weight(ResourceLocation id) {
        if(id.toString().length()>256)throw new IllegalArgumentException("Service id too long");
        return 4+id.toString().length();
    }

    private static void encode(FriendlyByteBuf b,YardArchive archive) {
        b.writeVarInt(archive.rows.size());
        for(var g:archive.rows) {
            b.writeResourceLocation(g.host());
            b.writeUtf(g.name(),128);
            b.writeCollection(g.modules(),FriendlyByteBuf::writeResourceLocation);
            b.writeMap(g.palette(),(buf,key)->buf.writeChar(key),
                    (buf,v)->buf.writeCollection(v.options(),FriendlyByteBuf::writeResourceLocation));
            b.writeChar(g.role());
            b.writeCollection(g.high(),FriendlyByteBuf::writeResourceLocation);
            b.writeCollection(g.spots(),(buf,s)->{
                buf.writeByte(s.right()).writeByte(s.up()).writeByte(s.out()).writeByte(s.course()).writeChar(s.key());
            });
            b.writeCollection(g.ratings(),(buf,r)->{
                buf.writeResourceLocation(r.core());
                buf.writeEnum(r.measure());
                buf.writeDouble(r.ceiling()).writeDouble(r.bare());
                buf.writeCollection(r.standard(),(out,v)->out.writeDouble(v));
                buf.writeCollection(r.graded(),(out,v)->out.writeDouble(v));
            });
        }
    }

    private static int count(FriendlyByteBuf b,int limit) {
        int n=b.readVarInt();
        if(n<0 || n>limit)throw new IllegalArgumentException("Invalid service guide count");
        return n;
    }

    private static List<ResourceLocation> ids(FriendlyByteBuf b,int max) {
        int size=count(b,max);
        var result=new ArrayList<ResourceLocation>(size);
        for(int i=0;i<size;i++)result.add(ResourceLocation.parse(b.readUtf(256)));
        return List.copyOf(result);
    }

    private static List<Double> effects(FriendlyByteBuf b) {
        int n=count(b,4);
        var result=new ArrayList<Double>(n);
        for(int i=0;i<n;i++)result.add(b.readDouble());
        return List.copyOf(result);
    }

    private static YardArchive read(FriendlyByteBuf b) {
        if(b.readableBytes()>BUDGET+4)throw new IllegalArgumentException("Service listing is too large");
        var rows=new ArrayList<YardGuide>();
        for(int i=count(b,LIMIT);i>0;i--) {
            var host=ResourceLocation.parse(b.readUtf(256));
            var name=b.readUtf(128);
            var modules=ids(b,32);
            var palette=new HashMap<Character,BlockChoices>();
            for(int j=count(b,128);j>0;j--) {
                if(palette.put(b.readChar(),new BlockChoices(ids(b,64)))!=null)
                    throw new IllegalArgumentException("Repeated service symbol");
            }
            var role=b.readChar();
            var high=ids(b,64);
            var spots=new ArrayList<YardGuide.Spot>();
            for(int j=count(b,2048);j>0;j--)
                spots.add(new YardGuide.Spot(b.readByte(),b.readUnsignedByte(),b.readUnsignedByte(),
                        b.readUnsignedByte(),b.readChar()));
            var ratings=new ArrayList<YardRating>();
            var units=YardRating.Measure.values();
            for(int j=count(b,YardRating.MAX_CORES);j>0;j--) {
                var core=ResourceLocation.parse(b.readUtf(256));
                var measure=units[count(b,units.length-1)];
                ratings.add(new YardRating(core,measure,b.readDouble(),b.readDouble(),effects(b),effects(b)));
            }
            rows.add(new YardGuide(host,name,modules,spots,palette,role,high,ratings));
        }
        return new YardArchive(rows);
    }
}
