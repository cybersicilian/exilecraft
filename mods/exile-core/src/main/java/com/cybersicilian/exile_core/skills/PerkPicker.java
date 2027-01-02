package com.cybersicilian.exile_core.skills;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;

final class PerkPicker extends Screen {
    private final List<String> rows;
    private int page;
    private PerkPicker(List<String> rows) {
        super(Component.literal("Handwork, Perks and Feats"));
        this.rows=rows;
    }
    private static final java.util.Map<String,net.minecraft.core.BlockPos> pins=new java.util.LinkedHashMap<>();
    private static void flag(net.neoforged.neoforge.client.event.RenderLevelStageEvent e) {
        if (e.getStage() != net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.options.hideGui || mc.player == null) return;
        if (mc.player.isCrouching()) signal(e, "Cairn", "▲", 0xcc594221);
        signal(e, "Charge", "!", 0xcc9a1919);
        for (String key:pins.keySet()) if (key.startsWith("Tag·")) signal(e,key,"◆",0xcc733040);
    }

    private static void signal(net.neoforged.neoforge.client.event.RenderLevelStageEvent e,
                               String key, String symbol, int background) {
        var mc = Minecraft.getInstance();
        var pos = pins.get(key);
        if (pos == null || !mc.level.hasChunkAt(pos)) return;
        var offset = pos.getCenter().subtract(e.getCamera().getPosition());
        var pose = e.getPoseStack();
        pose.pushPose();
        pose.translate(offset.x, offset.y + 1.25, offset.z);
        pose.mulPose(e.getCamera().rotation());
        float size = (float)Math.clamp(offset.length() * .002, .025, .15);
        pose.scale(size, -size, size);
        var buffers = mc.renderBuffers().bufferSource();
        mc.font.drawInBatch(symbol, -mc.font.width(symbol)/2f, -5, 0xffffffff, false, pose.last().pose(), buffers,
                net.minecraft.client.gui.Font.DisplayMode.SEE_THROUGH, background,
                net.minecraft.client.renderer.LightTexture.FULL_BRIGHT);
        pose.popPose();
        buffers.endBatch();
    }

