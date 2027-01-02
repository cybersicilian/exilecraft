package com.cybersicilian.exile_core.ui.client.machine;

import com.cybersicilian.exile_core.multiblock.form.FormedParts;
import com.cybersicilian.exile_core.multiblock.panel.PanelWall;
import com.cybersicilian.exile_core.multiblock.panel.MachinePlates;
import com.cybersicilian.exile_core.multiblock.panel.PanelShape;
import com.cybersicilian.exile_core.multiblock.panel.PanelKnowledge;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.multiblock.panel.MachinePlates.Plate;
import com.cybersicilian.exile_core.multiblock.panel.PlateSight;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderHighlightEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * One first-person sightline. The camera only steers the pointer. Each command is checked against
 * the server player's own aim on the same machine. The item in hand still uses the world normally
 * unless the player deliberately holds the inspection modifier. Opening a screen drops the grip.
 */
final class PlateOperator {
    private static PlateOperator current;
    private static int sequence;
    private static boolean held;
    record Opening(ClientLevel level,BlockPos origin,PanelWall.Tile tile,long time) {}
    private static Opening opening;

    // A presentation hint only. The server still decides whether a screen opens at all.
    static WallView opened(Minecraft mc,BlockPos origin) {
        var hint=opening;
        opening=null;
        if (hint==null || mc.level!=hint.level || !origin.equals(hint.origin)
                || Util.getMillis()-hint.time>2500 || !hint.tile.shape().joined()) return null;
        var master=FormedParts.loadedMaster(mc.level,origin).orElse(null);
        if (master==null) return null;
        var tiles=PanelWall.tiles(master);
        if (!tiles.contains(hint.tile)) return null;
        var plate=MachinePlates.of(master.data()).orElse(null);
        return plate==null?null:new WallView(WallView.group(tiles,hint.tile),plate);
    }

    private static boolean openWall(Minecraft mc) {
        opening=null;
        if (mc.level==null || mc.player==null || !mc.player.getMainHandItem().isEmpty()
                || !(mc.hitResult instanceof BlockHitResult hit) || hit.getType()!=HitResult.Type.BLOCK) return false;
        var master=FormedParts.loadedMaster(mc.level,hit.getBlockPos()).orElse(null);
        if (master==null || master.frameOffsets().isEmpty()) return false;
        var origin=master.controllerPos();
        var tile=PanelWall.find(PanelWall.tiles(master),hit.getBlockPos().subtract(origin),hit.getDirection());
        // Single plates handle their own tabs first. An unclaimed hit still opens the cabinet.
        if (tile==null || !tile.shape().joined() || tile.operator() && Screen.hasAltDown()) return false;
        opening=new Opening(mc.level,origin,tile,Util.getMillis());
        return true;
    }

    private static double zoom=1;
    private static long lastZoom;

    final ClientLevel level;
    final BlockPos origin,cell;
    final int session;
    private Plate plate;
    private final PanelShape placement;
    private long seen;
    private int refresh;
    private PlateDesk desk;
    private double x,y;

    private PlateOperator(ClientLevel level,BlockPos origin,Plate plate,PanelShape placement) {
        this.placement=placement;
        this.level=level;
        this.origin=origin.immutable();
        cell=origin.offset(plate.control()).immutable();
        if (++sequence==0) sequence=1;
        session=sequence;
        this.plate=plate;
    }

    /** Carry a service tab through vanilla block use only for this same client, level and controller. */
    static MachinePage selected(Minecraft mc,BlockPos origin) {
        var t=current;
        if (t==null || t.level!=mc.level || !t.origin.equals(origin) || t.desk==null
                || t.desk.book()!=InstrumentAssets.current()) return MachinePage.WORK;
        return t.desk.page();
    }

    static void install() {
        var bus=NeoForge.EVENT_BUS;
        PlateSight.onSight=PlateOperator::receive;
        bus.addListener((ClientPlayerNetworkEvent.LoggingOut e)->{
            leave();
            held=false;
            zoom=1;
            opening=null;
            PanelKnowledge.clear();
            WallDesks.clear();
            InstrumentFocus.clear();
        });
        bus.addListener((ClientTickEvent.Post e)->tick());
        bus.addListener(PlateOperator::use);
        bus.addListener(PlateOperator::turn);
        bus.addListener(PlateOperator::focus);
        bus.addListener(InstrumentFocus::render);
        bus.addListener((RenderHighlightEvent.Block e)-> {
            if (current!=null && current.desk!=null && current.cell.equals(e.getTarget().getBlockPos())
                    && current.aligned(Minecraft.getInstance())) e.setCanceled(true);
        });
    }

