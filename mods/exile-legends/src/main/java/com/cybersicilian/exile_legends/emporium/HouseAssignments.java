package com.cybersicilian.exile_legends.emporium;

import com.cybersicilian.exile_core.calendar.WorldCalendar;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.ledger.Diary;
import com.cybersicilian.exile_legends.world.ChronicleData;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

final class HouseAssignments {
    private HouseAssignments() {}
    static Docket docket(ServerPlayer p, HouseData data) {
        var f = data.files.get(Characters.id(p));
        return f != null && f.step == HouseRules.Step.FILED ? f.docket : null;
    }
    static void diary(ServerPlayer p, HouseData data, Docket d, List<Diary.Line> lines) {
        for (int i=Math.min(d.q,Motions.CASES.size()-1);i>=0;i--) {
            var task = Motions.CASES.get(i);
            boolean active = i==d.q;
            String where = "House of Boul";
            String cue = active ? d.objective() : d.record(i);
            if (active && d.farm() && d.bank!=0) where = "Ned’s Pond · " + BlockPos.of(d.bank).toShortString();
            else if (active && !d.farm() && !HouseStages.inside(d,p.blockPosition())) {
                cue = p.level().dimension()==HouseOfBoul.LEVEL && BoulCity.visiting(p,data)
                        ? "Staff Register · "+BoulCity.ward(d.q).name : "Use the staff register in the archive.";
                if (data.arch!=null) where = "Twisted Arch · " + data.arch.toShortString();
            }
            lines.add(new Diary.Line(active ? Diary.Kind.ACTIVE : Diary.Kind.DONE,null,
                    active ? WorldCalendar.today(p.server) : d.days[i],Component.literal(task.title()),
                    Component.literal(cue),Component.literal(by(task)),Component.literal(where)));
        }
    }
    private static String by(Motions.Case task) {
        return task.patron().equals("The House") ? "House of Boul" : task.patron()+" Boul";
    }
    static void read(ServerPlayer p, String text) {
        if (!text.isBlank()) Cue.read(p,text.lines().map(Component::literal).toList());
    }
    static void enter(ServerPlayer p, Docket d) {
        if (d.done()) { read(p,Provenance.catalogue(true)); return; }
        if (d.farm()) { read(p,"Take the arch outside.\n"+d.objective()); return; }
        // Deep trials call enter again. Keep the original register until the player comes back.
        var pos=p.blockPosition();
        var room=WardRooms.at(pos);
        if (room!=null || BoulCity.inside(pos) || HouseRooms.ARCHIVE.closerThan(pos,25)) {
            var data=HouseData.get(p.server);
            var file=data.files.get(Characters.id(p));
            file.fromStreet=BoulCity.inside(pos);
            file.origin=room!=null ? room.ward : file.fromStreet ? BoulCity.ward(d.q) : null;
            data.setDirty();
        }
        HouseStages.build(p.serverLevel(),d);
        move(p,HouseStages.base(d).offset(0,1,12));
        if (d.deep() || d.playing()) return;
        if (d.tracing() || d.beams()) {
            d.clock = 0;
            if (d.q==10) {
                move(p,HouseStages.base(d).offset(0,1,d.tracing() ? 11 : 7));
                return;
            }
        }
        String text = d.step==0 ? by(d.task())+"\n"+d.task().brief()+"\n" : "";
        if (d.q==9 && d.step==0) text += Provenance.catalogue(false)+"\n";
        if (d.q==10 && d.step==1) text += d.ruler()+"\n"+Motions.returns()+"\n";
        read(p,d.task().title()+"\n"+text+d.objective()+"\nThe register behind you leads back.");
    }
    private static void move(ServerPlayer p, BlockPos at) {
        p.teleportTo(p.serverLevel(),at.getX()+.5,at.getY(),at.getZ()+.5,java.util.Set.of(),180,0);
        p.setDeltaMovement(Vec3.ZERO);
        p.resetFallDistance();
    }
    private static void back(ServerPlayer p) {
        var data=HouseData.get(p.server);
        var file=data.files.get(Characters.id(p));
        var origin=file.origin;
        boolean street=file.fromStreet;
        file.origin=null;
        file.fromStreet=false;
        data.setDirty();
        if (origin!=null && BoulCity.enabled(p.serverLevel())) {
            if (street) WardRooms.street(p,origin);
            else WardRooms.enter(p,origin);
        } else {
            HouseRooms.furnish(p.serverLevel(),data);
            move(p,HouseRooms.REGISTER.south(3));
        }
    }

