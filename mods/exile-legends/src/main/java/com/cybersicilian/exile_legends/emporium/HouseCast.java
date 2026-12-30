package com.cybersicilian.exile_legends.emporium;

import com.cybersicilian.exile_core.scene.client.SceneClient;
import com.cybersicilian.exile_core.sky.client.ClientSky;
import com.cybersicilian.exile_legends.delve.DelvePlots;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Render-only actors. No level insertion, entity AI, pathfinding, loot, trades or discoverable map markers. */
final class HouseCast {
    private static CompoundTag view = new CompoundTag();
    private static Docket stage;
    private static final Map<EntityType<?>,Entity> MODELS = new HashMap<>();
    private static final Map<ItemLike,ItemStack> ITEMS = new HashMap<>();
    private static ClientLevel last;
    private static BlockPos cameo;
    private static boolean scene;
    private static long site = Long.MIN_VALUE;
    private final Minecraft mc;
    final PoseStack pose;
    private final MultiBufferSource.BufferSource buffers;
    final double time;

    static void init() {
        HouseView.receive = message -> {
            view=message.state();
            stage=view.contains("stage") ? Docket.read(view.getCompound("stage")) : null;
        };
        ClientSky.moonHidden = HouseCast::dark;
        var bus=NeoForge.EVENT_BUS;
        bus.addListener((ClientPlayerNetworkEvent.LoggingOut e)->{
            view=new CompoundTag(); stage=null;
            clear(null);
        });
        bus.addListener((RenderGuiEvent.Pre e)->{
            if (dark()) {
                var g=e.getGuiGraphics();
                g.fill(0,0,g.guiWidth(),g.guiHeight(),0x58030618);
            }
        });
        bus.addListener(HouseCast::render);
    }
    static void caption(RenderGuiEvent.Post event) {
        var p=Minecraft.getInstance().player;
        if (stage==null || p==null || !HouseStages.inside(stage,p.blockPosition())) return;
        if (stage.farewell()) HouseClient.caption(event,"Flamingo","“"+Docket.LAST_WORD+"”");
        else if (stage.q==0 && stage.step==1)
            HouseClient.caption(event,"",Motions.CLAIMANTS.get(stage.claimant()));
    }
    private static void clear(ClientLevel level) {
        MODELS.clear(); last=level; scene=false; site=Long.MIN_VALUE; cameo=null;
    }
    private static boolean dark() {
        var level=Minecraft.getInstance().level;
        return view.getBoolean("sold") && level!=null && level.dimension()==Level.OVERWORLD && Minecraft.getInstance().player!=null
                && com.cybersicilian.exile_core.sky.LocalSky.isNightAt(level,Minecraft.getInstance().player.blockPosition());
    }

    private HouseCast(Minecraft mc, RenderLevelStageEvent event) {
        this.mc=mc;
        pose=event.getPoseStack();
        buffers=mc.renderBuffers().bufferSource();
        time=mc.level.getGameTime()+event.getPartialTick().getGameTimeDeltaPartialTick(false);
    }
    private static void render(RenderLevelStageEvent e) {
        if (e.getStage()!=RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES) return;
        var mc=Minecraft.getInstance();
        if (mc.level==null || mc.player==null) return;
        if (last!=mc.level) clear(mc.level);
        Vec3 camera=e.getCamera().getPosition();
        boolean house=mc.level.dimension()==HouseOfBoul.LEVEL;
        if (!house) incidental(camera,mc);
        if (view.isEmpty() && cameo==null) return;
        var r=new HouseCast(mc,e);
        r.pose.pushPose();
        r.pose.translate(-camera.x,-camera.y,-camera.z);
        if (house && view.contains("orrery") && BoulCity.inside(mc.player.blockPosition())) {
            Vec3 centre=Vec3.atBottomCenterOf(BoulCity.CENTRE.above());
            r.pose.translate(centre.x,centre.y,centre.z);
            BoulSkyline.draw(r,view.getCompound("orrery"),camera.subtract(centre),view.getLong("arrival"));
            WardDecor.street(r,view,camera.subtract(centre));
        } else if (house && view.contains("ward")) {
            var room=WardRooms.at(mc.player.blockPosition());
            if (room!=null && room.ward.name().equals(view.getString("ward"))) {
                var origin=Vec3.atBottomCenterOf(room.base.above());
                r.pose.translate(origin.x,origin.y,origin.z);
                new WardDecor(r,view).draw(room,camera.subtract(origin));
            }
        } else if (house && view.getBoolean("stores") && BoulCity.inWarehouse(mc.player.blockPosition())) {
            var counter=BoulCity.COUNTER;
            r.board("The Exchange",counter.getX()+.5,counter.getY()+1.45,counter.getZ()+.5,2.6);
        } else if (house && stage!=null && HouseStages.inside(stage,mc.player.blockPosition())) {
            var base=HouseStages.base(stage);
            r.pose.translate(base.getX()+.5,base.getY()+1,base.getZ()+.5);
            Vec3 offset=Vec3.atBottomCenterOf(base.above());
            Vec3 robe=new Vec3(view.getDouble("x"),view.getDouble("y"),view.getDouble("z")).subtract(offset);
            double elapsed=Math.clamp(r.time-view.getLong("at"),0,8);
            new HouseScenes(r,stage,stage.clock+elapsed).draw(mc.player.position().subtract(offset),robe);
        } else if (!house) {
            if (cameo!=null) r.bird(cameo.getX()+.5,cameo.getY(),cameo.getZ()+.5,1);
            if (view.getBoolean("orbit") && !mc.player.isSpectator()) {
                double a=r.time*.033;
                Vec3 p=mc.player.position();
                r.moon(p.x+1.65*Math.cos(a),p.y+1.58+.36*Math.sin(2*a),p.z+1.65*Math.sin(a),.44F);
            }
            if (view.contains("pond") && mc.level.dimension()==Level.OVERWORLD) {
                var bank=BlockPos.of(view.getLong("pond"));
                if (bank.closerToCenterThan(camera,96)) {
                    r.pose.translate(bank.getX()+.5,bank.getY()+1,bank.getZ()+.5);
                    r.actor(EntityType.VILLAGER,0,0,0,0,1);
                    for (int i=0;i<4;i++) r.actor(EntityType.CHICKEN,.8*Math.sin(i*2),.15*Math.abs(Math.sin(r.time*.2+i)),.8*Math.cos(i*2),90*i,1);
                    if (dark()) r.moon(0,3.66,0,3.3F);
                }
            }
        }
        r.pose.popPose();
        r.buffers.endBatch();
    }

