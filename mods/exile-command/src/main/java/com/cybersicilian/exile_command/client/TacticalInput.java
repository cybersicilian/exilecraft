package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile_command.logic.DoubleTap;
import com.cybersicilian.exile_command.logic.ScreenRect;
import com.cybersicilian.exile_command.logic.Stance;
import com.cybersicilian.exile_command.net.CommandNetwork;
import com.cybersicilian.exile_command.net.SquadView;
import com.cybersicilian.exile_command.net.UnitState;
import com.cybersicilian.exile_command.squad.SquadOp;
import com.cybersicilian.exile_command.compat.CoreWork;
import com.cybersicilian.exile_command.order.OrderKind;
import com.cybersicilian.exile_command.logic.Footprint;
import com.cybersicilian.exile_command.order.Sight;
import com.cybersicilian.exile_command.role.Task;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/**
 * The view's mouse and keys. Left drag selects (shift adds), double click selects a kind, right click moves or
 * attacks (shift queues the move), A or P arms attack-move or patrol for the next left click, F or B a volley or a
 * shield wall (#1048, square to the way the camera looks), V steps the
 * selection's stance, H holds, R releases, period finds the next idle unit, Ctrl-A selects all in sight, Ctrl and
 * a digit makes or refills that squad, the digit selects it (twice turns to it), Tab shows the roster. Held D with a
 * left drag draws a formation ({@link FormationDraw}, #2366).
 */
final class TacticalInput {
    static final int MOVE_MARK = 0xFF7FD4FF, ATTACK_MARK = 0xFFFF5555, PATROL_MARK = 0xFFFFD27F, WORK_MARK = 0xFF9FFF7F,
            VOLLEY_MARK = 0xFFFF9F40, WALL_MARK = 0xFFB8C4FF;
    private static final double CLICK_SLOP = 4, TURN_PER_PIXEL = 0.3, GRAB_PER_PIXEL = 0.004;
    private static final long DOUBLE_CLICK_MS = 300;

    private final TacticalScreen screen;
    /** ATTACK_MOVE, PATROL, VOLLEY or SHIELD_WALL while waiting for the click that places it. */
    @Nullable OrderKind armed;
    @Nullable double[] dragStart;
    private double rightTravel;
    private long lastClickAt;
    @Nullable private Entity lastClicked;
    private int idleCursor;
    private final DoubleTap recalls = new DoubleTap();
    /** A formation drawn freehand while D is held (#2366). */
    final FormationDraw draw;

    TacticalInput(TacticalScreen screen) {
        this.screen = screen;
        this.draw = new FormationDraw(screen, this);
    }

    // --- mouse ---

    void clicked(double x, double y, int button) {
        if (button == 0 && armed == null && draw.begin(x, y)) return;   // D held: this drag is a stroke
        if (button == 0 && armed == null) dragStart = new double[] {x, y};
        if (button == 1) rightTravel = 0;
    }

    /** Right drag turns and tilts; middle drag grabs the ground and pulls it along; a left drag with D held draws. */
    void dragged(int button, double x, double y, double dx, double dy) {
        if (button == 0 && draw.stroking()) {
            draw.add(x, y);
        } else if (button == 1) {
            rightTravel += Math.abs(dx) + Math.abs(dy);
            TacticalView.turn((float) (dx * TURN_PER_PIXEL), (float) (dy * TURN_PER_PIXEL));
        } else if (button == 2) {
            TacticalView.pan(-dx * GRAB_PER_PIXEL, dy * GRAB_PER_PIXEL);
        }
    }

    void released(double x, double y, int button) {
        if (button == 0 && draw.stroking()) {
            draw.add(x, y);
            draw.end();
        } else if (button == 0 && armed != null) {
            place(armed, x, y);
            if (!Screen.hasShiftDown()) armed = null;
        } else if (button == 0 && dragStart != null) {
            select(ScreenRect.of(dragStart[0], dragStart[1], x, y), x, y);
            dragStart = null;
        } else if (button == 1 && rightTravel < CLICK_SLOP) {
            if (armed != null) armed = null;
            else order(x, y);
        }
    }

    // --- keys ---