    static void register(net.neoforged.bus.api.IEventBus bus) {
        ThunderCount.register();
        bus.addListener(CampRenderer::register);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST,
                (net.neoforged.neoforge.client.event.ViewportEvent.ComputeCameraAngles e) -> {
            var p = Minecraft.getInstance().player;
            if (p != null && e.getCamera().getEntity() == p && HelmPerks.aboard(p) && FightSync.clientHas(HelmPerks.STEADY_DECK)
                    && !com.cybersicilian.exile_core.scene.client.SceneClient.active()
                    && !com.cybersicilian.exile_core.killcam.client.KillCamClient.active()
                    && !com.cybersicilian.exile_core.scene.client.DreamView.active()) e.setRoll(0);
        });
        NeoForge.EVENT_BUS.addListener(PerkPicker::flag);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.RenderPlayerEvent.Pre e) -> {
            if (ContainerHide.seated(e.getEntity())) e.setCanceled(true);
            else if (UnseenPerks.disguised(e.getEntity())) {
                e.setCanceled(true);
                var pose=e.getPoseStack();
                pose.pushPose();
                pose.translate(-.5,0,-.5);
                Minecraft.getInstance().getBlockRenderer().renderSingleBlock(
                        net.minecraft.world.level.block.Blocks.BARREL.defaultBlockState(),pose,e.getMultiBufferSource(),
                        e.getPackedLight(),net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY);
                pose.popPose();
            }
        });
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.RenderNameTagEvent e) -> {
            if(e.getEntity() instanceof net.minecraft.world.entity.player.Player p
                    && FieldSignals.covered(p,p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD),"hood"))
                e.setCanRender(net.neoforged.neoforge.common.util.TriState.FALSE);
        });
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST, true,
                (net.neoforged.neoforge.client.event.ViewportEvent.RenderFog e)->{
            if(e.getCamera().getEntity() instanceof net.minecraft.world.entity.player.Player p
                    && (com.cybersicilian.exile_core.character.Characters.has(p,"fog_walker")
                        || FightSync.clientHas(FeatSenses.CLEAR_STORM))
                    && e.getType()==net.minecraft.world.level.material.FogType.NONE) {
                float radius=Minecraft.getInstance().options.getEffectiveRenderDistance()*16;
                e.setNearPlaneDistance(radius*.9f); e.setFarPlaneDistance(radius); e.setCanceled(true);
            }
        });
        com.cybersicilian.exile_core.map.MapLayers.register(new com.cybersicilian.exile_core.map.MapLayers.Layer() {
            public List<com.cybersicilian.exile_core.map.MapLayers.Mark> marks(com.cybersicilian.exile_core.map.MapLayers.View v) {
                var level=Minecraft.getInstance().level;
                if(level==null || !level.dimension().equals(v.dimension())) return List.of();
                var out=new java.util.ArrayList<com.cybersicilian.exile_core.map.MapLayers.Mark>();
                pins.forEach((key,b)->{
                    if(v.contains(b.getX(),b.getZ())) out.add(new com.cybersicilian.exile_core.map.MapLayers.Mark(
                            b.getX(),b.getZ(),0xfffbc461,new net.minecraft.world.item.ItemStack(switch(key) {
                                case "Charge" -> net.minecraft.world.item.Items.RED_BANNER;
                                case "Pack" -> net.minecraft.world.item.Items.CHEST;
                                case "Cairn" -> net.minecraft.world.item.Items.COBBLESTONE;
                                case "Destination" -> net.minecraft.world.item.Items.MINECART;
                                case "Crossing" -> net.minecraft.world.item.Items.ENDER_PEARL;
                                default -> key.startsWith("Blaze·") ? net.minecraft.world.item.Items.FLINT
                                        : net.minecraft.world.item.Items.BELL;
                            }),Component.literal(key)));
                });
                return out;
            }
        });
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut e)->pins.clear());
        NeoForge.EVENT_BUS.addListener(PerkPicker::movement);
        NeoForge.EVENT_BUS.addListener(PerkPicker::scroll);
        NeoForge.EVENT_BUS.addListener(PerkPicker::view);
        NeoForge.EVENT_BUS.addListener((InputEvent.InteractionKeyMappingTriggered e) -> {
            if (e.isUseItem() && hasAltDown()) {
                e.setCanceled(true);
                e.setSwingHand(false);
                if (e.getHand()==net.minecraft.world.InteractionHand.MAIN_HAND)
                    PacketDistributor.sendToServer(new PerkAction.Request(""));
            }
        });
    }
    private static boolean front;
    private static net.minecraft.client.CameraType previous;
    private static void view(net.neoforged.neoforge.client.event.ClientTickEvent.Post event) {
        var mc=Minecraft.getInstance();
        boolean show=mc.screen==null && mc.player!=null && hasAltDown() && mc.options.keyPickItem.isDown()
                && (com.cybersicilian.exile_core.character.Characters.has(mc.player,"owl_neck") || FightSync.clientHas("getting_ambushed.over_the_shoulder") || FightSync.clientHas("photography.self_portrait") && OddJobsWaveNinePerks.lensOpen(mc.player));
        if(show==front) return;
        front=show;
        if(show) previous=mc.options.getCameraType();
        mc.options.setCameraType(show?net.minecraft.client.CameraType.THIRD_PERSON_FRONT:previous);
    }
    private static void scroll(InputEvent.MouseScrollingEvent e) {
        var p=Minecraft.getInstance().player;
        if(p!=null && p.isUsingItem() && p.getUseItem().getItem() instanceof net.minecraft.world.item.BowItem
                && FightSync.clientHas("archery.pick_the_shaft") && e.getScrollDeltaY()!=0) {
            e.setCanceled(true);
            PacketDistributor.sendToServer(new PerkAction.Request(e.getScrollDeltaY()>0?"next":"prev"));
        }
    }
    private static boolean jumpHeld;
    private static java.lang.ref.WeakReference<net.minecraft.world.entity.player.Player> sliding =
            new java.lang.ref.WeakReference<>(null);

    private static void movement(net.neoforged.neoforge.client.event.MovementInputUpdateEvent e) {
        var p=e.getEntity();
        var input=e.getInput();
        if (FightSync.clientHas("sprinting.slide")) {
            if (p.getForcedPose()==null) {
                p.setForcedPose(net.minecraft.world.entity.Pose.SWIMMING);
                sliding=new java.lang.ref.WeakReference<>(p);
            }
        } else if (sliding.get()==p) {
            if (p.getForcedPose()==net.minecraft.world.entity.Pose.SWIMMING) p.setForcedPose(null);
            sliding.clear();
        }
        boolean jump = Minecraft.getInstance().options.keyJump.isDown();
        if (jump && !jumpHeld && Minecraft.getInstance().screen == null) {
            boolean down = com.cybersicilian.exile_core.body.client.BodyClient.status.apply(p).downed() >= 0;
            if (down && (FightSync.clientHas("agility.kip_up") || FightSync.clientHas(GritPerks.LEAN)))
                PacketDistributor.sendToServer(new PerkAction.Request("kip_up"));
            else if (!down && !p.onGround() && input.shiftKeyDown && p.horizontalCollision
                    && FightSync.clientHas(MovePerks.AGILITY_WALL_KICK))
                PacketDistributor.sendToServer(new PerkAction.Request("wall_kick"));
            else if (!down && !p.onGround() && !input.shiftKeyDown && !p.isInWaterOrBubble() && !p.onClimbable()
                    && com.cybersicilian.exile_core.agility.AgilitySync.clientAllowed(
                        com.cybersicilian.exile.rules.agility.AgilityRules.Move.AIR_DASH))
                PacketDistributor.sendToServer(new PerkAction.Request("air_dash"));
        }
        jumpHeld = jump;
        var v=p.getDeltaMovement();
        if(p.onGround()) {
            // Input was already scaled for the previous crouched pose. Restore the first stride before
            // vanilla checks sprint eligibility, leaving hunger, blindness and headroom checks in place.
            if (p.isCrouching() && !p.isPassenger() && !p.isInWater() && input.up && !input.shiftKeyDown
                    && Minecraft.getInstance().options.keySprint.isDown()
                    && FightSync.clientHas(StancePerks.OFF_THE_BLOCKS)
                    && p.level().noCollision(p,p.getDimensions(net.minecraft.world.entity.Pose.STANDING)
                            .makeBoundingBox(p.position()).deflate(1.e-7))) {
                input.shiftKeyDown=false;
                input.forwardImpulse=input.down ? 0 : 1;
                input.leftImpulse=(input.left ? 1 : 0)-(input.right ? 1 : 0);
            }
            var floor=p.level().getBlockState(p.getOnPos());
            boolean rail=floor.is(net.minecraft.tags.BlockTags.FENCES) || floor.is(net.minecraft.tags.BlockTags.WALLS);
            if(rail && p.isSprinting() && FightSync.clientHas("agility.handrail")) {
                var under=p.getOnPos();
                var center=under.getCenter();
                // Follow the connected rail, ignoring lateral drift. Do not trap a jumping player on it.
                if(!input.jumping && v.horizontalDistanceSqr()>.001){
                    var dir=net.minecraft.core.Direction.getNearest(v.x,0,v.z);
                    var ahead=p.level().getBlockState(under.relative(dir));
                    double x=net.minecraft.util.Mth.clamp(center.x-p.getX(),-.16,.16);
                    double z=net.minecraft.util.Mth.clamp(center.z-p.getZ(),-.16,.16);
                    boolean connected=ahead.is(net.minecraft.tags.BlockTags.FENCES) || ahead.is(net.minecraft.tags.BlockTags.WALLS);
                    if(dir.getAxis()==net.minecraft.core.Direction.Axis.X) {
                        if(!connected && Math.abs(p.getX()+v.x-center.x)>.42)v=new net.minecraft.world.phys.Vec3(x,v.y,z);
                        else v=new net.minecraft.world.phys.Vec3(v.x,v.y,z);
                    } else if(!connected && Math.abs(p.getZ()+v.z-center.z)>.42)v=new net.minecraft.world.phys.Vec3(x,v.y,z);
                    else v=new net.minecraft.world.phys.Vec3(x,v.y,v.z);
                    p.setDeltaMovement(v);
                    input.leftImpulse=0;
                }
            }
            boolean skid=p.isSprinting() && !input.jumping && FightSync.clientHas("agility.skid_stop")
                    && v.horizontalDistanceSqr()>.02 && p.level().noCollision(p,p.getBoundingBox().move(v.x*2,-.65,v.z*2));
            if(skid || FightSync.clientHas("skating.snowplough") && input.shiftKeyDown && floor.is(net.minecraft.tags.BlockTags.ICE)) {
                p.setDeltaMovement(0,v.y,0);
                input.forwardImpulse=0;
                input.leftImpulse=0;
                if(skid)p.setSprinting(false);
            }
        }
        if(FightSync.clientHas("swimming.tread_water") && p.isInWater() && !p.isUnderWater()
                && !p.isPassenger() && !input.shiftKeyDown && v.horizontalDistanceSqr()<.01 && v.y<0)
            p.setDeltaMovement(v.x,0,v.z);
    }
    static void open(List<String> rows) {
        if(rows.isEmpty()) return;
        if (rows.getFirst().equals("#missing") && rows.size() == 2) {
            var id = net.minecraft.resources.ResourceLocation.tryParse(rows.get(1));
            if (id != null && Minecraft.getInstance().screen == null)
                net.minecraft.core.registries.BuiltInRegistries.ITEM.getOptional(id).ifPresent(item -> {
                    var open = com.cybersicilian.exile_core.ledger.client.LedgerRecipes.making(item.getDefaultInstance());
                    if (open != null) open.run();
                });
            return;
        }
        if(rows.getFirst().equals("#pins")) {
            pins.clear();
            for(String row:rows.subList(1,rows.size())) {
                int split=row.lastIndexOf(' ');
                pins.put(row.substring(0,split),net.minecraft.core.BlockPos.of(Long.parseLong(row.substring(split+1))));
            }
            return;
        }
        Minecraft mc=Minecraft.getInstance();
        if (mc.screen==null && mc.player!=null) mc.setScreen(new PerkPicker(rows));
    }
    @Override public boolean isPauseScreen() { return false; }
    private record Icon(String sprite,int x,int y) {}
    private final java.util.List<Icon> icons=new java.util.ArrayList<>();
    private int pages;
    private void turn(int step) {
        page=Math.floorMod(page+step,pages);
        rebuildWidgets();
    }
    @Override public boolean mouseScrolled(double x,double y,double horizontal,double vertical) {
        if(pages<=1||vertical==0)return super.mouseScrolled(x,y,horizontal,vertical);
        turn(vertical>0?-1:1);
        return true;
    }
    @Override public void render(net.minecraft.client.gui.GuiGraphics g,int x,int y,float partial) {
        super.render(g,x,y,partial);
        for(var icon:icons)com.cybersicilian.exile_core.ledger.client.LedgerInk.perk(g,icon.sprite(),icon.x(),icon.y());
    }
    @Override protected void init() {
        icons.clear();
        int count=Math.max(1,(height-46)/22);
        pages=(rows.size()+count-1)/count;
        page=Math.min(page,pages-1);
        int first=page*count, last=Math.min(rows.size(),first+count);
        int y=(height-(last-first)*22-(pages>1?22:0))/2;
        int span=Math.min(width-34,218),left=(width-span+20)/2;
        for(int i=first;i<last;i++,y+=22) {
            String[] fields=rows.get(i).split("\n",4);
            String id=fields[0];
            String base=id.substring(id.indexOf('.')+1);
            if (fields.length != 4) continue;
            String name=fields[1];
            icons.add(new Icon(id.startsWith(HoardStock.LOT)?OddJobsWaveFivePerks.BULK_LOT:
                    id.startsWith(CounterCredit.PREFIX)?"borrower":
                    id.startsWith(Moonsworn.ACCEPT)?WerewolfHunt.MOONSWORN:
                    id.startsWith(RescueLine.PREFIX)?HelmPerks.MAN_OVERBOARD:
                    id.startsWith("hats.mad_hatter.")?"hats.mad_hatter":id.startsWith("feast.")?"cooking.feastmaker":id.startsWith("feat.")?base:id,left-19,y+2));
            String help=fields[2].isEmpty()?fields[3]:fields[2]+"\n"+fields[3];
            addRenderableWidget(Button.builder(Component.literal(name),b->{
                onClose();
                PacketDistributor.sendToServer(new PerkAction.Request(id));
            }).bounds(left,y,span,20).tooltip(Tooltip.create(Component.literal(help))).build());
        }
        if(pages>1) {
            addRenderableWidget(Button.builder(Component.literal("‹"),b->turn(-1))
                .bounds(width/2-54,y,26,20).tooltip(Tooltip.create(Component.literal("Previous Page"))).build());
            var number=Button.builder(Component.literal((page+1)+" / "+pages),b->{})
                .bounds(width/2-26,y,52,20).build();
            number.active=false;
            addRenderableWidget(number);
            addRenderableWidget(Button.builder(Component.literal("›"),b->turn(1))
                .bounds(width/2+28,y,26,20).tooltip(Tooltip.create(Component.literal("Next Page"))).build());
        }
    }
}
