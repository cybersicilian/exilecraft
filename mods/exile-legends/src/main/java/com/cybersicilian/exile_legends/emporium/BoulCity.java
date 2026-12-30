package com.cybersicilian.exile_legends.emporium;

import com.cybersicilian.exile_core.lumber.CuredWood;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.phys.Vec3;

/** A new site leaves occupied saves, the old archive, private gallery and all assignment coordinates intact. */
final class BoulCity {
    private BoulCity() {}
    // Nightly .9 may take later source fixes. Only the .10 data layer switches the arrival.
    private static final net.minecraft.resources.ResourceLocation CITY =
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("exile_legends","house/city.json");
    static boolean enabled(ServerLevel level) {
        return level.getServer().getResourceManager().getResource(CITY).isPresent();
    }
    static final BlockPos CENTRE=new BlockPos(0,64,-512);
    static final BlockPos ARCH=CENTRE.offset(0,1,34), ARRIVAL=ARCH.north(3);
    static final BlockPos WAREHOUSE=CENTRE.east(128);
    static final BlockPos COUNTER=WAREHOUSE.offset(0,1,17);
    static final BlockPos LINK=HouseRooms.REGISTER.east(3);
    static final BlockPos REGISTER=ARRIVAL.west(4);
    static final List<BlockPos> SCOPES=List.of(CENTRE.offset(-3,1,23),CENTRE.offset(3,1,23),
            CENTRE.offset(0,1,-23),CENTRE.offset(-23,1,0),CENTRE.offset(23,1,0));
    enum Ward {
        LIBRARY(-19,19,"Grand Archive",0x196458,
                "Conversations That Almost Happened","Kingdoms That Never Existed","Tomorrow’s Receipts",
                "Bread · Original Plans","Third Age · Errata, Vols. 1–17,000","Missing Paperwork Wing · Missing"),
        MILL(-27,0,"Ministry of Coincidence",0xbb7026,
                "Simultaneous Arrivals at Doorways","Toast · Butter Down","Lightning","Odd Socks","Unexpected Visitors"),
        COURT(-19,-19,"Hall of Chairs",0x215841,"Clerk of the House","History in Glass","Division Bell"),
        DEPTHS(0,-27,"Beneath the House",0x454061,"The First Boul"),
        OFFICE(19,-19,"Department of Unfortunate Circumstances",0x82203c,
                "Thunderstorms · Keep Upright","Volcanoes","Plague · Asleep","Avalanche · Hold Until Spring","Peel · Two Keys Required"),
        HOMES(27,0,"Residential Quarter",0x305e86,"Hedge Disputes","Wardrobe Assembly",
                "“If that’s another empire, it’s staying outside.”","Miniature Golf · Fully Booked"),
        MARKET(19,19,"The Exchange",0x833044,"Previously Owned Futures","Second-Hand Curses","The Lost and Profound",
                "Reasonably Priced Miracles","The Original Copy Shop","Unlicensed Prophecies",
                "Boul, Boul, Boul & Associates","Kev Boul’s Funeral Services","Rhev Boul’s Emporium");
        final int x,z,tint;
        final String name;
        final List<String> signs;
        Ward(int x,int z,String name,int tint,String... signs) {
            this.x=x; this.z=z; this.name=name; this.tint=tint; this.signs=List.of(signs);
        }
        int dx() { return Math.abs(x)>Math.abs(z) ? Integer.signum(x) : 0; }
        int dz() { return dx()==0 ? Integer.signum(z) : 0; }
        BlockPos local(int u,int y,int depth) {
            return CENTRE.offset(x+u*dz()+depth*dx(),y,z-u*dx()+depth*dz());
        }
        BlockPos desk() { return local(0,1,2); }
        BlockPos sign(int i) { return local(i-signs.size()/2,2,5); }
    }
    static Ward ward(int q) {
        return switch (q) {
            case 0,6 -> Ward.MILL;
            case 1 -> Ward.HOMES;
            case 2,7 -> Ward.OFFICE;
            case 3,8 -> Ward.COURT;
            case 4,9 -> Ward.MARKET;
            case 10 -> Ward.DEPTHS;
            default -> Ward.LIBRARY;
        };
    }
    static boolean road(int x,int z) {
        int r=x*x+z*z;
        if (r>=24*24 && r<=30*30 || Math.abs(x)<=6 && z>=22 && z<=36) return true;
        if (Math.abs(x)<=2 && z>=-27 && z<=-22 || Math.abs(z)<=2 && Math.abs(x)>=22 && Math.abs(x)<=27) return true;
        return Math.abs(x)==16 && Math.abs(z)<22 || Math.abs(x)==17 && Math.abs(z)<22
                || Math.abs(z)==16 && Math.abs(x)<22 || Math.abs(z)==17 && Math.abs(x)<22;
    }
    static boolean inside(BlockPos pos) {
        var v=pos.subtract(CENTRE);
        return v.getY()>=0 && v.getY()<42 && Math.abs(v.getX())<=40 && Math.abs(v.getZ())<=40;
    }
    static boolean inWarehouse(BlockPos pos) {
        BlockPos v=pos.subtract(WAREHOUSE);
        return Math.abs(v.getX())<=14 && Math.abs(v.getZ())<=19 && v.getY()>=0 && v.getY()<=9;
    }
    static boolean visiting(ServerPlayer p,HouseData data) {
        var journey=data.visits.get(p.getUUID());
        return journey!=null && journey.door()==null && (inside(p.blockPosition()) || inWarehouse(p.blockPosition())
                || WardRooms.at(p.blockPosition())!=null);
    }
    static void move(ServerPlayer p,BlockPos pos,float yaw) {
        var landing=HouseOfBoul.safe(p.serverLevel(),pos);
        if (landing==null || !p.teleportTo(p.serverLevel(),landing.x,landing.y,landing.z,java.util.Set.of(),yaw,0)) return;
        p.setDeltaMovement(Vec3.ZERO);
        p.resetFallDistance();
    }
    static boolean use(ServerPlayer p,HouseData data,BlockPos pos) {
        var f=data.files.get(com.cybersicilian.exile_core.character.Characters.id(p));
        if (!pos.closerToCenterThan(p.getEyePosition(),6)) return false;
        if (visiting(p,data)) {
            var room=WardRooms.at(p.blockPosition());
            if (room!=null) {
                WardRooms.use(p,data,room,pos);
                return true;
            }
            if (TwistedArch.touches(ARCH,pos)) { HouseOfBoul.leave(p,data); return true; }
            if (pos.equals(COUNTER)) {
                WardRooms.enter(p,Ward.MARKET);
                return true;
            }
        }
        if (f==null) return false;
        if (pos.equals(LINK) && enabled(p.serverLevel())) {
            build(p.serverLevel());
            move(p,ARRIVAL,180);
            return true;
        }
        if (!visiting(p,data)) return false;
        if (pos.equals(Ward.MARKET.sign(8))) {
            stores(p);
            return true;
        }
        if (pos.equals(REGISTER)) {
            WardRooms.archive(p,data);
            return true;
        }
        if (SCOPES.contains(pos)) { WorldOrrery.inspect(p,pos); return true; }
        for (Ward w:Ward.values()) {
            if (pos.equals(w.desk())) {
                var docket=HouseAssignments.docket(p,data);
                if (p.isShiftKeyDown() && WardRooms.active(docket,w)) HouseAssignments.enter(p,docket);
                else if (p.isShiftKeyDown() && w==Ward.LIBRARY) WardRooms.archive(p,data);
                else WardRooms.enter(p,w);
                return true;
            }
            for (int i=0;i<w.signs.size();i++) if (pos.equals(w.sign(i))) {
                HouseAssignments.read(p,w.signs.get(i));
                return true;
            }
        }
        return true;
    }

