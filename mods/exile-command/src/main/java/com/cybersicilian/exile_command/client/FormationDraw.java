package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile.rules.command.DrawnFormation;
import com.cybersicilian.exile_command.logic.Stance;
import com.cybersicilian.exile_command.net.CommandNetwork;
import com.cybersicilian.exile_command.order.OrderKind;
import com.cybersicilian.exile_command.order.Orders;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/**
 * A formation drawn freehand (#2366): hold D with units selected and drag over the ground; each drag is a stroke
 * (two parallel strokes make a column). Letting go of D snaps the strokes to a shape ({@link DrawnFormation}) and
 * sends the selection there as one move, a slot per unit (shift queues it, as a move does). While dragging the
 * strokes show as a faint ghost on the ground; on release the snapped shape and its slots stand for a moment where
 * the units will go. No words: the ghost and the snap are the feedback.
 */
final class FormationDraw {
    static final int KEY = GLFW.GLFW_KEY_D;
    private static final int GHOST = 0x66B8C4FF, SNAP = 0xFF7FD4FF;
    private static final long SNAP_MS = 1200;

    private final TacticalScreen screen;
    private final TacticalInput input;
    /** Finished strokes and the one being drawn: ground points, a block's centre a step. */
    private final List<List<Vec3>> strokes = new ArrayList<>();
    @Nullable private List<Vec3> stroke;
    /** The last snapped shape's paths and slots, at the strokes' mean height, and when it snapped. */
    private List<List<Vec3>> snapped = List.of();
    private List<Vec3> slots = List.of();
    private long snappedAt;

    FormationDraw(TacticalScreen screen, TacticalInput input) {
        this.screen = screen;
        this.input = input;
    }

    /** Whether D is held with units selected, out of the roster's typing. */
    boolean held() {
        return !screen.selected.isEmpty() && !screen.roster.typing()
                && InputConstants.isKeyDown(Minecraft.getInstance().getWindow().getWindow(), KEY);
    }

    boolean stroking() { return stroke != null; }

    /** A left press: starts a stroke when drawing; false otherwise, so the press selects as usual. */
    boolean begin(double x, double y) {
        if (!held()) return false;
        stroke = new ArrayList<>();
        add(x, y);
        return true;
    }

    void add(double x, double y) {
        BlockPos at = input.groundAt(x, y);
        if (stroke == null || at == null) return;
        Vec3 p = Vec3.atBottomCenterOf(at);
        if (stroke.isEmpty() || stroke.get(stroke.size() - 1).distanceToSqr(p) > 0.01) stroke.add(p);
    }

    void end() {
        if (stroke != null && stroke.size() >= 2) strokes.add(stroke);
        stroke = null;
    }

    /** Each frame: sends the drawing once D is let go, and draws the ghost and the last snap. */
    void frame(GuiGraphics g) {
        if (stroke == null && !strokes.isEmpty() && !held()) finish();
        for (List<Vec3> s : strokes) line(g, s, GHOST);
        if (stroke != null) line(g, stroke, GHOST);
        if (Util.getMillis() - snappedAt > SNAP_MS) return;
        for (List<Vec3> s : snapped) line(g, s, SNAP);
        for (Vec3 p : slots) Draw.ring(g, screen.width, screen.height, p, 0.35, SNAP);
    }

    /** Snaps the strokes to a shape, sends the move with a slot per unit, and shows the snap. */
    private void finish() {
        List<List<Vec3>> drawn = List.copyOf(strokes);
        strokes.clear();
        int n = screen.selected.size();
        if (n == 0) return;
        double y = drawn.stream().flatMap(List::stream).mapToDouble(Vec3::y).average().orElse(0);
        DrawnFormation.Shape shape = DrawnFormation.reconcile(drawn.stream().map(s -> s.stream()
                .map(p -> new DrawnFormation.P(p.x, p.z)).toList()).toList());
        List<DrawnFormation.Slot> spots = DrawnFormation.slots(shape, n, Orders.SPACING);
        BlockPos centre = BlockPos.containing(shape.centre().x(), y, shape.centre().z());
        if (!screen.land.contains(centre.getX() + 0.5, centre.getZ() + 0.5)) {
            screen.toast(Component.translatable("message.exile_command.outside_town"));
            return;
        }
        List<BlockPos> at = Orders.spots(spots, y);
        List<BlockPos> faces = Orders.faces(spots, y); // each unit turns this way on arrival (#2619)
        if (Minecraft.getInstance().getConnection() == null) return;
        PacketDistributor.sendToServer(new CommandNetwork.Command(List.copyOf(screen.selected), OrderKind.MOVE, centre, -1,
                Screen.hasShiftDown(), Stance.DEFENSIVE, Direction.fromYRot(TacticalView.yaw()), at, faces));
        snapped = shape.paths().stream().map(p -> p.stream().map(q -> new Vec3(q.x(), y + 0.05, q.z())).toList()).toList();
        slots = spots.stream().map(s -> new Vec3(s.x(), y + 0.05, s.z())).toList();
        snappedAt = Util.getMillis();
    }

    /** A path on the ground, segment by segment; a single point as a small ring. */
    private void line(GuiGraphics g, List<Vec3> s, int color) {
        if (s.size() == 1) {
            Draw.ring(g, screen.width, screen.height, s.get(0), 0.2, color);
            return;
        }
        for (int i = 1; i < s.size(); i++) {
            Draw.path(g, screen.width, screen.height, s.get(i - 1).add(0, 0.05, 0), s.get(i).add(0, 0.05, 0), color);
        }
    }
}
