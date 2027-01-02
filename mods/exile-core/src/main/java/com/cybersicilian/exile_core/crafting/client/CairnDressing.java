package com.cybersicilian.exile_core.crafting.client;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.crafting.CairnMotion;
import com.cybersicilian.exile_core.crafting.HeartbloodCircle;
import com.cybersicilian.exile_core.crafting.CraftingStumpBlock;
import com.cybersicilian.exile_core.crafting.StarAura;
import com.cybersicilian.exile_core.crafting.StationKind;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.form.client.FormedDressings;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;

/** The stone stays mineable. A completed course gets four carved faces and a keystone on each corner. */
final class CairnDressing implements FormedDressings.Dressing {
    private static final ModelResourceLocation EMBER = id("ember"), ORBIT = id("orbit");
    private static final ModelResourceLocation PULSE = id("pulse"), SURFACE = id("meniscus");
    private record Course(int tier, ModelResourceLocation ledge, ModelResourceLocation key) {
        Course(int tier) { this(tier,id("ledge_"+tier),id("keystone_"+tier)); }
    }
    private static final Course[] COURSES = {new Course(2),new Course(3),new Course(4),new Course(5)};

    static void register() {
        FormedDressings.register(HeartbloodCircle.ID,new CairnDressing());
    }

    private static ModelResourceLocation id(String name) {
        return ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID,"formed/heartblood_"+name));
    }

    @Override public AABB bounds(FormedMasterBlockEntity be, AABB box) {
        // Includes the 11-wide bottom course and the moving seal over the basin.
        return box.minmax(new AABB(be.getBlockPos()).inflate(5.5,4.5,5.5));
    }

    @Override public void draw(FormedMasterBlockEntity be, float partial, PoseStack pose, MultiBufferSource buffers,
                               int light, int overlay) {
        var level = be.getLevel();
        if (level==null || CraftingStumpBlock.kind(level.getBlockState(be.controllerPos().above()))
                != StationKind.HEARTBLOOD_ALTAR) return;
        var data = be.data();
        var models = Minecraft.getInstance().getModelManager();
        int tier = data.getInt("cairn_tier");
        boolean star = StarAura.charged(be);
        long now = level.getGameTime();
        double t = ((now % 240)+partial)*Math.PI/120;
        float phase = HeartbloodCircle.channelPhase(be,now,partial);
        boolean awake = star || phase>0 || data.getBoolean("awakened");
        boolean circuit=com.cybersicilian.exile_core.ui.client.machine.ProductionMotion.circuit(be);
        // Keep the real glow, levels and casting sign. The new circuit
        // animates only the paid cup mask, and owns the flow to the altar.
        if (circuit) t=Minecraft.getInstance().options.screenEffectScale().get()<=.05 ? 0 : phase*Math.PI;
        int glow = awake ? LightTexture.FULL_BRIGHT : light;
        pose.pushPose();
        pose.translate(.5,0,.5);
        for (Course c : COURSES) {
            if (tier<c.tier) break;
            var ledge = models.getModel(c.ledge);
            var key = models.getModel(c.key);
            if (ledge==models.getMissingModel() || key==models.getMissingModel()) continue;
            pose.pushPose();
            pose.translate(0,2-c.tier,0);
            for (int side=0;side<4;side++) {
                drawPart(ledge,pose,buffers,light,4);
                pose.pushPose();
                double wave = t*4 - c.tier*Math.PI/2 + side*Math.PI/2;
                double lift = circuit ? phase*.58 : awake ? .28+.12*Math.sin(wave)+phase*.35 : 0;
                pose.translate(c.tier,.26+(c.tier+1)/16.0+lift,c.tier);
                if (awake) pose.mulPose(Axis.YP.rotation((float)((t+phase*Math.PI)*(c.tier%2==0 ? 1 : -1))));
                drawPart(key,pose,buffers,glow,1);
                pose.popPose();
                pose.mulPose(Axis.YP.rotationDegrees(90));
            }
            pose.popPose();
        }
        int partialCup = -1;
        for (int i=0;i<4;i++) if (!data.getBoolean("cup_"+i)) { partialCup=i; break; }
        float fraction = HeartbloodCircle.partialCup(be);
        for (int i=0;i<4;i++) {
            boolean full = data.getBoolean("cup_"+i);
            if (!full && (i!=partialCup || fraction<=0)) continue;
            var d = HeartbloodCircle.cupPos(be,i).subtract(be.controllerPos());
            pose.pushPose();
            pose.translate(d.getX()*.875,1+5./16,d.getZ()*.875);
            float beat = circuit ? phase : (float)Math.pow(Math.max(0,Math.cos(t*12+i*.48)),4);
            var jewel = models.getModel(PULSE);
            if (jewel!=models.getMissingModel()) drawPart(jewel,pose,buffers,LightTexture.FULL_BRIGHT,.91f+.18f*beat);
            long remaining=full ? data.getLong("pour_until_"+i)-now : 0;
            if (!full || remaining>0) {
                float height=full ? CairnMotion.fill(remaining,partial,data.getFloat("pour_from_"+i)) : fraction;
                // Surface is .22 px above its pivot. Keep it between the floor (10) and full line (13.82).
                pose.translate(0,(4.78+3.82*height)/16,0);
                var surface=models.getModel(SURFACE);
                if (surface!=models.getMissingModel()) drawPart(surface,pose,buffers,LightTexture.FULL_BRIGHT,1);
                if (full && remaining<=CairnMotion.POUR_TICKS) {
                    pose.translate(0,.22/16,0);
                    CairnLights.pour(pose,buffers,CairnMotion.fill(remaining,partial,0));
                }
            }
            pose.popPose();
        }
        if (awake && !circuit) {
            var ember = models.getModel(EMBER);
            for (int i=0;i<4;i++) {
                if (!data.getBoolean("cup_"+i) || now<data.getLong("pour_until_"+i)
                        || ember==models.getMissingModel()) continue;
                var d = HeartbloodCircle.cupPos(be,i).subtract(be.controllerPos());
                pose.pushPose();
                pose.mulPose(Axis.YP.rotation((float)(phase*Math.PI*2)));
                pose.translate(d.getX()*.875*(1-phase),2.03+.09*Math.sin(t*4+i*Math.PI/2)+phase*.9,d.getZ()*.875*(1-phase));
                pose.mulPose(Axis.YP.rotation((float)(3*t)));
                drawPart(ember,pose,buffers,glow,1);
                pose.popPose();
            }
        }
        if (star || phase>0) {
            var orbit = models.getModel(ORBIT);
            pose.translate(0,2.42+.1*Math.sin(3*t)+phase*.55,0);
            pose.mulPose(Axis.YP.rotation((float)(2*t+phase*2*Math.PI)));
            if (orbit!=models.getMissingModel()) drawPart(orbit,pose,buffers,glow,1.45f-phase*.6f);
        }
        pose.popPose();
    }

    private static void drawPart(BakedModel model, PoseStack pose, MultiBufferSource buffers, int light, float scale) {
        pose.pushPose();
        pose.scale(scale,scale,scale);
        pose.translate(-.5,-.5,-.5);
        Minecraft.getInstance().getBlockRenderer().getModelRenderer().renderModel(pose.last(),
                buffers.getBuffer(Sheets.cutoutBlockSheet()),null,model,1,1,1,light,OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }
}