    // Choose a fixed ledge once per scene or ruin. Never place the shop-attracting block.
    private static void incidental(Vec3 camera, Minecraft mc) {
        boolean active=SceneClient.active();
        long cell=mc.level.dimension()==DelvePlots.DIMENSION
                ? BlockPos.asLong((int)Math.floor(camera.x/DelvePlots.CELL),1,(int)Math.floor(camera.z/DelvePlots.CELL)) : Long.MIN_VALUE;
        if (scene==active && site==cell) return;
        scene=active; site=cell; cameo=null;
        if (active ? Math.floorMod(mc.level.getGameTime(),19)!=0 : cell==Long.MIN_VALUE || Math.floorMod(cell,13)!=0) return;
        Vec3 sight=new Vec3(mc.gameRenderer.getMainCamera().getLookVector()).multiply(1,0,1).normalize();
        BlockPos focus=BlockPos.containing(camera.add(sight.scale(active ? 10 : 4)).add(-sight.z*3,0,sight.x*3));
        for (var p : BlockPos.withinManhattan(focus,2,5,2)) {
            if (mc.level.isEmptyBlock(p) && mc.level.getBlockState(p.below()).isFaceSturdy(mc.level,p.below(),net.minecraft.core.Direction.UP)) {
                cameo=p.immutable(); return;
            }
        }
    }
    void board(String title,double x,double y,double z,double width) {
        pose.pushPose();
        pose.translate(x,y,z);
        pose.mulPose(mc.getEntityRenderDispatcher().cameraOrientation());
        int length=mc.font.width(title);
        float scale=(float)Math.min(.03,width/Math.max(1,length));
        pose.scale(-scale,-scale,scale);
        mc.font.drawInBatch(title,-length*.5F,-4,0xfff0c677,false,pose.last().pose(),buffers,
                net.minecraft.client.gui.Font.DisplayMode.NORMAL,0xf0221724,LightTexture.FULL_BRIGHT);
        pose.popPose();
    }
    void bird(double x,double y,double z,double size) {
        prop(EmporiumInit.LAWN_FLAMINGO_ITEM.get(),x,y+.48*size,z,size*1.6,-25);
    }
    void actor(EntityType<?> type,double x,double y,double z,float yaw,double size) {
        var entity=MODELS.computeIfAbsent(type,t->t.create(mc.level));
        if (entity==null) return;
        entity.tickCount=(int)time;
        entity.yRotO=yaw;
        entity.setYRot(yaw);
        if (entity instanceof Mob m) {
            m.yBodyRotO=m.yBodyRot=yaw;
            m.yHeadRotO=m.yHeadRot=yaw;
        }
        pose.pushPose();
        pose.translate(x,y,z);
        float s=(float)size;
        pose.scale(s,s,s);
        mc.getEntityRenderDispatcher().getRenderer(entity).render(entity,yaw,(float)(time%1),pose,buffers,LightTexture.FULL_BRIGHT);
        pose.popPose();
    }
    void box(Block material,double x,double y,double z,double w,double h,double depth) {
        pose.pushPose();
        pose.translate(x-w/2,y,z-depth/2);
        pose.scale((float)w,(float)h,(float)depth);
        mc.getBlockRenderer().renderSingleBlock(material.defaultBlockState(),pose,buffers,LightTexture.FULL_BRIGHT,OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }
    void prop(ItemLike item,double x,double y,double z,double scale,double yaw) {
        prop(ITEMS.computeIfAbsent(item,ItemStack::new),x,y,z,scale,yaw);
    }
    void prop(ItemStack item,double x,double y,double z,double scale,double yaw) {
        pose.pushPose();
        pose.translate(x,y,z);
        pose.mulPose(Axis.YP.rotationDegrees((float)yaw));
        pose.scale((float)scale,(float)scale,(float)scale);
        mc.getItemRenderer().renderStatic(item,ItemDisplayContext.FIXED,LightTexture.FULL_BRIGHT,OverlayTexture.NO_OVERLAY,pose,buffers,mc.level,0);
        pose.popPose();
    }
    private void moon(double x,double y,double z,float size) {
        pose.pushPose();
        pose.translate(x,y,z);
        pose.mulPose(mc.getEntityRenderDispatcher().cameraOrientation());
        var material=RenderType.entityTranslucentEmissive(ResourceLocation.withDefaultNamespace("textures/environment/moon_phases.png"));
        var out=buffers.getBuffer(material);
        for (int i=0;i<4;i++) {
            float u=i==0 || i==3 ? 0 : 1, v=i<2 ? 1 : 0;
            out.addVertex(pose.last(),(u-.5F)*size,(.5F-v)*size,0).setColor(255,255,255,255)
                    .setUv(u*.25F,v*.5F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT)
                    .setNormal(pose.last(),0,0,1);
        }
        pose.popPose();
    }
}