    private static boolean eligible(Minecraft mc) {
        return mc.level!=null && mc.player!=null && mc.screen==null && !mc.options.hideGui
                && mc.options.getCameraType().isFirstPerson() && mc.getCameraEntity()==mc.player
                && mc.player.isAlive() && !mc.player.isSpectator() && !mc.player.isShiftKeyDown()
                && mc.getConnection()!=null && mc.getConnection().hasChannel(PlateSight.Request.TYPE);
    }

    private static boolean hits(Minecraft mc,BlockPos cell,Plate plate) {
        return mc.hitResult instanceof BlockHitResult block && block.getType()==HitResult.Type.BLOCK
                && block.getBlockPos().equals(cell) && block.getDirection()==plate.face();
    }

    private boolean aligned(Minecraft mc) {
        if (mc.level!=level || !eligible(mc) || !hits(mc,cell,plate)) return false;
        var camera=mc.gameRenderer.getMainCamera();
        var relative=camera.getPosition().subtract(Vec3.atCenterOf(cell));
        boolean single=PanelWall.single(placement);
        var eye=PanelWall.plateSpace(placement==null?relative:PanelWall.localEye(relative,plate.face()),single);
        var ray=PanelWall.plateSpace(new Vec3(camera.getLookVector()),single);
        // Hover the projected controls, falling back to their face around the bezel.
        var shell=desk==null?InstrumentAssets.current().housing().select(plate.era(),
                InstrumentAssets.resolve(InstrumentAssets.current(),mc,origin,plate.glance().title()).id()):desk.shell();
        var aim=plate.aim(eye,ray,shell.pick()).orElseGet(()->plate.aim(eye,ray,shell.offset()).orElse(null));
        if(desk!=null) aim=desk.contacts.through(plate,eye,ray,aim,desk.gripped());
        if (aim==null) return false;
        x=aim.u()*PlateFrame.W;
        y=aim.v()*PlateFrame.height(placement);
        return true;
    }

    /** Called only from a rendered plate, including plates on ordinary blocks and inset worktops. */
    static PlateOperator target(Minecraft mc,BlockPos origin,Plate plate) {
        return target(mc,origin,plate,null);
    }

    private boolean sameIsland(PanelShape next) {
        return placement==null ? next==null : next!=null && placement.console()==next.console() && placement.cells().equals(next.cells());
    }

    static PlateOperator target(Minecraft mc,BlockPos origin,Plate plate,PanelShape shape) {
        if (!eligible(mc) || !hits(mc,origin.offset(plate.control()),plate)) return null;
        var next=current;
        if (next==null || mc.level!=next.level || !next.origin.equals(origin)
                || !next.plate.control().equals(plate.control()) || next.plate.face()!=plate.face()
                || !next.sameIsland(shape) || !next.plate.mount().equals(plate.mount()))
            next=new PlateOperator(mc.level,origin,plate,shape);
        next.plate=plate;
        if (!next.aligned(mc)) return null;
        if (next!=current) { leave();current=next; }
        next.seen=Util.getMillis();
        return next.desk!=null && next.desk.book()==InstrumentAssets.current()?next:null;
    }

    void render(WorldInk ink) {
        if (desk.gripped() && Minecraft.getInstance().options.keyUse.isDown())
            desk.drag(x,y,false,Screen.hasControlDown());
        desk.draw(ink,x,y);
    }

    private static void leave() {
        if (current==null) return;
        if (current.desk!=null) current.desk.cancel();
        current=null;
        PlateSight.clear();
    }

