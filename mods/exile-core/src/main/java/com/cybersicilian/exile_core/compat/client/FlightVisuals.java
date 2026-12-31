package com.cybersicilian.exile_core.compat.client;

import com.cybersicilian.exile.rules.scene.V3;
import com.cybersicilian.exile.rules.spellcraft.*;
import com.cybersicilian.exile_core.compat.ars.FlightFrame;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Short-lived, depth-tested strokes. The server sends positions, never render instructions or sound ids. */
public final class FlightVisuals {
    private FlightVisuals() {}
    private record Stroke(FlightFrame frame,long at) {}
    private static final Deque<Stroke> strokes=new ArrayDeque<>();
    private static ResourceLocation dimension;
    public static void install() {
        NeoForge.EVENT_BUS.addListener(FlightVisuals::render);
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> strokes.clear());
    }
    private static String voice(FlightLook.Voice sound) {
        return switch (sound) {
            case WHISPER -> "entity.allay.ambient_without_item";
            case CRACKLE -> "entity.firework_rocket.twinkle";
            case CHIME -> "block.amethyst_block.chime";
            case THUNDER -> "entity.lightning_bolt.impact";
            case HUM -> "block.beacon.ambient";
            default -> "";
        };
    }
    static void listen(FlightLook.Voice sound,V3 at,float volume) {
        var level=Minecraft.getInstance().level;
        var name=voice(sound);
        if (level==null || name.isEmpty()) return;
        BuiltInRegistries.SOUND_EVENT.getOptional(ResourceLocation.withDefaultNamespace(name)).ifPresent(event ->
                level.playLocalSound(at.x(),at.y(),at.z(),event,SoundSource.PLAYERS,volume,1.18f,false));
    }
    public static void receive(FlightFrame m) {
        var level=Minecraft.getInstance().level;
        if (level==null || m.traces().isEmpty()) return;
        if (!level.dimension().location().equals(dimension)) {
            strokes.clear(); dimension=level.dimension().location();
        }
        if (m.age()==1) listen(m.flight().look().voice(),m.traces().getFirst().from(),.56f);
        while (strokes.size()>=180) strokes.removeFirst();
        strokes.addLast(new Stroke(m,level.getGameTime()));
    }

    private static V3 point(Vector3f v) { return new V3(v.x,v.y,v.z); }
    private static double dot(V3 a,V3 b) { return a.x()*b.x()+a.y()*b.y()+a.z()*b.z(); }
    private record Pen(V3 eye,V3 right,V3 up,Matrix4f matrix,VertexConsumer out) implements FlightArt.Pen {
        private void vertex(V3 p,int argb) {
            out.addVertex(matrix,(float)p.x(),(float)p.y(),(float)p.z()).setColor(argb);
        }
        @Override public void line(V3 from,V3 to,double width,int argb) {
            V3 a=from.sub(eye), b=to.sub(eye), d=b.sub(a);
            if (a.length()<.29 && b.length()<.29 || (argb>>>24)==0) return;
            double u=FlightVisuals.dot(d,right), v=FlightVisuals.dot(d,up), length=Math.hypot(u,v);
            double r=Math.max(width*.5,.0012*a.length());
            V3 n;
            if (length<.001) {
                n=right.scale(r); a=a.sub(up.scale(r)); b=b.add(up.scale(r));
            } else n=up.scale(u*r/length).sub(right.scale(v*r/length));
            vertex(a.sub(n),argb); vertex(b.sub(n),argb); vertex(b.add(n),argb); vertex(a.add(n),argb);
        }
    }

    private static void render(RenderLevelStageEvent e) {
        if (e.getStage()!=RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS || strokes.isEmpty()) return;
        var mc=Minecraft.getInstance();
        if (mc.level==null || !mc.level.dimension().location().equals(dimension)) { strokes.clear(); return; }
        long now=mc.level.getGameTime();
        strokes.removeIf(s -> now<s.at || now-s.at>=FlightArt.FADE);
        if (strokes.isEmpty()) return;
        var cam=e.getCamera();
        var pos=cam.getPosition();
        var buffers=mc.renderBuffers().bufferSource();
        var type=RenderType.debugQuads();
        var pen=new Pen(new V3(pos.x,pos.y,pos.z),point(cam.getLeftVector()).scale(-1),point(cam.getUpVector()),
                e.getPoseStack().last().pose(),buffers.getBuffer(type));
        float delta=mc.getTimer().getGameTimeDeltaPartialTick(false);
        for (var s:strokes) for (var tr:s.frame.traces())
            FlightArt.draw(pen,s.frame.flight(),tr,s.frame.age(),now-s.at+delta);
        buffers.endBatch(type);
    }
}
