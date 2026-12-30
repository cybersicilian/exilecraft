package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.net.ToClient;
import io.netty.buffer.ByteBuf;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Share changes to the pilot's concealment. The observer measures distance every frame. */
public record DarkVoyage(int pilot,int vessel) implements CustomPacketPayload {
    private static final Type<DarkVoyage> TYPE = new Type<>(ResourceLocation.parse("exile_core:dark_voyage"));
    private static final StreamCodec<ByteBuf,DarkVoyage> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT,DarkVoyage::pilot,ByteBufCodecs.VAR_INT,DarkVoyage::vessel,DarkVoyage::new);
    private static final Map<ServerPlayer,Integer> sent = new WeakHashMap<>();
    private static final Map<ServerPlayer,Map<ServerPlayer,Boolean>> observers = new WeakHashMap<>();
    private static final Map<Entity,Integer> seen = new WeakHashMap<>();

    @Override public Type<DarkVoyage> type() { return TYPE; }

    static void init(IEventBus bus) {
        bus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1").playToClient(TYPE,CODEC,
                (msg,ctx) -> ctx.enqueueWork(() -> {
                    var pilot=ctx.player().level().getEntity(msg.pilot);
                    if (pilot==null) return;
                    if (msg.vessel==0) seen.remove(pilot);
                    else seen.put(pilot,msg.vessel);
                })));
        NeoForge.EVENT_BUS.addListener((PlayerEvent.StartTracking e) -> {
            if (e.getTarget() instanceof ServerPlayer p && e.getEntity() instanceof ServerPlayer viewer) {
                observers.computeIfAbsent(p,key -> new WeakHashMap<>()).put(viewer,true);
                var boat=sent.get(p);
                if (boat!=null) ToClient.send(viewer,new DarkVoyage(p.getId(),boat));
            }
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.StopTracking e) -> {
            if (e.getTarget() instanceof ServerPlayer p) {
                var viewers=observers.get(p);
                if (viewers!=null) viewers.remove(e.getEntity());
            }
        });
    }

    static void update(ServerPlayer p) {
        int boat=HelmPerks.aboard(p) && p.getVehicle().getControllingPassenger()==p
                && HelmPerks.dark(p.getVehicle()) ? p.getVehicle().getId() : 0;
        if (sent.getOrDefault(p,0)==boat) return;
        if (boat==0) sent.remove(p);
        else sent.put(p,boat);
        var packet=new DarkVoyage(p.getId(),boat);
        var viewers=observers.get(p);
        if (viewers!=null) for (var viewer:viewers.keySet()) ToClient.send(viewer,packet);
    }

    public static boolean hidden(Entity entity,double x,double y,double z) {
        if (seen.isEmpty()) return false;
        Entity ship=entity.isPassenger()?entity.getVehicle():entity;
        if (!ship.isVehicle() || ship.distanceToSqr(x,y,z)<=HelmPerks.DARK_SIGHT*HelmPerks.DARK_SIGHT) return false;
        var pilot=ship.getControllingPassenger();
        return pilot!=null && seen.getOrDefault(pilot,0)==ship.getId();
    }
}