    private static final java.util.WeakHashMap<ServerPlayer,Long> BELLS=new java.util.WeakHashMap<>();
    static void arrive(ServerPlayer p,HouseData data) {
        data.files.computeIfAbsent(com.cybersicilian.exile_core.character.Characters.id(p),id->new HouseData.File());
        data.setDirty();
        BELLS.put(p,p.level().getGameTime());
    }
    static boolean strike(long age) { return age>=10 && age<=250 && age%20==10; }
    static long arrival(ServerPlayer p) { return BELLS.getOrDefault(p,-1L); }
    static void tick(net.minecraft.server.MinecraftServer server,HouseData data) {
        var l=server.getLevel(HouseOfBoul.LEVEL);
        if (l==null || l.players().isEmpty()) return;
        for (var p:List.copyOf(l.players())) {
            if (!visiting(p,data)) { BELLS.remove(p); continue; }
            long age=l.getGameTime()-arrival(p);
            if (inWarehouse(p.blockPosition())) continue;
            var room=WardRooms.at(p.blockPosition());
            if (room!=null) {
                if (l.getGameTime()%20==0 && WardRooms.active(HouseAssignments.docket(p,data),room.ward))
                    for (var stop:room.stops) if (stop.use()==WardPlan.Use.CASES)
                        HouseAssignments.sparkle(p,room.base.offset(stop.at()));
                continue;
            }
            if (arrival(p)>=0 && strike(age))
                p.playNotifySound(net.minecraft.sounds.SoundEvents.BELL_BLOCK,
                        net.minecraft.sounds.SoundSource.AMBIENT,.28F,.55F);
            if (l.getGameTime()%10!=0) continue;
            if (arrival(p)>=0 && age>=0 && age<100) l.sendParticles(p,net.minecraft.core.particles.ParticleTypes.END_ROD,false,0,72,-512,3,9,3,9,.025);
            HouseAssignments.sparkle(p,REGISTER);
            if (p.blockPosition().closerThan(ARRIVAL,13)) l.sendParticles(p,
                    net.minecraft.core.particles.ParticleTypes.RAIN,false,ARRIVAL.getX(),70,ARRIVAL.getZ(),45,4,1,3,.03);
            var d=HouseAssignments.docket(p,data);
            if (d!=null && !d.done() && !d.farm()) HouseAssignments.sparkle(p,ward(d.q).desk());
        }
    }

