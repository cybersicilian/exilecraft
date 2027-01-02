package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.wiring.SignalProgram;
import com.cybersicilian.exile.rules.wiring.SignalProgram.Op;
import com.cybersicilian.exile.rules.wiring.SignalProgram.Target;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.net.ToClient;
import com.cybersicilian.exile_core.wiring.SignalCircuit;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import static com.cybersicilian.exile_core.multiblock.form.FrameSocket.Role;

/** A configuration is one bounded edit against the actual installation the player touched.
 * No client-supplied world, machine, position, face, rating, item stack or executable text. */
public final class FaceConsole {
    private FaceConsole() {}
    private static final Map<UUID,Session> SESSIONS=new HashMap<>();
    private static final int MAX_AGE=20*180;
    private static long next;
    public static volatile Consumer<View> show=view->{};

    /** Identical client and server bounds. The type of the mounted part chooses the decoder. */
    public record Edit(long id,Op op,String a,String b,String c,String output,Target target,
                       HatchPolicy.Mode mode,String filter,int rate,int batch,int reserve) implements CustomPacketPayload {
        static final Type<Edit> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID,"face_apply"));
        static final StreamCodec<RegistryFriendlyByteBuf,Edit> CODEC=StreamCodec.of(
                (buf,p)->{
                    buf.writeLong(p.id);
                    buf.writeEnum(p.op);
                    buf.writeUtf(p.a,128);
                    buf.writeUtf(p.b,128);
                    buf.writeUtf(p.c,128);
                    buf.writeUtf(p.output,32);
                    buf.writeEnum(p.target);
                    buf.writeEnum(p.mode);
                    buf.writeUtf(p.filter,192);
                    buf.writeVarInt(p.rate);
                    buf.writeVarInt(p.batch);
                    buf.writeVarInt(p.reserve);
                },
                buf->new Edit(buf.readLong(),buf.readEnum(Op.class),buf.readUtf(128),buf.readUtf(128),buf.readUtf(128),
                        buf.readUtf(32),buf.readEnum(Target.class),buf.readEnum(HatchPolicy.Mode.class),
                        buf.readUtf(192),buf.readVarInt(),buf.readVarInt(),buf.readVarInt()));
        @Override public Type<Edit> type() { return TYPE; }
        public SignalProgram program() { return new SignalProgram(op,a,b,c,output,target); }
        public HatchPolicy hatch(Role role,PanelGrade grade) { return HatchPolicy.decode(role,grade,mode,filter,rate,batch,reserve); }
    }

    public record View(Edit values,Role role,PanelGrade grade,int max,int targets,String reading,String network) implements CustomPacketPayload {
        static final Type<View> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID,"face_view"));
        static final StreamCodec<RegistryFriendlyByteBuf,View> CODEC=StreamCodec.of((buf,v)->{
            Edit.CODEC.encode(buf,v.values);
            buf.writeEnum(v.role);
            buf.writeEnum(v.grade);
            buf.writeVarInt(v.max);
            buf.writeVarInt(v.targets);
            buf.writeUtf(v.reading,320);
            buf.writeUtf(v.network,512);
        },buf->new View(Edit.CODEC.decode(buf),buf.readEnum(Role.class),buf.readEnum(PanelGrade.class),buf.readVarInt(),
                buf.readVarInt(),buf.readUtf(320),buf.readUtf(512)));
        @Override public Type<View> type() { return TYPE; }
        public boolean permits(Target target) { return (targets&(1<<target.ordinal()))!=0; }
    }

    static void init(IEventBus bus) {
        bus.addListener((RegisterPayloadHandlersEvent e)->{
            var channel=e.registrar("1");
            channel.playToServer(Edit.TYPE,Edit.CODEC,(edit,ctx)->ctx.enqueueWork(()->{
                if (ctx.player() instanceof ServerPlayer player) apply(player,edit);
            }));
            channel.playToClient(View.TYPE,View.CODEC,(view,ctx)->ctx.enqueueWork(()->show.accept(view)));
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e)->SESSIONS.remove(e.getEntity().getUUID()));
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e)->SESSIONS.clear());
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post e)->{
            int tick=e.getServer().getTickCount();
            if (tick%100==0) SESSIONS.values().removeIf(s->tick-s.opened>MAX_AGE);
        });
    }

    record Session(long id,int opened,FormedMasterBlockEntity master,FormedPartBlockEntity part,FaceRack rack,
                   Direction face,Role role,long revision,SiteFrames.Binding site,long generation,NativeAccess nativeLink) {
        boolean current(ServerPlayer player) {
            var level=player.serverLevel();
            var pos=part.getBlockPos();
            var center=pos.getCenter().add(Vec3.atLowerCornerOf(face.getNormal()).scale(.5));
            double reach=player.blockInteractionRange()+.5;
            return player.isAlive() && !player.isSpectator() && player.mayBuild()
                    && player.getItemInHand(InteractionHand.MAIN_HAND).isEmpty()
                    && player.containerMenu==player.inventoryMenu && level==part.getLevel()
                    && !part.isRemoved() && level.isLoaded(pos) && level.getBlockEntity(pos)==part
                    && part.fitted() && part.rack()==rack && rack.role(face)==role && rack.revision(face)==revision
                    && player.canInteractWithBlock(pos,0) && player.getEyePosition().distanceToSqr(center)<=reach*reach
                    && level.mayInteract(player,pos) && level.mayInteract(player,part.masterPos())
                    && (master!=null ? FormedParts.loadedMaster(level,pos).orElse(null)==master
                            && FrameSocket.allows(master,pos,role,face)
                        : nativeLink!=null ? nativeLink.open() && ControllerRights.permits(player,nativeLink.root(),ControllerRights.Action.OPERATE)
                            && (role.rated() || role==Role.SIGNAL && nativeLink.design().service())
                            && (!nativeLink.design().service() || ServicePosts.permitted(player,part.masterPos(),nativeLink.design()))
                        : site!=null && site.revision()==generation && site.origin().equals(part.masterPos())
                            && MachineFrame.staged(part.getBlockState()) && role.rated()
                            && SiteFrames.resolve(level,pos,face,role)==site)
                    && level.getServer().getTickCount()-opened<=MAX_AGE;
        }

        int targets() {
            if (master==null) return nativeLink!=null && nativeLink.design().service() && role==Role.SIGNAL
                    ? (1<<Target.CHANNEL.ordinal()) | (1<<Target.RUN.ordinal()):0;
            var plan=FramePlans.fitted(master);
            int mask=0;
            for (var t:Target.values()) if (t==Target.CHANNEL || t==Target.ALARM || t==Target.RUN
                    || plan.ports().containsKey(t.name().toLowerCase(java.util.Locale.ROOT))) mask|=1<<t.ordinal();
            return mask;
        }

        View view() {
            var device=rack.signal(face);
            var program=device==null?SignalProgram.DEFAULT:device.program;
            var hatch=rack.rates(face).policy();
            var edit=new Edit(id,program.op(),program.a(),program.b(),program.c(),program.output(),program.target(),
                    hatch.mode(),hatch.expression(),hatch.rate(),hatch.batch(),hatch.reserve());
            var level=part.getLevel();
            var grade=rack.module(face).grade();
            String reading=face.getName()+" "+FrameRates.rating(rack.module(face)),network="";
            if (hatch.usesSample()) {
                var name=rack.rates(face).sample().getHoverName().getString();
                reading+="  @sample = "+name.substring(0,Math.min(128,name.length()));
            }
            if (device!=null) {
                reading=program.output()+" = "+device.value(level.getGameTime()).display();
                var net=SignalCircuit.read(level,part.getBlockPos(),face);
                if (net.colour()==null) network=net.fault().name();
                else {
                    var text=new StringBuilder(net.colour().name()).append(" #").append(Long.toUnsignedString(net.id(),36));
                    for (var channel:net.signals().keySet().stream().sorted().limit(6).toList()) {
                        var trace=net.read(channel);
                        text.append("   ").append(channel).append(" = ").append(trace.value().display())
                                .append(" ×").append(trace.sources());
                        if (trace.first()!=null) text.append(" @ ").append(trace.first().toShortString());
                    }
                    network=text.substring(0,Math.min(text.length(),512));
                }
            }
            return new View(edit,role,grade,role.rated()?FrameRates.maximum(role,grade):0,targets(),reading,network);
        }

        boolean change(ServerPlayer player,Edit edit) {
            if (id!=edit.id || !current(player)) return false;
            if (role==Role.SIGNAL) {
                if ((targets()&(1<<edit.target.ordinal()))==0) return false;
                return rack.program(face,edit.program());
            }
            return role.rated() && rack.configure(face,edit.hatch(role,rack.module(face).grade()));
        }
    }

    static Session session(ServerPlayer player,FormedMasterBlockEntity master,FormedPartBlockEntity part,Direction face) {
        var rack=part.rack();
        var site=master==null ? SiteFrames.resolve(player.serverLevel(),part.getBlockPos(),face,rack.role(face)) : null;
        return new Session(++next,player.serverLevel().getServer().getTickCount(),master,part,rack,
                face,rack.role(face),rack.revision(face),site,site==null ? -1 : site.revision(),
                master==null && site==null ? NativeAccess.link(part,face):null);
    }

    static void open(ServerPlayer player,FormedMasterBlockEntity master,FormedPartBlockEntity part,Direction face) {
        var session=session(player,master,part,face);
        if (session.current(player) && ToClient.send(player,session.view())) SESSIONS.put(player.getUUID(),session);
    }

    private static void apply(ServerPlayer player,Edit edit) {
        var session=SESSIONS.get(player.getUUID());
        if (session==null || session.id!=edit.id) return;
        SESSIONS.remove(player.getUUID());
        boolean accepted;
        try { accepted=session.change(player,edit); }
        catch (IllegalArgumentException bad) { accepted=false; }
        player.displayClientMessage(Component.translatable(accepted?"exile_core.face.saved":"exile_core.face.rejected"),true);
    }
}