    private static void tick() {
        var mc=Minecraft.getInstance();
        var t=current;
        InstrumentFocus.tick(mc);
        boolean down=mc.options.keyUse.isDown();
        if (!down) held=false;
        if (opening!=null && (mc.level!=opening.level || Util.getMillis()-opening.time>2500)) opening=null;
        if (t==null) return;
        if (Util.getMillis()-t.seen>550 || !t.aligned(mc)
                || t.desk!=null && t.desk.book()!=InstrumentAssets.current()) {
            leave();
            return;
        }
        if (t.desk!=null && t.desk.gripped()) {
            if (canTouch(mc)) t.desk.drag(t.x,t.y,!down,Screen.hasControlDown());
            else t.desk.cancel();
        }
        if (--t.refresh<=0) {
            t.send(new MachinePanels.Act(t.origin,PlateSight.LOOK,"",0));
            t.refresh=PlateSight.PERIOD;
        }
    }

    private void send(MachinePanels.Act command) {
        if (this==current && origin.equals(command.at()) && aligned(Minecraft.getInstance()))
            PacketDistributor.sendToServer(new PlateSight.Request(session,command));
    }

    static boolean operating(ClientLevel level,BlockPos origin) {
        return current!=null && current.level==level && current.origin.equals(origin) && current.desk!=null;
    }

    static void play(ClientLevel level,BlockPos at,InstrumentBook.Clip clip) {
        play(level,Vec3.atCenterOf(at),clip);
    }

    static void play(ClientLevel level,Vec3 at,InstrumentBook.Clip clip) {
        if (clip.volume()>0)
            BuiltInRegistries.SOUND_EVENT.getOptional(ResourceLocation.parse(clip.sound())).ifPresent(sound ->
                    level.playLocalSound(at.x,at.y,at.z,sound,SoundSource.BLOCKS,clip.volume(),clip.pitch(),false));
    }

    private static void receive(Integer session,MachinePanel panel) {
        var mc=Minecraft.getInstance();
        var t=current;
        if (t==null || t.session!=session) return;
        if (panel==null || !t.origin.equals(panel.at()) || !t.aligned(mc)) { leave();return; }
        var book=InstrumentAssets.current();
        if (t.desk==null || t.desk.book()!=book) {
            var motion=new InstrumentMotion(book,InstrumentAssets.resolve(book,mc,panel),panel,
                    Util.getMillis(),s->play(t.level,t.plate.soundPosition(t.cell),s));
            t.desk=new PlateDesk(panel,motion,new MachineModel(),Util::getMillis,t::send,t.placement);
            t.desk.approach(t.placement);
            if (t.placement!=null && !t.placement.joined())
                WallDesks.approach(t.level,t.origin,t.plate,t.desk);
        } else t.desk.observe(panel);
    }

    private static boolean canTouch(Minecraft mc) {
        return mc.player!=null && (mc.player.getMainHandItem().isEmpty() || Screen.hasAltDown());
    }
    private static void use(InputEvent.InteractionKeyMappingTriggered e) {
        if (!e.isUseItem()) return;
        var mc=Minecraft.getInstance();
        var t=current;
        if (!held) {
            if (e.getHand()!=InteractionHand.MAIN_HAND || openWall(mc) || t==null || t.desk==null
                    || t.desk.book()!=InstrumentAssets.current()
                    || !canTouch(mc) || !t.aligned(mc) || !t.desk.press(t.x,t.y)) return;
            held=true;
        }
        // Suppress the off-hand attempt and vanilla's held-use repeats until the same press ends.
        e.setSwingHand(false);
        e.setCanceled(true);
    }
    private static void turn(InputEvent.MouseScrollingEvent e) {
        var t=current;
        if (t==null || t.desk==null || t.desk.book()!=InstrumentAssets.current()
                || !Screen.hasAltDown() || e.getScrollDeltaY()==0
                || !t.aligned(Minecraft.getInstance())) return;
        if (t.desk.wheel(t.x,t.y,e.getScrollDeltaY()>0?1:-1,Screen.hasControlDown())) e.setCanceled(true);
    }
    private static void focus(ViewportEvent.ComputeFov e) {
        if (!e.usedConfiguredFov()) return;
        var t=current;
        boolean looking=t!=null && t.desk!=null && Screen.hasAltDown() && t.aligned(Minecraft.getInstance());
        double goal=looking?t.desk.book().world().zoom():1;
        long now=Util.getMillis();
        double dt=Math.clamp(now-lastZoom,0,90);
        lastZoom=now;
        zoom+=(goal-zoom)*(1-Math.exp(-dt/62));
        if (Math.abs(zoom-goal)<.001) zoom=goal;
        if (zoom<1) e.setFOV(e.getFOV()*zoom);
    }
}
