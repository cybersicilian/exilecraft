package com.cybersicilian.exile_legends.emporium;

import com.cybersicilian.exile.rules.world.Geo;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.FreightView;
import com.cybersicilian.exile_commons.world.TownBook;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.sky.LocalSky;
import com.cybersicilian.exile_core.world.weather.Sky;
import com.cybersicilian.exile_legends.realm.OrreryRealms;
import com.cybersicilian.exile_wilderness.world.places.Places;
import java.util.HashSet;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

/** A coarse, nameless geographic plate and private overlays. Never asks the chunk manager to generate terrain. */
final class WorldOrrery {
    private WorldOrrery() {}
    static final int WIDTH=64, HEIGHT=32, REFRESH=200;
    private static final WeakHashMap<MinecraftServer,CompletableFuture<byte[]>> PLATES=new WeakHashMap<>();
    private static final WeakHashMap<ServerPlayer,View> VIEWS=new WeakHashMap<>();
    private static final WeakHashMap<ServerPlayer,Integer> FOCUS=new WeakHashMap<>();
    private record View(UUID character,long until,CompoundTag tag) {}

    static BlockPos spot(double pole,int u,int v) {
        double angle=2*Math.PI*(u+.5)/WIDTH;
        double radius=pole*(v+.5)/HEIGHT;
        return BlockPos.containing(radius*Math.sin(angle),64,radius*Math.cos(angle));
    }
    static CompoundTag forPlayer(ServerPlayer p) {
        var world=p.server.overworld();
        long tick=world.getGameTime();
        View cached=VIEWS.get(p);
        UUID character=Characters.id(p);
        if (cached!=null && !cached.character.equals(character)) {
            VIEWS.remove(p);
            FOCUS.remove(p);
        } else if (cached!=null && tick<cached.until) return cached.tag;
        CompoundTag result=new CompoundTag();
        var geography=Places.of(world);
        var frame=LocalSky.frame(world);
        if (frame==null || geography==null) return result;
        double pole=frame.pole();
        var terrain=geography.terrain();
        var plate=PLATES.computeIfAbsent(p.server,key->CompletableFuture.supplyAsync(()->{
            byte[] cells=new byte[WIDTH*HEIGHT];
            for (int v=0;v<HEIGHT;v++) for (int u=0;u<WIDTH;u++) {
                var at=spot(pole,u,v);
                cells[v*WIDTH+u]=(byte)(terrain.ground(at.getX(),at.getZ()).ordinal()+1);
            }
            return cells;
        },Places.work()).exceptionally(error->{
            com.cybersicilian.exile_legends.ExileLegends.LOG.warn("Orrery terrain unavailable",error);
            return new byte[0];
        }));
        result.putByteArray("ground",plate.getNow(new byte[0]));
        long dark=0;
        for (int i=0;i<WIDTH;i++) if (LocalSky.isNightAt(world,spot(pole,i,HEIGHT/2))) dark|=1L<<i;
        result.putLong("night",dark);
        var data=SettlementData.get(p.server);
        var charted=TownBook.charted(p);
        var ports=new HashSet<UUID>();
        ListTag towns=new ListTag();
        for (var town:data.towns()) {
            if (towns.size()>=48) break;
            if (!town.dimension.equals(Level.OVERWORLD.location().toString()) || !charted.test(town)) continue;
            ports.add(town.settlement.id);
            var at=town.center;
            var pin=pin(frame,at.getX(),at.getZ());
            pin.putString("name",town.settlement.name);
            pin.putBoolean("lit",LocalSky.isNightAt(world,at));
            geography.keyNow(at.getX(),at.getZ()).ifPresent(region->OrreryRealms.describe(p.server,region.id(),pin));
            towns.add(pin);
        }
        result.put("towns",towns);
        if (ports.size()>=2) {
            long now=world.getDayTime();
            var ships=OrreryShipping.sample(frame,ports,data.links(),FreightView.current(data,now),now,tick);
            if (!ships.isEmpty()) result.put("ships",ships);
        }
        ListTag storms=new ListTag();
        if (Sky.local(world)) for (var weather:Sky.source(world).storms(world,BlockPos.ZERO,pole)) {
            if (storms.size()==12) break;
            storms.add(pin(frame,weather.x(),weather.z()));
        }
        result.put("storms",storms);
        VIEWS.put(p,new View(character,tick+(plate.isDone()?REFRESH:20),result));
        return result;
    }
    static CompoundTag pin(Geo.Frame frame,double x,double z) {
        var pos=Geo.at(frame,x,64,z);
        CompoundTag pin=new CompoundTag();
        pin.putDouble("longitude",pos.longitude());
        pin.putDouble("latitude",pos.latitude());
        return pin;
    }
    static void inspect(ServerPlayer p,BlockPos at) {
        var map=forPlayer(p);
        var towns=map.getList("towns",Tag.TAG_COMPOUND);
        if (towns.isEmpty()) {
            HouseAssignments.read(p,"The town lenses take their bearings from your atlas. Mark a settlement first.");
            return;
        }
        int index=Math.floorMod(FOCUS.getOrDefault(p,BoulCity.SCOPES.indexOf(at)-1)+(p.isShiftKeyDown()?-1:1),towns.size());
        FOCUS.put(p,index);
        var town=towns.getCompound(index);
        HouseAssignments.read(p,town.getString("name")+"\n"+Geo.latitude(town.getDouble("latitude"),2)
                +"  "+Geo.longitude(town.getDouble("longitude"),2)+"\n"+town.getString("realm")
                +(town.getBoolean("war")?" · At war":"")+"\n"+(town.getBoolean("lit")?"Night":"Daylight"));
    }
}
