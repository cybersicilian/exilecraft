package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile_command.logic.ScreenRect;
import com.cybersicilian.exile_command.net.CommandNetwork;
import com.cybersicilian.exile_command.net.UnitState;
import com.cybersicilian.exile_command.logic.Territory;
import com.cybersicilian.exile_command.order.Lookout;
import com.cybersicilian.exile_command.order.Sight;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/**
 * The tactical view at a command post. A screen, so it owns the mouse and keys while open and claims no key
 * binding: {@link TacticalInput} handles them, {@link RosterPanel} is the Tab table. Only units the commander can
 * see from the post are drawn or selectable, and the land it can't see is covered ({@link FogOfWar}). The camera
 * hangs over the town ({@link TacticalView}): arrows, the screen edges or a middle drag pan, Q/E or a right drag
 * turn, W/S tilt, scroll zooms.
 */
public final class TacticalScreen extends Screen {
    /** Pan speed: the camera's height in blocks per second. */
    private static final double PAN = 1.2;
    private static final int SELECTED = 0xFF55FF55, OTHERS = 0xFFFFA040, PATH = 0xC07FD4FF, ALERT = 0xFFFF4040;

    final BlockPos post;
    final int range;
    final boolean planning;
    /** The town's land: orders stop at its edge, which {@link TerritoryLayer} draws. */
    final Territory land;
    private final Map<BlockPos, Boolean> seenGround = new HashMap<>();
    @Nullable private Lookout lookout;

    /** A preview uses the same eye and post limits as the current fog. Never the overhead camera. */
    @Nullable Lookout lookout() { return lookout; }

    /** One block-face test per endpoint and tick even at high frame rates. */
    boolean seesGround(BlockPos at) {
        var level = Minecraft.getInstance().level;
        var view = lookout;
        return level != null && view != null && seenGround.computeIfAbsent(at.immutable(),
                p -> level.hasChunkAt(p) && view.reachesBlock(level, p.below()));
    }

    // The charter can inspect residents who are not enlisted. Keep this out of military selection.
    private final Map<java.util.UUID, Boolean> residentSight = new HashMap<>();
    private final Map<java.util.UUID, Boolean> cameraSight = new HashMap<>();
    private Vec3 pinCamera=Vec3.ZERO;

    @Nullable double[] projectResident(com.cybersicilian.exile_command.net.WorkDirectory.Face face, boolean recheck) {
        var mc=Minecraft.getInstance();
        var view=lookout();
        if (!planning || view==null || mc.level==null || mc.player==null) return null;
        if (!(mc.level.getEntity(face.person().entity()) instanceof PathfinderMob e)
                || !face.worker().equals(e.getUUID()) || !e.isAlive() || e.isInvisibleTo(mc.player)) return null;
        var p=TacticalView.project(e.position().add(0,e.getBbHeight()+.12,0),width,height);
        if (p==null || p[0]<0 || p[0]>=ground.mapWidth() || p[1]<0 || p[1]>=height) return null;
        var camera=TacticalView.camera();
        if (!camera.equals(pinCamera)) { cameraSight.clear(); pinCamera=camera; }
        if (recheck) { residentSight.remove(face.worker()); cameraSight.remove(face.worker()); }
        if (!residentSight.computeIfAbsent(face.worker(), id -> view.sees(mc.level,e))) return null;
        if (!cameraSight.computeIfAbsent(face.worker(), id -> CameraSight.visible(camera,e.getEyePosition(),
                mc.level::hasChunk,(from,to)->Sight.clear(mc.level,from,to)))) return null;
        return p;
    }

    /** A held bench may be across town while its worker fetches supplies. Only label a visible visit. */
    boolean atStation(com.cybersicilian.exile_command.net.WorkDirectory.Face face, BlockPos at) {
        var mc=Minecraft.getInstance();
        var view=lookout();
        if (!planning || mc.level==null || mc.player==null || view==null || !mc.level.hasChunkAt(at)
                || !FogOfWar.sees(at) || mc.level.getBlockState(at).isAir()) return false;
        if (!(mc.level.getEntity(face.person().entity()) instanceof PathfinderMob mob)
                || !face.worker().equals(mob.getUUID()) || !mob.isAlive() || mob.isInvisibleTo(mc.player)) return false;
        return mob.distanceToSqr(Vec3.atCenterOf(at))<=16 && view.reachesBlock(mc.level,at);
    }