    static boolean present(ServerPlayer p, HouseData data) {
        var trip = data.visits.get(p.getUUID());
        if (trip==null || trip.door()!=null) return false;
        var d = docket(p,data);
        return d!=null && HouseStages.inside(d,p.blockPosition());
    }
    static boolean use(ServerPlayer p, HouseData data, BlockPos pos) {
        var d = docket(p,data);
        if (d==null || !pos.closerToCenterThan(p.getEyePosition(),6)) return false;
        if (HouseRooms.REGISTER.equals(pos) && !p.isShiftKeyDown()) {
            enter(p,d);
            return true;
        }
        if (!present(p,data)) return false;
        var b = HouseStages.base(d);
        if (pos.equals(HouseStages.desk(b))) {
            if (!d.farewell()) back(p);
            return true;
        }
        if (d.playing() || d.deep() || d.tracing()) return true;
        var stop = d.target();
        var at = HouseStages.at(b,stop);
        if (d.q==10 && (d.step==1 || d.step==3)) {
            int x = pos.getX()-b.getX();
            if (pos.getY()!=b.getY()+1 || pos.getZ()!=b.getZ()+6 || Math.abs(x)>5 || x%2==0) return true;
            String line = d.seal((x+7)/2);
            data.setDirty();
            sound(p,pos,d.cursor>0 ? SoundEvents.AMETHYST_BLOCK_CHIME : SoundEvents.IRON_TRAPDOOR_OPEN);
            if (d.step==4) move(p,b.offset(0,1,7));
            else if (d.tracing()) move(p,b.offset(0,1,11));
            else if (!line.isEmpty()) read(p,line+"\n"+d.objective());
            return true;
        }
        if (d.q==7 && pos.getX()==b.getX()-9) {
            read(p,"In the centre, a rubbing of the staff register.\n"+String.join(", ",HouseRules.ROLL)
                    +"\nThree vault plans. The grain warrant for "+data.files.get(Characters.id(p)).town
                    +". A sketch of "+d.ruler()+" wearing the crown.");
            return true;
        }
        if (!pos.equals(at)) return true;
        if (d.q==5 && (d.step==2 && !p.isShiftKeyDown() || d.step==3 && !p.getMainHandItem().isEmpty()
                || d.step>0 && (d.escort==null || !d.escort.closerThan(at.getCenter(),4.5)))) {
            read(p,d.objective()+"\nWait for the robe."); return true;
        }
        if (d.beams() && (d.caught(p.getX()-b.getX()-.5,p.getZ()-b.getZ()-.5)
                || p.getZ()-b.getZ()>stop.z()+2)) return true;
        int before = d.step;
        String line = d.use(before);
        data.setDirty();
        sound(p,pos,stop.prop()==Motions.Prop.BELL ? SoundEvents.BELL_BLOCK : SoundEvents.BOOK_PAGE_TURN);
        if (d.q==10 && before==2) {
            d.scramble(new java.util.Random(p.getRandom().nextLong()));
            move(p,b.offset(0,1,11));
        }
        if (d.deep()) { enter(p,d); return true; }
        if (d.q==9 && before%2==0 && before<6) move(p,at.north(2));
        if (d.q==1 && before==3) move(p,at.above());
        if (d.q==5 && before==0) d.escort=Vec3.atBottomCenterOf(b.offset(0,1,9));
        if (d.farm()) HouseOfBoul.leave(p,data);
        if (d.playing()) {
            if (d.length()==0) complete(p,data,d,line);
            else move(p,b.offset(0,1,d.q==5 ? -7 : d.q==6 ? 8 : 3));
        } else if (!d.tracing()) {
            if (d.q==0 && before==0) line+="\n"+String.join(" · ",Motions.CLAIMANTS);
            if (d.q==8 && before<17 && !d.checked && d.step<17) return true;
            if (d.q==10 && before==0) line += "\n"+d.ruler()+"\n"+Motions.returns();
            read(p,line+"\n"+d.objective());
        }
        return true;
    }