    boolean key(int key) {
        int digit = key - GLFW.GLFW_KEY_0;
        if (digit >= 1 && digit <= 9) {
            group(digit);
            return true;
        }
        switch (key) {
            case GLFW.GLFW_KEY_H -> send(OrderKind.HOLD, BlockPos.ZERO, -1, false, Stance.DEFENSIVE);
            case GLFW.GLFW_KEY_R -> send(OrderKind.RELEASE, BlockPos.ZERO, -1, false, Stance.DEFENSIVE);
            case GLFW.GLFW_KEY_A -> {
                if (Screen.hasControlDown()) selectAll();
                else arm(OrderKind.ATTACK_MOVE);
            }
            case GLFW.GLFW_KEY_P -> arm(OrderKind.PATROL);
            case GLFW.GLFW_KEY_F -> arm(OrderKind.VOLLEY);
            case GLFW.GLFW_KEY_B -> arm(OrderKind.SHIELD_WALL);
            case GLFW.GLFW_KEY_V -> stance();
            case GLFW.GLFW_KEY_PERIOD -> nextIdle();
            case GLFW.GLFW_KEY_TAB -> screen.roster.toggle();
            case GLFW.GLFW_KEY_T -> TerritoryLayer.toggle();
            case GLFW.GLFW_KEY_L -> DefenceLayer.toggle();
            case GLFW.GLFW_KEY_G -> WatchTool.toggle();
            case GLFW.GLFW_KEY_Y -> TownLayer.toggle();
            case GLFW.GLFW_KEY_ESCAPE -> {
                if (armed == null) return false;
                armed = null;
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    private void arm(OrderKind kind) {
        if (screen.selected.isEmpty()) return;
        screen.closeTools();
        armed = kind;
    }

    /** Whether the right button has moved far enough since it went down to be a turn, not a click. */
    boolean turned() {
        return rightTravel >= CLICK_SLOP;
    }

    /**
     * Ctrl and a digit makes or refills the town's squad N from the selection (the server keeps it, #1049); the digit
     * selects the squad's members in sight (shift adds), and twice quickly turns to them.
     */
    private void group(int digit) {
        if (Screen.hasControlDown()) {
            if (screen.selected.isEmpty() || Minecraft.getInstance().getConnection() == null) return;
            PacketDistributor.sendToServer(new CommandNetwork.SquadEdit(SquadOp.ASSIGN, digit, 0, "", List.copyOf(screen.selected), BlockPos.ZERO));
            screen.toast(Component.translatable("screen.exile_command.group_set", digit, screen.selected.size()));
            return;
        }
        selectSquad(digit, Screen.hasShiftDown());
    }

    /** Selects squad {@code number}'s members in sight; twice quickly turns the view to them. */
    void selectSquad(int number, boolean add) {
        var squad = UnitBook.squad(number);
        if (squad.isEmpty()) {
            screen.toast(Component.translatable("screen.exile_command.no_squad", number));
            return;
        }
        List<Integer> ids = new ArrayList<>();
        for (PathfinderMob e : screen.inSight) if (squad.get().has(e.getUUID())) ids.add(e.getId());
        if (ids.isEmpty()) {
            screen.toast(Component.translatable("screen.exile_command.squad_away", squad.get().name()));
            return;
        }
        if (!add) screen.selected.clear();
        screen.selected.addAll(ids);
        if (recalls.recall(number, Util.getMillis())) TacticalView.lookAt(centre(ids));
    }

    /** The squad every selected unit serves in, if they are all of one. */
    private Optional<SquadView> selectedSquad() {
        Optional<SquadView> found = Optional.empty();
        for (PathfinderMob e : screen.inSight) {
            if (!screen.selected.contains(e.getId())) continue;
            Optional<SquadView> s = UnitBook.squadOf(e.getUUID());
            if (s.isEmpty() || found.isPresent() && found.get().number() != s.get().number()) return Optional.empty();
            found = s;
        }
        return found;
    }

    /** Right click on an in crate: the selected squad's supply. */
    private void supply(BlockPos crate) {
        Optional<SquadView> squad = selectedSquad();
        if (squad.isEmpty()) {
            screen.toast(Component.translatable("screen.exile_command.supply_needs_squad"));
            return;
        }
        PacketDistributor.sendToServer(new CommandNetwork.SquadEdit(SquadOp.SUPPLY, squad.get().number(), 0, "", List.of(), crate));
        screen.mark(Vec3.atCenterOf(crate), WORK_MARK);
        screen.toast(Component.translatable("screen.exile_command.supply_set", squad.get().name()));
    }

    private Vec3 centre(List<Integer> ids) {
        Vec3 sum = Vec3.ZERO;
        int n = 0;
        for (PathfinderMob e : screen.inSight) {
            if (!ids.contains(e.getId())) continue;
            sum = sum.add(e.position());
            n++;
        }
        return n == 0 ? TacticalView.camera() : sum.scale(1.0 / n).add(0, 1, 0);
    }

    private void selectAll() {
        screen.selected.clear();
        for (PathfinderMob e : screen.inSight) screen.selected.add(e.getId());
    }

    /** Steps the stance of the selection on from the first selected unit's. */
    private void stance() {
        if (screen.selected.isEmpty()) return;
        Stance now = UnitBook.state(screen.selected.iterator().next()).map(UnitState::stance).orElse(Stance.DEFENSIVE);
        Stance next = now.next();
        send(OrderKind.STANCE, BlockPos.ZERO, -1, false, next);
        screen.toast(Component.translatable("screen.exile_command.stance", Component.translatable("stance.exile_command." + next.id())));
    }

    /** Selects the next unit in sight with nothing to do and turns to it. */
    private void nextIdle() {
        List<PathfinderMob> idle = new ArrayList<>();
        for (PathfinderMob e : screen.inSight) {
            if (UnitBook.state(e.getId()).map(s -> s.task().free() && s.order().isEmpty()).orElse(false)) idle.add(e);
        }
        if (idle.isEmpty()) {
            screen.toast(Component.translatable("screen.exile_command.no_idle"));
            return;
        }
        PathfinderMob e = idle.get(Math.floorMod(idleCursor++, idle.size()));
        screen.selected.clear();
        screen.selected.add(e.getId());
        TacticalView.lookAt(e.position().add(0, e.getBbHeight() / 2, 0));
    }

    // --- selecting and ordering ---

    private void select(ScreenRect r, double x, double y) {
        if (!Screen.hasShiftDown()) screen.selected.clear();
        if (!r.isClick(CLICK_SLOP)) {
            for (PathfinderMob e : screen.inSight) {
                double[] p = TacticalView.project(e.position().add(0, e.getBbHeight() / 2, 0), screen.width, screen.height);
                if (p != null && r.contains(p[0], p[1])) screen.selected.add(e.getId());
            }
            return;
        }
        Entity hit = entityAt(x, y, screen.inSight);
        long now = Util.getMillis();
        if (hit != null && lastClicked != null && hit.getType() == lastClicked.getType() && now - lastClickAt < DOUBLE_CLICK_MS) {
            for (PathfinderMob e : screen.inSight) {
                double[] p = TacticalView.project(e.position(), screen.width, screen.height);
                if (e.getType() == hit.getType() && p != null && p[0] >= 0 && p[0] <= screen.width && p[1] >= 0 && p[1] <= screen.height) {
                    screen.selected.add(e.getId());
                }
            }
        } else if (hit != null && !screen.selected.remove(hit.getId())) {
            screen.selected.add(hit.getId());
        }
        lastClicked = hit;
        lastClickAt = now;
    }

    /**
     * Right click: attack the hostile under the cursor; else, on a Work Crate chalked "in", make it the selected squad's
     * supply; on a station (a kiln's hatch, a grindstone), set the selected townspeople to work it; else move to the
     * ground there (shift queues it).
     */
    private void order(double x, double y) {
        Minecraft mc = Minecraft.getInstance();
        Vec3[] ray = TacticalView.ray(x, y, screen.width, screen.height);
        if (screen.selected.isEmpty() || ray == null || mc.level == null) return;
        Vec3 end = ray[0].add(ray[1].scale(screen.range + 16));
        List<Entity> foes = new ArrayList<>(mc.level.getEntitiesOfClass(LivingEntity.class, new AABB(screen.post).inflate(screen.range),
                e -> e instanceof Enemy && e.isAlive()));
        Entity foe = entityAt(x, y, foes);
        BlockHitResult ground = Sight.hit(mc.level, ray[0], end, true, Footprint.NONE);
        if (foe != null && !screen.land.contains(foe.getX(), foe.getZ())) {
            screen.toast(Component.translatable("message.exile_command.outside_town"));
            return;
        }
        if (foe != null && (ground == null || foe.distanceToSqr(ray[0]) < ground.getLocation().distanceToSqr(ray[0]))) {
            send(OrderKind.ATTACK, foe.blockPosition(), foe.getId(), false, Stance.DEFENSIVE);
            screen.mark(foe.position(), ATTACK_MARK);
        } else if (ground != null && CoreWork.loaded() && CoreWork.isInCrate(mc.level, ground.getBlockPos())) {
            supply(ground.getBlockPos());
        } else if (ground != null && (CoreWork.loaded() && CoreWork.isStation(mc.level, ground.getBlockPos())
                || screen.districts.hires(ground.getBlockPos()))) {     // a station, or district ground with the tray out (#2465)
            send(OrderKind.WORK, ground.getBlockPos(), -1, false, Stance.DEFENSIVE);
            screen.mark(Vec3.atCenterOf(ground.getBlockPos()), WORK_MARK);
        } else {
            place(OrderKind.MOVE, x, y);
        }
    }

    /**
     * Sends a ground order (move, attack-move, patrol, volley, shield wall) to the block under the cursor. A drill
     * order off the town's land goes to the server anyway, which refuses it with a knock out at the spot (no text).
     */
    private void place(OrderKind kind, double x, double y) {
        BlockPos at = groundAt(x, y);
        if (at == null || screen.selected.isEmpty()) return;
        boolean onLand = screen.land.contains(at.getX() + 0.5, at.getZ() + 0.5);
        boolean drill = kind == OrderKind.VOLLEY || kind == OrderKind.SHIELD_WALL;
        if (!onLand && !drill) {
            screen.toast(Component.translatable("message.exile_command.outside_town"));
            return;
        }
        send(kind, at, -1, Screen.hasShiftDown() && (kind == OrderKind.MOVE || kind == OrderKind.ATTACK_MOVE), Stance.DEFENSIVE);
        if (!onLand) return;
        int color = switch (kind) {
            case ATTACK_MOVE -> ATTACK_MARK;
            case PATROL -> PATROL_MARK;
            case VOLLEY -> VOLLEY_MARK;
            case SHIELD_WALL -> WALL_MARK;
            default -> MOVE_MARK;
        };
        screen.mark(Vec3.atBottomCenterOf(at).add(0, 0.05, 0), color);
    }

    /** The open block on the ground under screen point (x, y): where a unit would stand, or a planned wall begins. */
    @Nullable
    BlockPos groundAt(double x, double y) {
        Minecraft mc = Minecraft.getInstance();
        Vec3[] ray = TacticalView.ray(x, y, screen.width, screen.height);
        if (ray == null || mc.level == null) return null;
        double depth = screen.range + 16;
        if (screen.lookout() != null && (screen.planning || screen.townPage.zoning() || screen.districts.open || screen.stamps.open))
            depth = ZoneDraft.depth(screen.range, ray[0].distanceTo(screen.lookout().eye()));
        BlockHitResult ground = Sight.hit(mc.level, ray[0], ray[0].add(ray[1].scale(depth)), true, Footprint.NONE);
        if (ground == null) return null;
        return ground.getDirection() == Direction.UP ? ground.getBlockPos().above() : ground.getBlockPos().relative(ground.getDirection());
    }

    /** The block the view sees under screen point (x, y): ground, or a roof seen from above (the rally point's pick). */
    @Nullable
    BlockPos seenAt(double x, double y) {
        Minecraft mc = Minecraft.getInstance();
        Vec3[] ray = TacticalView.ray(x, y, screen.width, screen.height);
        if (ray == null || mc.level == null) return null;
        BlockHitResult hit = Sight.hit(mc.level, ray[0], ray[0].add(ray[1].scale(screen.range + 16)), true, Footprint.NONE);
        return hit == null ? null : hit.getBlockPos();
    }

    private void send(OrderKind kind, BlockPos target, int entity, boolean queue, Stance stance) {
        if (screen.selected.isEmpty() || Minecraft.getInstance().getConnection() == null) return;
        PacketDistributor.sendToServer(new CommandNetwork.Command(List.copyOf(screen.selected), kind, target, entity, queue, stance,
                Direction.fromYRot(TacticalView.yaw())));
    }

    /** The nearest of {@code candidates} under screen point (x, y). */
    @Nullable
    Entity entityAt(double x, double y, List<? extends Entity> candidates) {
        Vec3[] ray = TacticalView.ray(x, y, screen.width, screen.height);
        if (ray == null) return null;
        double depth=screen.range+16;
        if (screen.planning && screen.lookout()!=null)
            depth=ZoneDraft.depth(screen.range,ray[0].distanceTo(screen.lookout().eye()));
        Vec3 end=ray[0].add(ray[1].scale(depth));
        Entity best = null;
        double bestD = Double.MAX_VALUE;
        for (Entity e : candidates) {
            var hit = e.getBoundingBox().inflate(0.25).clip(ray[0], end);
            if (hit.isPresent() && hit.get().distanceToSqr(ray[0]) < bestD) {
                if (screen.planning) {
                    var mc=Minecraft.getInstance();
                    if (mc.level==null || mc.player==null || !e.isAlive() || e.isInvisibleTo(mc.player)
                            || !CameraSight.visible(ray[0],hit.get(),mc.level::hasChunk,
                                    (from,to)->Sight.clear(mc.level,from,to))) continue;
                }
                bestD = hit.get().distanceToSqr(ray[0]);
                best = e;
            }
        }
        return best;
    }
}
