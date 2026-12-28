package com.cybersicilian.exile_core.multiblock.form.client;

import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** Tiny enamel inlays at the connection. Facing the fitting, local +Y points back towards the machine. */
final class FittingRenderer {
    private FittingRenderer() {}

    static void draw(FormedMasterBlockEntity be, Level level, float partial, PoseStack pose, MultiBufferSource buffers) {
        var body = be.body();
        if (body.badges().isEmpty()) return;
        var eye = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        int trim = switch (MachinePanel.Era.ofAct(body.grade())) {
            case HEARTH -> 0xe4ac70;
            case MILL -> 0xffcf69;
            case FOUNDRY -> 0xb0cbd0;
            case STAR -> 0xffe2a3;
        };
        long now = level.getGameTime();
        boolean active = body.moving(be, now);
        float phase = active ? ((now % 24) + partial) / 24f : 0;
        for (var badge : body.badges()) {
            var pos = be.getBlockPos().offset(badge.at());
            if (eye.distanceToSqr(Vec3.atCenterOf(pos)) > 24 * 24 || !level.isLoaded(pos)) continue;
            var state = level.getBlockState(pos);
            if (!BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString().equals(badge.block())) continue;
            // The lever, gate, cauldron and stack have their own moving or open faces.
            switch (badge.role()) {
                case "brake", "release", "gutter", "exhaust" -> { continue; }
            }
            boolean pad = badge.role().equals("patient");
            boolean note = badge.role().equals("chime");
            boolean head = badge.role().equals("laser");
            boolean pump = badge.role().equals("acid");
            // The bed plate is thin. The other inlays sit on the rim of the mounted block.
            double y = state.getShape(level, pos).max(net.minecraft.core.Direction.Axis.Y);
            if (!Double.isFinite(y) || y <= 0 || !level.getBlockState(pos.above()).isAir()) continue;
            pose.pushPose();
            pose.translate(badge.at().getX()+0.5, badge.at().getY()+y+0.006, badge.at().getZ()+0.5);
            if (badge.face().getAxis().isHorizontal()) pose.mulPose(Axis.YP.rotationDegrees(-badge.face().toYRot()));
            pose.mulPose(Axis.XP.rotationDegrees(-90));
            pose.scale(1/64f, 1/64f, 1/64f);
            var v = buffers.getBuffer(RenderType.debugQuads());
            var mat = pose.last().pose();
            if (note) {
                // Brass compass with a pendulum that falls back to the central detent.
                for (int i = -3; i <= 3; i++) {
                    float a = i * 0.36f;
                    float x = (float) Math.sin(a)*16, z = (float) Math.cos(a)*16;
                    box(v,mat,x-1,z-1,x+1,z+1,0,trim);
                }
                double dt = now - be.data().getLong("last_chime") + partial;
                float knock = dt >= 0 && dt < 18 ? (float) (Math.sin(dt*0.82)*Math.exp(-dt/6)*55) : 0;
                pose.mulPose(Axis.ZP.rotationDegrees(knock + (active ? 28*(float)Math.sin(phase*2*Math.PI) : 0)));
                box(v,mat,-2,-5,2,15,0.1f,0x302627);
                box(v,mat,-1,-4,1,14,0.2f,trim);
                box(v,mat,-3,-3,3,3,0.3f,0xffedba);
            } else if (pad || head || pump) {
                int accent = pad ? 0x9ee6c1 : head ? 0xff8753 : 0x91dfe8;
                if (!pad) pose.mulPose(Axis.ZP.rotationDegrees(phase * 90));
                for (int i=0;i<4;i++) {
                    box(v,mat,10,20,22,22,0,trim);
                    box(v,mat,20,10,22,20,0,trim);
                    box(v,mat,16,16,19,19,0,accent);
                    pose.mulPose(Axis.ZP.rotationDegrees(90));
                }
            } else {
                // Paired rails leave the chute bore open. Chevrons point away from the machine.
                for (int x : new int[]{-27,27}) {
                    box(v,mat,x-3,-19,x+3,19,0,0x322931);
                    for (int j=0;j<3;j++) {
                        float z = 13-j*12;
                        int color = active && (int)(phase*3)==j ? 0xfffae1 : trim;
                        box(v,mat,x-2,z,x+2,z+2,0.1f,color);
                        box(v,mat,x-1,z-2,x+1,z,0.1f,color);
                    }
                }
            }
            pose.popPose();
        }
    }

    private static void box(VertexConsumer v, Matrix4f m, float x, float y, float u, float w, float z, int rgb) {
        int argb = 0xff000000 | rgb;
        v.addVertex(m,x,y,z).setColor(argb);
        v.addVertex(m,u,y,z).setColor(argb);
        v.addVertex(m,u,w,z).setColor(argb);
        v.addVertex(m,x,w,z).setColor(argb);
    }
}