    static void complete(ServerPlayer p, HouseData data, Docket d, String line) {
        int q = d.q;
        if (q==0 || q==2 || q==9) {
            String news = q==0 ? "The crown of Veyr passed to "+d.ruler()+". The bards sing, “"+d.verse()+"”" :
                    q==2 ? "The armies of Lorn and Calver stood down at the ford." : Provenance.catalogue(true);
            ChronicleData.record(p.server.overworld(),"realm.boul_"+q,data.arch==null ? p.blockPosition() : data.arch,
                    Map.of("line",news,"place",q==2 ? "the ford" : "Veyr"),List.of(Characters.id(p)),true);
        }
        d.finish(WorldCalendar.today(p.server));
        data.setDirty();
        if (p.level().dimension()==HouseOfBoul.LEVEL) back(p);
        if (q==10) sound(p,p.blockPosition(),SoundEvents.WOODEN_DOOR_CLOSE);
        else {
            String next=p.level().dimension()==HouseOfBoul.LEVEL && BoulCity.visiting(p,data)
                    ? BoulCity.ward(d.q).name : "Staff Register";
            read(p,line+"\n\n"+next+" · "+d.task().title());
        }
    }

    static void tick(MinecraftServer server, HouseData data) {
        var house = server.getLevel(HouseOfBoul.LEVEL);
        if (house==null || data.files.isEmpty()) return;
        for (var p : List.copyOf(house.players())) {
            if (!p.isAlive() || !present(p,data)) continue;
            var d = docket(p,data);
            BlockPos b = HouseStages.base(d);
            double x=p.getX()-b.getX()-.5, z=p.getZ()-b.getZ()-.5;
            d.clock++;
            if (d.clock%20==0) data.setDirty();
            if (d.deep()) {
                int last = d.step;
                if (d.farewell()) {
                    if (d.clock>=88) complete(p,data,d,"");
                } else d.throne(Math.hypot(x,z+6),p.getLookAngle().z);
                if (last!=d.step) data.setDirty();
            } else if (d.playing()) {
                if (d.q==6) {
                    if (d.clock==40) sound(p,b,SoundEvents.BELL_BLOCK);
                    if (d.clock==166) sound(p,b,SoundEvents.LIGHTNING_BOLT_IMPACT);
                    if (d.clock>=220 && d.clock%12==0) house.sendParticles(p,ParticleTypes.HEART,false,
                            b.getX()+.5,b.getY()+3,b.getZ()-2,3,.6,.15,.3,.02);
                }
                if (d.clock>=d.length()) complete(p,data,d,d.q==0 ? d.coronation() : d.task().stops().getLast().line());
            } else if (d.caught(x,z)) {
                d.clock=0;
                move(p,b.offset(0,1,7));
                sound(p,b,SoundEvents.IRON_TRAPDOOR_CLOSE);
            } else if (d.tracing()) {
                if (d.clock%20==1) {
                    int key=d.flash(d.clock/20);
                    sparkle(p,b.offset(2*key-7,1,6));
                    sound(p,b,SoundEvents.AMETHYST_BLOCK_CHIME);
                }
            } else {
                if (d.q==5 && d.step>0) {
                    Vec3 to = p.position();
                    if (d.escort==null || !d.escort.closerThan(to,32)) d.escort=to;
                    if (!d.escort.closerThan(to,1.35)) d.escort=d.escort.add(to.subtract(d.escort).normalize().scale(.122));
                }
                if (d.clock%10==0 && !(d.q==10 && (d.step==1 || d.step==3)))
                    sparkle(p,HouseStages.at(b,d.target()));
            }
        }
        if (server.getTickCount()%5==0) HouseView.sync(server,data);
    }
    static void sparkle(ServerPlayer p, BlockPos pos) {
        p.serverLevel().sendParticles(p,ParticleTypes.WAX_ON,false,pos.getX()+.5,pos.getY()+1.15,
                pos.getZ()+.5,6,.16,.12,.16,.03);
    }
    private static void sound(ServerPlayer p, BlockPos pos, net.minecraft.sounds.SoundEvent sound) {
        p.playNotifySound(sound,SoundSource.BLOCKS,.7F,1F);
    }
}