    static void stores(ServerPlayer p) {
        warehouse(p.serverLevel());
        move(p,COUNTER.north(2),180);
    }
    private static void warehouse(ServerLevel l) {
        if (l.getBlockState(COUNTER).is(HouseFitting.DIRECTORY.block())) return;
        HouseRooms.hall(l,WAREHOUSE,14,19);
        for (int x=-12;x<=12;x+=4) for (int z=-16;z<=12;z++) {
            if (x==0 || z%7==0) continue;
            for (int y=1;y<=6;y++) put(l,WAREHOUSE.offset(x,y,z),y%3==0 ? CuredWood.PLANKS.get() :
                    z%5==0 && y==4 ? HouseFitting.LAMP.block() : HouseFitting.STACK.block());
        }
        put(l,COUNTER,HouseFitting.DIRECTORY.block());
    }

    static void build(ServerLevel level) {
        if (level.getBlockState(REGISTER).is(HouseFitting.DIRECTORY.block())) return;
        Block brass=FrontierRegistries.BELLBRONZE_BLOCK.get(), paving=FrontierRegistries.FOUNDRY_TILES.get(),
                wood=CuredWood.PLANKS.get(), stone=FrontierRegistries.POLISHED_FOUNDRY_STONE.get();
        for (int x=-30;x<=30;x++) for (int z=-30;z<=36;z++) if (road(x,z)) {
            int sq=x*x+z*z;
            put(level,CENTRE.offset(x,0,z),sq>=26*26 && sq<27*27 || Math.abs(x)==5 && z>26 ?
                    brass : Math.abs(x)==16 || Math.abs(z)==16 ? wood : (x+z)%4==0 ? stone : paving);
            if (sq>=29*29 && sq<=30*30 && (x*x+z*z)%13==0 && Math.abs(x)>6)
                put(level,CENTRE.offset(x,1,z),HouseFitting.LAMP.block());
        }
        for (Ward w:Ward.values()) {
            var wall=w==Ward.LIBRARY ? HouseFitting.STACK.block() : w==Ward.OFFICE ?
                    FrontierRegistries.POLISHED_FORGE_STONE.get() : wood;
            for (int u=-6;u<=6;u++) for (int v=-2;v<=5;v++) {
                put(level,w.local(u,0,v),Math.abs(u)==6 || v==5 ? brass : w==Ward.DEPTHS ? stone : paving);
                if (v==5 || Math.abs(u)==6 && v>1) {
                    for (int y=1;y<=7-Math.abs(u)/2;y++)
                        put(level,w.local(u,y,v),y==3 && u%2==0 ? HouseFitting.LAMP.block() :
                                u%3==0 ? CuredWood.LOG.get() : wall);
                }
            }
            for (int i=0;i<w.signs.size();i++) put(level,w.sign(i),HouseFitting.STACK.block());
            for (int u:new int[]{-5,5}) for (int y=1;y<=6;y++)
                put(level,w.local(u,y,0),y==3 ? HouseFitting.LAMP.block() : FrontierRegistries.FOUNDRY_PILLAR.get());
            if (w==Ward.COURT) for (int y=0;y<4;y++) for (int u=-4;u<=4;u++) {
                if (Math.abs(u)<2) continue;
                for (int h=1;h<=y;h++) put(level,w.local(u,h,y),wood);
                stair(level,w.local(u,y+1,y),w);
            }
            if (w==Ward.LIBRARY || w==Ward.MILL || w==Ward.MARKET) {
                for (int y=0;y<5;y++) {
                    for (int h=1;h<=y;h++) put(level,w.local(-4,h,y-1),wood);
                    stair(level,w.local(-4,y+1,y-1),w);
                }
                for (int u=-5;u<6;u++) for (int v=3;v<=5;v++)
                    if (u!=-4 || v!=3) put(level,w.local(u,5,v),wood);
            }
            put(level,w.desk(),HouseFitting.DIRECTORY.block());
        }
        for (var pos:SCOPES) put(level,pos,HouseFitting.SCALES.block());
        TwistedArch.raise(level,ARCH);
        put(level,REGISTER,HouseFitting.DIRECTORY.block());
    }
    private static void stair(ServerLevel level,BlockPos pos,Ward ward) {
        level.setBlock(pos,CuredWood.STAIRS.get().defaultBlockState().setValue(StairBlock.FACING,
                Direction.getNearest(ward.dx(),0,ward.dz())),Block.UPDATE_CLIENTS);
    }
    private static void put(ServerLevel level,BlockPos pos,Block block) {
        level.setBlock(pos,block.defaultBlockState(),Block.UPDATE_CLIENTS);
    }
}
