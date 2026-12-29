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
        super(Component.literal("Perks"));
        this.rows=rows;
    }
    private static final java.util.Map<String,net.minecraft.core.BlockPos> pins=new java.util.LinkedHashMap<>();
    static void register() {
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.RenderNameTagEvent e) -> {
            if(e.getEntity() instanceof net.minecraft.world.entity.player.Player p
                    && FieldSignals.covered(p,p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD),"hood"))
                e.setCanRender(net.neoforged.neoforge.common.util.TriState.FALSE);
        });
        com.cybersicilian.exile_core.map.MapLayers.register(new com.cybersicilian.exile_core.map.MapLayers.Layer() {
            public List<com.cybersicilian.exile_core.map.MapLayers.Mark> marks(com.cybersicilian.exile_core.map.MapLayers.View v) {
                var level=Minecraft.getInstance().level;
                if(level==null || !level.dimension().equals(v.dimension())) return List.of();
                var out=new java.util.ArrayList<com.cybersicilian.exile_core.map.MapLayers.Mark>();
                pins.forEach((key,b)->{
                    if(v.contains(b.getX(),b.getZ())) out.add(new com.cybersicilian.exile_core.map.MapLayers.Mark(
                            b.getX(),b.getZ(),0xfffbc461,new net.minecraft.world.item.ItemStack(switch(key) {
                                case "Pack" -> net.minecraft.world.item.Items.CHEST;
                                case "Cairn" -> net.minecraft.world.item.Items.COBBLESTONE;
                                default -> net.minecraft.world.item.Items.BELL;
                            }),Component.literal(key)));
                });
                return out;
            }
        });
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut e)->pins.clear());
        NeoForge.EVENT_BUS.addListener(PerkPicker::movement);
        NeoForge.EVENT_BUS.addListener(PerkPicker::scroll);
        NeoForge.EVENT_BUS.addListener(PerkPicker::grid);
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
                && (FightSync.clientHas("getting_ambushed.over_the_shoulder") || FightSync.clientHas("photography.self_portrait") && OddJobsWaveNinePerks.isCameraOrPhoto(mc.player.getMainHandItem()));
        if(show==front) return;
        front=show;
        if(show) previous=mc.options.getCameraType();
        mc.options.setCameraType(show?net.minecraft.client.CameraType.THIRD_PERSON_FRONT:previous);
    }
    private static void grid(net.neoforged.neoforge.client.event.RenderGuiEvent.Post e) {
        var mc=Minecraft.getInstance();
        if(mc.player==null || !FightSync.clientHas("photography.frame_up") || !OddJobsWaveNinePerks.isCameraOrPhoto(mc.player.getMainHandItem())) return;
        var g=e.getGuiGraphics();
        int w=g.guiWidth(),h=g.guiHeight();
        for(int i=1;i<=2;i++) {
            g.hLine(0,w,h*i/3,0x80ffffff);
            g.vLine(w*i/3,0,h,0x80ffffff);
        }
    }
    private static void scroll(InputEvent.MouseScrollingEvent e) {
        var p=Minecraft.getInstance().player;
        if(p!=null && p.isUsingItem() && p.getUseItem().getItem() instanceof net.minecraft.world.item.BowItem
                && FightSync.clientHas("archery.pick_the_shaft") && e.getScrollDeltaY()!=0) {
            e.setCanceled(true);
            PacketDistributor.sendToServer(new PerkAction.Request(e.getScrollDeltaY()>0?"next":"prev"));
        }
    }
    private static void movement(net.neoforged.neoforge.client.event.MovementInputUpdateEvent e) {
        var p=e.getEntity();
        var input=e.getInput();
        var v=p.getDeltaMovement();
        if(p.onGround()) {
            var floor=p.level().getBlockState(p.getOnPos());
            if(FightSync.clientHas("agility.handrail") && (floor.is(net.minecraft.tags.BlockTags.FENCES) || floor.is(net.minecraft.tags.BlockTags.WALLS))) {
                var center=p.getOnPos().getCenter();
                if(Math.abs(v.x)>Math.abs(v.z)) p.setDeltaMovement(v.x,v.y,(center.z-p.getZ())*.4);
                else p.setDeltaMovement((center.x-p.getX())*.4,v.y,v.z);
            }
            if(FightSync.clientHas("skating.snowplough") && input.shiftKeyDown && floor.is(net.minecraft.tags.BlockTags.ICE)
                    || FightSync.clientHas("agility.skid_stop") && input.forwardImpulse<=0 && v.horizontalDistanceSqr()>.02
                    && p.level().noCollision(p,p.getBoundingBox().move(v.x*2,-.2,v.z*2)))
                p.setDeltaMovement(0,v.y,0);
        }
        if(FightSync.clientHas("swimming.tread_water") && p.isInWater() && !p.isUnderWater() && !input.shiftKeyDown && v.y<0)
            p.setDeltaMovement(v.x,0,v.z);
    }
    static void open(List<String> rows) {
        if(rows.isEmpty()) return;
        if(rows.getFirst().equals("#pins")) {
            pins.clear();
            for(String row:rows.subList(1,rows.size())) {
                var parts=row.split(" ");
                pins.put(parts[0],net.minecraft.core.BlockPos.of(Long.parseLong(parts[1])));
            }
            return;
        }
        Minecraft mc=Minecraft.getInstance();
        if (mc.screen==null && mc.player!=null) mc.setScreen(new PerkPicker(rows));
    }
    @Override public boolean isPauseScreen() { return false; }
    @Override protected void init() {
        int count=Math.max(1,(height-50)/22);
        int pages=(rows.size()+count-1)/count;
        page=Math.min(page,pages-1);
        int y=(height-Math.min(rows.size(),count)*22)/2;
        for(int i=page*count;i<Math.min(rows.size(),(page+1)*count);i++,y+=22) {
            String[] fields=rows.get(i).split("\\n",3);
            String name=fields[0].substring(fields[0].indexOf('.')+1).replace('_',' ');
            addRenderableWidget(Button.builder(Component.literal(Character.toUpperCase(name.charAt(0))+name.substring(1)),b->{
                onClose();
                PacketDistributor.sendToServer(new PerkAction.Request(fields[0]));
            }).bounds(width/2-100,y,200,20).tooltip(Tooltip.create(Component.literal(
                    fields[1].isEmpty()?fields[2]:fields[1]+"\n"+fields[2]))).build());
        }
        if(pages>1) addRenderableWidget(Button.builder(Component.literal("›  "+(page+1)+" / "+pages),b->{
            page=(page+1)%pages; rebuildWidgets();
        }).bounds(width/2-40,y,80,20).build());
    }
}