    final List<PathfinderMob> inSight = new ArrayList<>();
    final Set<Integer> selected = new LinkedHashSet<>();
    final TacticalInput input = new TacticalInput(this);
    final RosterPanel roster = new RosterPanel(this);
    /** The plan table (C): blocks from the stores, planned as walls for the menders to raise. */
    final PlanTool plans = new PlanTool(this);
    /** The district tray (K): paint the town's districts (#2442). */
    final DistrictTray districts = new DistrictTray(this);
    /** The prep list and the alarm pegs (#1908, #1922), down the right side. */
    final PrepList prep = new PrepList(this);
    /** A turret's card, opened by clicking the turret (#1924). */
    final TurretCard card = new TurretCard(this);
    /** The guard posts layer and the posts tool (#1923). */
    final WatchTool watch = new WatchTool(this);
    /** The strategy bar: the layers, the posts tool and the town's watch (#1923). */
    final LayerBar layers = new LayerBar(this);
    final TownGround ground = new TownGround(this);
    /** Trade orders (M): the town's goods and the keep levels it holds back from trade (#1926). */
    final TradePage trade = new TradePage(this);
    /** Town page (O): treasury, people, mood, safety, tier, goods chain, rooms/stores and stations (#753). */
    final TownPage townPage = new TownPage(this);
    /** Buildings as plans (N): the town's templates, stamped on the ground for its builders (#1925). */
    final StampTray stamps = new StampTray(this);
    private boolean fromServer;
    /** The press went to the roster, so its release isn't a click in the world. */
    private boolean panelPress;
    private int ticks;
    private long lastFrame = Util.getMillis();
    @Nullable private Vec3 mark;
    private int markColor;
    private long markAt;
    @Nullable private Component toast;
    private long toastAt;

    private TacticalScreen(BlockPos post, int range, Territory land, boolean planning) {
        super(Component.translatable("screen.exile_command.tactical"));
        this.post = post;
        this.range = range;
        this.land = land;
        this.planning = planning;
    }

    public static void open(BlockPos post, int range, Territory land) {
        open(post, range, land, false);
    }

