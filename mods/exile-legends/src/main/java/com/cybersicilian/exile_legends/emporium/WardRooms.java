package com.cybersicilian.exile_legends.emporium;

import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.lumber.CuredWood;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import com.cybersicilian.exile_legends.emporium.BoulCity.Ward;
import java.util.EnumMap;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;

final class WardRooms {
    private WardRooms() {}
    private static final EnumMap<Ward,WardPlan> plans=new EnumMap<>(Ward.class);
    static {
        for (var ward:Ward.values()) plans.put(ward,new WardPlan(ward));
    }
    static WardPlan plan(Ward ward) { return plans.get(ward); }
    static WardPlan at(BlockPos p) {
        if (Math.abs(p.getZ()+704)>WardPlan.Z) return null;
        for (var plan:plans.values()) if (plan.contains(p)) return plan;
        return null;
    }
    static Ward saved(String key) {
        for (var w:plans.keySet()) if (w.name().equals(key)) return w;
        return null;
    }
    private static BlockState state(WardPlan.Piece piece) {
        Block block=switch (piece) {
            case TILE -> FrontierRegistries.FOUNDRY_TILES.get();
            case DARK -> FrontierRegistries.POLISHED_FORGE_STONE.get();
            case CARVED -> FrontierRegistries.CHISELED_FOUNDRY_STONE.get();
            case CRACKED -> FrontierRegistries.CRACKED_FORGE_BRICKS.get();
            case COLUMN -> FrontierRegistries.FOUNDRY_PILLAR.get();
            case BRASS -> FrontierRegistries.BELLBRONZE_BLOCK.get();
            case WOOD -> CuredWood.PLANKS.get();
            case BEAM -> CuredWood.LOG.get();
            case STACK -> HouseFitting.STACK.block();
            case DESK -> HouseFitting.DESK.block();
            case LAMP -> HouseFitting.LAMP.block();
            case REGISTER -> HouseFitting.DIRECTORY.block();
            case SCALE -> HouseFitting.SCALES.block();
            case BELL -> HouseFitting.BELL.block();
            case PENDULUM -> HouseFitting.PENDULUM.block();
            case NORTH,SOUTH,EAST,WEST -> CuredWood.STAIRS.get();
        };
        var state=block.defaultBlockState();
        return block instanceof StairBlock ? state.setValue(StairBlock.FACING,Direction.valueOf(piece.name())) : state;
    }
    static void build(ServerLevel level,WardPlan room) {
        if (level.getBlockState(room.exit).is(HouseFitting.DIRECTORY.block())) return;
        var palette=new EnumMap<WardPlan.Piece,BlockState>(WardPlan.Piece.class);
        // The return register is the last placement. An interrupted first build can be repeated.
        room.blocks.forEach((pos,piece)->level.setBlock(room.base.offset(pos),
                palette.computeIfAbsent(piece,WardRooms::state),Block.UPDATE_CLIENTS));
    }
    static void street(ServerPlayer p,Ward ward) {
        BoulCity.move(p,ward.local(0,1,0),Direction.getNearest(-ward.dx(),0,-ward.dz()).toYRot());
    }
    static void enter(ServerPlayer p,Ward ward) {
        var room=plan(ward);
        build(p.serverLevel(),room);
        BoulCity.move(p,room.entry,180);
    }
    static boolean active(Docket d,Ward w) {
        return d!=null && !d.done() && !d.farm() && BoulCity.ward(d.q)==w;
    }
    static void archive(ServerPlayer p,HouseData data) {
        HouseRooms.furnish(p.serverLevel(),data);
        BoulCity.move(p,HouseRooms.EXIT.north(2),180);
        HouseCases.arrive(p,data);
    }
    private record Motion(Ward ward,int index,long start) {}
    private static final WeakHashMap<ServerPlayer,Motion> motions=new WeakHashMap<>();

