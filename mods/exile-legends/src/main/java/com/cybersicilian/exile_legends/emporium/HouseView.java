package com.cybersicilian.exile_legends.emporium;

import com.cybersicilian.exile_core.net.ToClient;
import com.cybersicilian.exile_core.purse.Purse;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** One-way snapshots. There is no client request to advance a quest, charge a purse or choose a winner. */
record HouseView(CompoundTag state) implements CustomPacketPayload {
    static final Type<HouseView> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("exile_legends","house_view"));
    static final StreamCodec<RegistryFriendlyByteBuf,HouseView> CODEC =
            StreamCodec.of((b,v)->b.writeNbt(v.state), b->new HouseView(b.readNbt()));
    @Override public Type<HouseView> type() { return TYPE; }
    static Consumer<HouseView> receive = ignored -> {};
    static void init(IEventBus bus) {
        bus.addListener((RegisterPayloadHandlersEvent e)->e.registrar("1").playToClient(TYPE,CODEC,
                (msg,ctx)->ctx.enqueueWork(()->receive.accept(msg))));
    }
    private static final WeakHashMap<ServerPlayer,CompoundTag> LAST = new WeakHashMap<>();
    static void sync(MinecraftServer server, HouseData data) {
        var players = server.getPlayerList().getPlayers();
        boolean sold = false;
        for (var p : players) {
            var d = HouseAssignments.docket(p,data);
            if (d==null || !d.farm() || !p.isAlive() || p.serverLevel()!=server.overworld()) continue;
            if (d.bank!=0 && p.serverLevel().isLoaded(BlockPos.of(d.bank)) && !bank(p.serverLevel(),BlockPos.of(d.bank))) {
                d.bank=0;
                data.setDirty();
            }
            if (d.bank==0 && server.getTickCount()%40==0) findPond(p,data,d);
            sold |= d.bank!=0;
            if (d.bank!=0 && server.getTickCount()%10==0) HouseAssignments.sparkle(p,BlockPos.of(d.bank));
        }
        for (var p : players) {
            var d = HouseAssignments.docket(p,data);
            CompoundTag view = new CompoundTag();
            if (p.serverLevel()==server.overworld() && sold) view.putBoolean("sold",true);
            if (p.level().dimension()==HouseOfBoul.LEVEL && BoulCity.inside(p.blockPosition()) && BoulCity.visiting(p,data)) {
                view.put("orrery",WorldOrrery.forPlayer(p));
                view.putLong("arrival",BoulCity.arrival(p));
                if (d!=null && !d.done() && !d.farm())
                    view.putString("nextWard",BoulCity.ward(d.q).name());
            } else if (p.level().dimension()==HouseOfBoul.LEVEL && BoulCity.visiting(p,data)) {
                var room=WardRooms.at(p.blockPosition());
                if (room!=null) WardRooms.view(p,data,room,view);
                else if (BoulCity.inWarehouse(p.blockPosition())) view.putBoolean("stores",true);
            }
            if (d!=null && p.isAlive()) {
                if (p.level().dimension()==HouseOfBoul.LEVEL && HouseAssignments.present(p,data)) {
                    view.put("stage",d.save());
                    view.putLong("at",p.level().getGameTime());
                    if (d.escort!=null) {
                        view.putDouble("x",d.escort.x); view.putDouble("y",d.escort.y); view.putDouble("z",d.escort.z);
                    }
                }
                if (d.farm() && d.bank!=0 && p.serverLevel()==server.overworld()) view.putLong("pond",d.bank);
                if (d.q>4 && p.level().dimension()!=HouseOfBoul.LEVEL && com.cybersicilian.exile_core.sky.LocalSky.isNightAt(p.level(),p.blockPosition())) {
                    view.putBoolean("orbit",true);
                    var vision = p.getEffect(MobEffects.NIGHT_VISION);
                    if (vision==null || !vision.isInfiniteDuration() && vision.getDuration()<220 && vision.isAmbient())
                        p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION,340,0,true,false,false));
                }
            }
            if (!view.equals(LAST.get(p)) && (!view.isEmpty() || LAST.containsKey(p)) && ToClient.send(p,new HouseView(view))) {
                if (view.isEmpty()) LAST.remove(p);
                else LAST.put(p,view);
            }
        }
    }

    // The farmer is a projection on a real shore. No pond, building, villager or chunk is ever created or replaced.
    private static void findPond(ServerPlayer p, HouseData data, Docket d) {
        var l = p.serverLevel();
        for (var column : BlockPos.withinManhattan(p.blockPosition(),24,0,24)) {
            if (!l.hasChunkAt(column) || !l.getWorldBorder().isWithinBounds(column)) continue;
            var b = l.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,column).below();
            if (b.asLong()==0 || !bank(l,b)) continue;
            d.bank=b.asLong();
            data.setDirty();
            HouseAssignments.read(p,"Ned Pike · "+b.toShortString()+"\nUse the bank under his feet.");
            return;
        }
    }
    private static boolean bank(ServerLevel l, BlockPos b) {
        if (!l.getBlockState(b).isFaceSturdy(l,b,Direction.UP) || !l.isEmptyBlock(b.above()) ||
                !l.isEmptyBlock(b.above(2)) || !l.canSeeSky(b.above())) return false;
        for (var dir : Direction.Plane.HORIZONTAL) {
            var edge=b.relative(dir);
            if (l.hasChunkAt(edge) && l.getFluidState(edge).is(FluidTags.WATER) && l.canSeeSky(edge.above())) return true;
        }
        return false;
    }
    static boolean bargain(ServerPlayer p, HouseData data, BlockPos pos) {
        var d = HouseAssignments.docket(p,data);
        if (d==null || !d.farm() || d.bank==0 || pos.asLong()!=d.bank || !pos.closerToCenterThan(p.getEyePosition(),6)
                || !bank(p.serverLevel(),pos)) return false;
        if (d.step==2) {
            String line=d.target().line();
            d.step++;
            data.setDirty();
            HouseAssignments.read(p,line+"\n"+d.objective());
            return true;
        }
        var held=p.getMainHandItem();
        int choice=held.is(Items.CLOCK) ? 2 : held.isEmpty() ? p.isShiftKeyDown() ? 3 : 1 : 0;
        if (choice==0 || choice==1 && !Purse.pay(p,100)) {
            HouseAssignments.read(p,(choice==1 ? "You’re short.\n" : "")+d.objective());
            return true;
        }
        if (choice==2 && !p.getAbilities().instabuild) held.shrink(1);
        if (d.settle(choice)) HouseAssignments.complete(p,data,d,switch(choice) {
            case 1 -> "“That’s what I paid. I’ve still got the paper it came in.”";
            case 2 -> "“Does it go off in the morning? I’d like a lie-in.”";
            default -> "“You’re right. From the kitchen it’s all moon and no pond.”";
        }+"\n"+d.record(4));
        return true;
    }
}