    public static void open(BlockPos post, int range, Territory land, boolean planning) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        TacticalView.begin(post, range, mc.player.getYRot(), planning);
        FogOfWar.begin(post, range);
        TerritoryLayer.begin(land);
        var screen = new TacticalScreen(post, range, land, planning);
        mc.setScreen(screen);
        if (planning) screen.townPage.camp.ask();
    }

    public static void closeFromServer() {
        if (Minecraft.getInstance().screen instanceof TacticalScreen t) {
            t.fromServer = true;
            t.onClose();
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        // The world is the background: no blur, no dimming.
    }

    @Override
    public void removed() {
        TacticalView.end();
        FogOfWar.end();
        TerritoryLayer.end();
        TownLayer.end();
        TradePage.end();
        JobsTab.end();
        WorksTab.end();
        StampTray.end();
        if (!fromServer && Minecraft.getInstance().getConnection() != null) {
            PacketDistributor.sendToServer(CommandNetwork.LeaveView.INSTANCE);
        }
    }

    @Override
    public void tick() {
        trade.tick();
        ground.tick();
        townPage.tick();
        stamps.tick();
        seenGround.clear();
        residentSight.clear();
        cameraSight.clear();
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null && mc.player != null) {
            lookout = Lookout.of(mc.level, mc.player, post, range, land);
            FogOfWar.tick(mc.level, lookout);
            TerritoryLayer.tick(mc.level);
            if (ticks++ % 5 == 0) refresh(lookout);
        } else lookout = null;
    }

    /** Sight from the commander's own eyes, as the server checks it: what is drawn is what can be ordered. */
    private void refresh(Lookout look) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        inSight.clear();
        inSight.addAll(mc.level.getEntitiesOfClass(PathfinderMob.class, new AABB(post).inflate(range),
                e -> Sight.commandable(e, mc.player) && look.sees(mc.level, e)));
        selected.removeIf(id -> inSight.stream().noneMatch(e -> e.getId() == id));
    }

    void mark(Vec3 at, int color) {
        mark = at;
        markColor = color;
        markAt = Util.getMillis();
    }

    void toast(Component message) {
        toast = message;
        toastAt = Util.getMillis();
    }

    // --- drawing ---

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        if (!roster.typing() && !townPage.open && !trade.open) moveByKeys(mouseX, mouseY);
        Minecraft mc = Minecraft.getInstance();
        for (PathfinderMob e : inSight) {
            Vec3 at = e.getPosition(partialTick);
            var state = UnitBook.state(e.getId());
            boolean mine = selected.contains(e.getId());
            if (mine || state.flatMap(UnitState::order).isPresent()) drawPath(g, at, state.map(UnitState::path).orElse(List.of()));
            if (mine) Draw.ring(g, width, height, at.add(0, 0.05, 0), e.getBbWidth() * 0.75, SELECTED);
            if (state.flatMap(UnitState::by).filter(by -> mc.player != null && !by.equals(mc.player.getUUID())).isPresent()) {
                Draw.ring(g, width, height, at.add(0, 0.05, 0), e.getBbWidth() * 0.95, OTHERS);
            }
            Draw.healthBar(g, width, height, e, at.add(0, e.getBbHeight() + 0.4, 0));
        }
        if (!planning) DefenceLayer.render(g, width, height);
        TownLayer.render(g, width, height);
        if (!planning) {
            watch.render(g, font, mouseX, mouseY);
            drawAlerts(g, mc);
        }
        if (mark != null) {
            long age = Util.getMillis() - markAt;
            if (age < 1000) Draw.ring(g, width, height, mark, 0.4 + age / 1000.0 * 0.6, markColor);
            else mark = null;
        }
        if (input.dragStart != null) {
            ScreenRect r = ScreenRect.of(input.dragStart[0], input.dragStart[1], mouseX, mouseY);
            if (!r.isClick(4)) {
                g.fill((int) r.minX(), (int) r.minY(), (int) r.maxX(), (int) r.maxY(), 0x3355FF55);
                g.renderOutline((int) r.minX(), (int) r.minY(), (int) (r.maxX() - r.minX()), (int) (r.maxY() - r.minY()), SELECTED);
            }
        }
        input.draw.frame(g);   // a drawn formation's ghost and snap (#2366)
        boolean shortLedger = (townPage.open || trade.open) && TownGrid.ledgerTop(height) < TownGrid.TOP;
        boolean charter = ground.showing() && ground.desk();
        if (!shortLedger && !charter) Draw.compass(g, font, width, TacticalView.yaw);
        boolean notice = toast != null && Util.getMillis() - toastAt < 2400;
        if (!notice && !ground.showing() && !shortLedger) g.drawString(font, planning ? CampTab.text("controls")
                : Component.translatable("screen.exile_command.selected", selected.size(), inSight.size()), 6, 22, 0xFFFFFFFF);
        if (input.armed != null) {
            g.drawCenteredString(font, Component.translatable("screen.exile_command.armed", Component.translatable(input.armed.langKey())),
                    width / 2, height / 2 + 12, 0xFFFFD27F);
        }
        if (notice && !charter) g.drawCenteredString(font, font.plainSubstrByWidth(toast.getString(), width - 12), width / 2, ground.showing() ? 40 : shortLedger ? 2 : 22, 0xFFFFFFFF);
        plans.render(g, font, mouseX, mouseY);
        if (ground.showing()) {
            // Put land under the plans. Place names around the exact hulls painted in this frame.
            var labels = new MapCaptions(width,height);
            var nameDistricts = districts.render(g, font, mouseX, mouseY, labels);
            stamps.render(g, font, mouseX, mouseY, labels);
            nameDistricts.run();
        } else {
            stamps.render(g, font, mouseX, mouseY, null);
            districts.render(g, font, mouseX, mouseY, null);
        }
        if (!planning) {
            roster.render(g, font, mouseX, mouseY);
            prep.render(g, font, mouseX, mouseY);
            card.render(g, font, mouseX, mouseY);
        }
        if (ground.showing()) ground.render(g, font, mouseX, mouseY);
        else layers.render(g, font, mouseX, mouseY);
        trade.render(g, font, mouseX, mouseY);
        townPage.render(g, font, mouseX, mouseY);
        if (townPage.fullDesk()) {
            if (notice) TownInk.planningHint(g,font,new TownFrame(width,height).map(),new TownFrame(width,height).top()+1,toast,false);
            return;
        }
        if (overGround(mouseX, mouseY)) hover(g, mouseX, mouseY);
        if (notice && charter && ground.showing()) {
            var b=new TownFrame(width,height);
            TownInk.planningHint(g,font,ground.mapWidth(),b.top()+b.pad()+20,toast,false);
        }
        if (ground.showing()) return; // Charter help is on the tools and the Camp header.
        int mark = width - 12, foot = height - 14;   // the keys wait on the mark's hover
        g.drawString(font, "?", mark, foot, 0xFFDDDDDD);
        if (mouseX >= mark - 6 && mouseY >= foot - 6) {
            if (planning) {
                g.renderTooltip(font, font.split(CampTab.text("help"), 224), mouseX, mouseY);
                return;
            }
            List<FormattedCharSequence> help = new ArrayList<>(font.split(Component.translatable("screen.exile_command.help"), 220));
            help.addAll(font.split(Component.translatable("screen.exile_command.help2"), 220));
            help.addAll(font.split(Component.translatable("screen.exile_command.help_draw"), 220));
            g.renderTooltip(font, help, mouseX, mouseY);
        }
    }

    /** The unit's walk: from where it stands through each waypoint (a patrol runs between its two ends). */
    private void drawPath(GuiGraphics g, Vec3 from, List<BlockPos> path) {
        Vec3 last = from.add(0, 0.1, 0);
        for (BlockPos p : path) {
            Vec3 next = Vec3.atBottomCenterOf(p).add(0, 0.1, 0);
            Draw.path(g, width, height, last, next, PATH);
            last = next;
        }
    }

    /** Units under attack: a pulsing ring when on screen, an arrow at the edge pointing round to them when not. */
    private void drawAlerts(GuiGraphics g, Minecraft mc) {
        if (mc.level == null) return;
        boolean pulse = Util.getMillis() / 250 % 2 == 0;
        for (int id : UnitBook.alerts()) {
            Entity e = mc.level.getEntity(id);
            if (e == null) continue;
            Vec3 mid = e.position().add(0, e.getBbHeight() / 2, 0);
            double[] p = TacticalView.project(mid, width, height);
            if (p != null && p[0] >= 0 && p[0] <= width && p[1] >= 0 && p[1] <= height) {
                if (pulse) Draw.ring(g, width, height, e.position().add(0, 0.05, 0), e.getBbWidth() * 1.2, ALERT);
            } else {
                Draw.edgeArrow(g, width, height, TacticalView.camera(), TacticalView.yaw, mid, ALERT);
            }
        }
    }

    /** Name, role and task of the unit under the cursor. */
    private void hover(GuiGraphics g, int mouseX, int mouseY) {
        if (input.dragStart != null) return;
        Entity e = input.entityAt(mouseX, mouseY, inSight);
        if (e == null) return;
        List<Component> lines = new ArrayList<>();
        lines.add(e instanceof PathfinderMob m ? Draw.name(m) : e.getDisplayName());
        UnitBook.state(e.getId()).ifPresent(s -> {
            lines.add(Component.translatable("screen.exile_command.hover_role", Component.translatable(s.role().langKey()),
                    Component.translatable(s.task().langKey())));
            s.order().ifPresent(o -> lines.add(Component.translatable("screen.exile_command.hover_order", Component.translatable(o.langKey()),
                    Component.translatable("stance.exile_command." + s.stance().id()))));
        });
        g.renderComponentTooltip(font, lines, mouseX, mouseY);
    }

    /** A release over a control must not order work on the terrain underneath. */
    boolean overGround(double x, double y) {
        return x >= 0 && x < width && y >= 0 && y < height && !(x >= width - 18 && y >= height - 20)
                && !townPage.contains(x, y) && !trade.contains(x, y) && !roster.contains(x, y)
                && !plans.contains(x, y) && !stamps.contains(x, y) && !stamps.inspecting(x, y)
                && !districts.contains(x, y) && !prep.contains(x, y) && !card.contains(x, y)
                && !ground.contains(x, y) && !layers.contains(x, y) && !watch.claimsHover(x, y);
    }

    /** Arrows or edges pan, Q/E turn, W/S tilt. Speeds are per second. */
    private void moveByKeys(int mouseX, int mouseY) {
        long now = Util.getMillis();
        float dt = Math.min((now - lastFrame) / 1000F, 0.1F);
        lastFrame = now;
        long w = Minecraft.getInstance().getWindow().getWindow();
        float yaw = 0, pitch = 0;
        double right = 0, forward = 0;
        if (down(w, GLFW.GLFW_KEY_Q)) yaw -= 90;
        if (down(w, GLFW.GLFW_KEY_E)) yaw += 90;
        if (down(w, GLFW.GLFW_KEY_W)) pitch += 45;
        if (down(w, GLFW.GLFW_KEY_S)) pitch -= 45;
        boolean reading=ground.reading();
        boolean edge=!reading || !ground.contains(mouseX,mouseY);
        if (down(w, GLFW.GLFW_KEY_LEFT) || edge && mouseX<=1) right-=PAN;
        if (down(w, GLFW.GLFW_KEY_RIGHT) || edge && mouseX>=width-2) right+=PAN;
        // The charter uses Up and Down to read the bill. Middle drag still pans in both axes.
        boolean pan=!reading || hasAltDown();
        if (pan && down(w, GLFW.GLFW_KEY_UP) || edge && mouseY<=1) forward+=PAN;
        if (pan && down(w, GLFW.GLFW_KEY_DOWN) || edge && mouseY>=height-2) forward-=PAN;
        if (yaw != 0 || pitch != 0) TacticalView.turn(yaw * dt, pitch * dt);
        if (right != 0 || forward != 0) TacticalView.pan(right * dt, forward * dt);
    }

    private static boolean down(long window, int key) {
        return InputConstants.isKeyDown(window, key);
    }

    /** Only one ground tool can own the next click. A panel must never leave an armed brush behind it. */
    void closeTools() {
        ground.clear();
        stamps.drop();
        plans.drop();
        districts.drop();
        stamps.open = plans.open = districts.open = false;
        input.armed = null;
        watch.drop();
        prep.placingRally = prep.placingFire = false;
    }

    void tool(int key) {
        boolean close = key == GLFW.GLFW_KEY_N && stamps.open || key == GLFW.GLFW_KEY_C && plans.open
                || key == GLFW.GLFW_KEY_K && districts.open;
        closeTools();
        if (close) return;
        trade.close();
        townPage.close();
        input.armed = null;
        if (key == GLFW.GLFW_KEY_N) stamps.openTray();
        if (key == GLFW.GLFW_KEY_C) plans.open = true;
        if (key == GLFW.GLFW_KEY_K) districts.open = true;
    }

    // --- input: the panel first, then the world ---

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (search() != null) search().blur();
        if (planning) {
            panelPress = townPage.click(x, y, button) || ground.click(x, y, button) || layers.click(x, y, button)
                    || stamps.click(x, y, button) || districts.click(x, y, button);
            if (!panelPress && button != 0) input.clicked(x, y, button);
            return true;
        }
        panelPress = townPage.click(x, y, button) || trade.click(x, y, button) || roster.click(x, y, button) || prep.click(x, y, button) || layers.click(x, y, button) || watch.click(x, y, button)
                || plans.click(x, y, button) || stamps.click(x, y, button) || districts.click(x, y, button) || card.click(x, y, button);
        if (!panelPress) input.clicked(x, y, button);
        return true;
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (panelPress && button == 2 && townPage.dragMap(dx, dy)) return true;
        if (!panelPress) input.dragged(button, x, y, dx, dy);
        return true;
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        if (button == 2) townPage.releaseMap();
        if (panelPress && button == 1) { panelPress = false; return true; }
        if (button == 1 && ground.active() && !input.turned()) {
            closeTools();
            panelPress = false;
            return true;
        }
        if (!plans.released(x, y, button) && !stamps.released(x, y, button) && !districts.released(x, y, button) && !panelPress && !planning) input.released(x, y, button);
        panelPress = false;
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        if (!ground.scroll(x, y, scrollY) && !townPage.scroll(x, y, scrollY) && !trade.scroll(x, y, scrollY) && !roster.scroll(x, y, scrollY)
                && !districts.scroll(x, y, scrollY) && !stamps.scroll(x, y, scrollY)) TacticalView.zoom(scrollY > 0 ? 1.25 : 0.8);
        return true;
    }

    private TableSearch<?> search() {
        return trade.open ? trade.find : townPage.search();
    }

    @Override
    public void mouseMoved(double x, double y) {
        townPage.camp.pointer();
        super.mouseMoved(x, y);
    }

    private final CommandKeys keys = new CommandKeys();

    @Override
    public boolean keyReleased(int key, int scan, int modifiers) {
        keys.release(key);
        trade.released(key);
        return super.keyReleased(key, scan, modifiers);
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (keys.repeated(key)) return true;
        var search = search();
        if (search != null && !roster.typing() && search.key(key, hasControlDown())) return true;
        if (!roster.typing() && !townPage.open && !stamps.open && !plans.open && !districts.open
                && townPage.shortcut(key)) return true;
        if (planning) {
            if (ground.key(key) || townPage.key(key) || stamps.key(key) || districts.key(key)) return true;
            if (key == GLFW.GLFW_KEY_T || key == GLFW.GLFW_KEY_Y) return input.key(key);
            return super.keyPressed(key, scan, modifiers);
        }
        // The material toggle and Trade both use M. An active stamp owns it, even during a drag.
        if (stamps.open && !roster.typing() && key == GLFW.GLFW_KEY_M) {
            stamps.key(key);
            return true;
        }
        return roster.key(key) || townPage.key(key) || trade.key(key) || prep.key(key) || watch.key(key) || card.key(key) || stamps.key(key) || plans.key(key) || districts.key(key) || input.key(key) || super.keyPressed(key, scan, modifiers);
    }

    @Override
    public boolean charTyped(char c, int modifiers) {
        var search = search();
        return townPage.typed(c) || roster.typed(c) || search != null && search.typed(c) || super.charTyped(c, modifiers);
    }
}