    static void view(ServerPlayer p,HouseData data,WardPlan room,CompoundTag view) {
        view.putString("ward",room.ward.name());
        var d=HouseAssignments.docket(p,data);
        if (active(d,room.ward)) view.putString("case",d.task().title());
        if (room.ward==Ward.MARKET && EmporiumVisits.exchangeOpen(p)) view.putBoolean("open",true);
        var motion=motions.get(p);
        if (motion!=null && motion.ward==room.ward && p.level().getGameTime()-motion.start<100) {
            view.putInt("show",motion.index);
            view.putLong("began",motion.start);
        }
    }
    static void use(ServerPlayer p,HouseData data,WardPlan room,BlockPos pos) {
        for (var stop:room.stops) {
            if (!room.base.offset(stop.at()).equals(pos)) continue;
            var w=room.ward;
            switch (stop.use()) {
                case STREET -> street(p,w);
                case CASES -> {
                    var d=HouseAssignments.docket(p,data);
                    if (active(d,w)) HouseAssignments.enter(p,d);
                    else if (w==Ward.LIBRARY) archive(p,data);
                    else if (d!=null && !d.done() && !d.farm())
                        HouseAssignments.read(p,d.task().title()+"\n"+BoulCity.ward(d.q).name);
                    else if (d!=null && d.farm()) HouseAssignments.read(p,d.objective());
                    else if (d==null) HouseAssignments.read(p,"Grain warrants go to the Grand Archive.");
                    else HouseAssignments.read(p,"No outstanding business.");
                }
                case EXHIBIT -> {
                    motions.put(p,new Motion(w,stop.index(),p.level().getGameTime()));
                    String title=w.signs.get(stop.index());
                    String detail=detail(w,stop.index());
                    HouseAssignments.read(p,detail.isEmpty()?title:title+"\n"+detail);
                }
                case SHOP -> EmporiumVisits.fromExchange(p);
                case STORES -> BoulCity.stores(p);
            }
            return;
        }
    }

    private static String detail(Ward w,int i) {
        return switch (w) {
            case LIBRARY -> switch (i) {
                case 0 -> "‘Will you stay?’\nThe train left at six.";
                case 1 -> "Veyr, without the ford. No bridge. No border.";
                case 2 -> "One funeral wreath. Collect Thursday.\nPaid in full next Friday.";
                case 3 -> "Trial 8. Leave the dough by the stove overnight.";
                case 4 -> "Page 1. For ‘cede the valley’ read ‘seed the valley’.";
                default -> "";
            };
            case MILL -> switch (i) {
                case 0 -> "Hold the west door for two seconds.";
                case 1 -> "Breakfast service. West Barracks.";
                case 2 -> "Keep the copper rod clear of the schoolyard.";
                case 3 -> "Lefts to the laundry. Rights to the coast.";
                default -> "The bell rang before you touched it.";
            };
            case OFFICE -> switch (i) {
                case 0 -> "Lorn. Release after the harvest.";
                case 1 -> "South vent. The village has moved.";
                case 2 -> "Do not wind the box.";
                case 3 -> "Three shepherds still on the pass.";
                default -> "One key in each capital.";
            };
            case HOMES -> switch (i) {
                case 0 -> "The hedge stays. Move the boundary.";
                case 1 -> "Six dowels. Five holes. Leave the doors off.";
                case 3 -> "Par three.";
                default -> "";
            };
            case COURT -> switch (i) {
                case 0 -> "A quorum requires twelve members or one chair.";
                case 1 -> "The fall of the western capital. The glass arrived a week beforehand.";
                default -> "Division called.";
            };
            case MARKET -> switch (i) {
                case 0 -> "One quiet retirement. Barely used.";
                case 1 -> "Sleeplessness. Six nights left.";
                case 2 -> "Found at the ford. A wedding band, warm to the touch.";
                case 3 -> "Rain by the acre.";
                case 4 -> "Two originals. Take either.";
                case 5 -> "No readings until yesterday.";
                case 6 -> "Estates, inheritances and contested resurrections.";
                default -> "The proprietor regrets his absence.";
            };
            case DEPTHS -> "";
        };
    }
}
