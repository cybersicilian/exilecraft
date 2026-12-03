package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile.rules.command.Alarm;
import com.cybersicilian.exile.rules.defence.RaidRole;
import com.cybersicilian.exile.rules.defence.Readiness;
import com.cybersicilian.exile_command.net.CommandNetwork;
import com.cybersicilian.exile_command.net.DefenceView;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/**
 * The prep list (#1908, #1922), a table down the view's right side. Its head holds the alarm pegs: three lamps (peace,
 * alert, battle; battle rings the bell nearest the post) and the rally banner (click it, then the ground or a roof;
 * right-click takes the rally point up). Below, one row for each thing the town still lacks against what is coming,
 * ranked: the answer's icon, the icons of the roles it answers, how many lack it, and the side to look at. Rows already
 * answered come last, ticked. Click a row to look at its spot; words wait on hover.
 */
final class PrepList {
    private static final int WIDTH = 104, PEGS = 20, ROW = 18, PAD = 3, MAX_ROWS = 10, Y = 36;
    private static final int BG = 0xB0101418, HEAD_BG = 0xD0202830, TEXT = 0xFFE8E8E8, DIM = 0xFF808080, TICK = 0xFF55DD55,
            HOVER = 0x30FFFFFF;
    private static final int[] LAMPS = {0xFF55CC55, 0xFFFFB030, 0xFFFF4040};
    /** Peg cells: the three lamps, the rally banner, the herald's horn. */
    private static final int RALLY_PEG = 3, HERALD = 4, NONE = -1;

    private final TacticalScreen screen;
    /** The banner is picked up: the next click on the ground plants the rally point. */
    boolean placingRally;

    PrepList(TacticalScreen screen) {
        this.screen = screen;
    }

    private int x0() {
        return screen.width - WIDTH - 6;
    }

    private List<Readiness.Line> lines() {
        List<Readiness.Line> all = UnitBook.defence().lines();
        return all.subList(0, Math.min(MAX_ROWS, all.size()));
    }

    boolean contains(double x, double y) {
        return x >= x0() && x < x0() + WIDTH && y >= Y && y < Y + PEGS + lines().size() * ROW + PAD;
    }

    private int pegAt(double x, double y) {
        if (y < Y + 3 || y >= Y + 17 || x < x0() + PAD) return NONE;
        int i = (int) ((x - x0() - PAD) / 18);
        return i <= HERALD ? i : NONE;
    }

    private int rowAt(double x, double y) {
        if (x < x0() || x >= x0() + WIDTH || y < Y + PEGS) return NONE;
        int i = (int) ((y - Y - PEGS) / ROW);
        return i < lines().size() ? i : NONE;
    }

    boolean key(int key) {
        if (key == GLFW.GLFW_KEY_ESCAPE && placingRally) {
            placingRally = false;
            return true;
        }
        return false;
    }

    /** A press on the table, or on the ground while the banner is picked up; false when it isn't the list's. */
    boolean click(double x, double y, int button) {
        int peg = pegAt(x, y);
        if (peg != NONE && peg < RALLY_PEG && button == 0) {
            send(new CommandNetwork.SetAlarm(Alarm.State.values()[peg]));
            return true;
        }
        if (peg == RALLY_PEG) {
            if (button == 1) send(new CommandNetwork.SetRally(BlockPos.ZERO, true));
            else pickUpBanner(!placingRally);
            return true;
        }
        int row = rowAt(x, y);
        if (row != NONE) {
            look(lines().get(row));
            return true;
        }
        if (!placingRally) return contains(x, y);
        if (button == 0) {
            BlockPos seen = screen.input.seenAt(x, y);
            if (seen == null) return true;
            send(new CommandNetwork.SetRally(seen, false));
            screen.mark(Vec3.atBottomCenterOf(seen.above()).add(0, 0.05, 0), DefenceLayer.RALLY);
        }
        placingRally = false;
        return true;
    }

    private void pickUpBanner(boolean up) {
        placingRally = up;
        if (up) {
            screen.input.armed = null;
            screen.plans.drop();
        }
    }

    /** A row's spot: its stretch, the first dry turret, or (no rally point yet) the banner picked up. */
    private void look(Readiness.Line l) {
        DefenceView v = UnitBook.defence();
        if (l.stretch() >= 0) TacticalView.lookAt(DefenceLayer.stretch(v, l.stretch()));
        else if (l.need() == Readiness.Need.DRY_TURRETS && !v.dry().isEmpty()) TacticalView.lookAt(Vec3.atCenterOf(v.dry().get(0)));
        else if (l.need() == Readiness.Need.RALLY) pickUpBanner(true);
    }

    private static void send(net.minecraft.network.protocol.common.custom.CustomPacketPayload msg) {
        if (Minecraft.getInstance().getConnection() == null) return;
        PacketDistributor.sendToServer(msg);
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.0F, 0.5F));
    }

    // --- drawing ---

    void render(GuiGraphics g, Font font, int mouseX, int mouseY) {
        DefenceView v = UnitBook.defence();
        List<Readiness.Line> lines = lines();
        int x = x0();
        g.fill(x, Y, x + WIDTH, Y + PEGS, HEAD_BG);
        g.fill(x, Y + PEGS, x + WIDTH, Y + PEGS + lines.size() * ROW + PAD, BG);
        for (int i = 0; i < LAMPS.length; i++) lamp(g, x + PAD + i * 18, Y + 3, LAMPS[i], v.state().ordinal() == i);
        int bx = x + PAD + RALLY_PEG * 18;
        if (placingRally) g.fill(bx - 1, Y + 1, bx + 17, Y + 19, 0x60FFFFFF);
        g.renderItem(new ItemStack(Items.RED_BANNER), bx, Y + 2);
        if (v.rally().isEmpty()) g.fill(bx + 12, Y + 2, bx + 16, Y + 6, LAMPS[1]); // no rally point yet: a marker on the peg
        if (v.heralded()) g.renderItem(new ItemStack(Items.GOAT_HORN), x + PAD + HERALD * 18, Y + 2);
        for (int i = 0; i < lines.size(); i++) row(g, font, v, lines.get(i), x, Y + PEGS + i * ROW, rowAt(mouseX, mouseY) == i);
        if (placingRally) {
            g.drawCenteredString(font, Component.translatable("prep.exile_command.placing_rally"), screen.width / 2, screen.height / 2 + 24, 0xFFFFD27F);
        }
        tooltip(g, font, v, lines, mouseX, mouseY);
    }

    /** A round lamp, lit when the alarm stands there. */
    private static void lamp(GuiGraphics g, int x, int y, int color, boolean lit) {
        int c = lit ? color : (color & 0x00FFFFFF) | 0x50000000;
        g.fill(x + 3, y, x + 11, y + 14, c);
        g.fill(x, y + 3, x + 14, y + 11, c);
        g.fill(x + 1, y + 1, x + 13, y + 13, c);
        if (lit) g.fill(x + 3, y + 3, x + 6, y + 6, 0xA0FFFFFF); // the glint
    }

    private static void row(GuiGraphics g, Font font, DefenceView v, Readiness.Line l, int x, int y, boolean hovered) {
        if (hovered) g.fill(x, y, x + WIDTH, y + ROW, HOVER);
        g.renderItem(DefenceIcons.line(l), x + PAD, y + 1);
        for (int i = 0; i < l.roles().size(); i++) DefenceIcons.small(g, DefenceIcons.role(l.roles().get(i)), x + 22 + i * 9, y + 5);
        int color = l.met() ? DIM : TEXT;
        if (l.need() != Readiness.Need.RALLY && !l.met()) {
            String n = l.count() == Readiness.UNREAD ? "?" : Integer.toString(l.count());
            g.drawString(font, n, x + 62, y + 5, color);
        }
        if (l.stretch() >= 0) g.drawString(font, DefenceLayer.point(v, l.stretch()), x + 80, y + 5, color);
        if (l.met()) tick(g, x + WIDTH - 12, y + 5);
    }

    private static void tick(GuiGraphics g, int x, int y) {
        for (int i = 0; i < 3; i++) g.fill(x + i, y + 4 + i, x + i + 1, y + 5 + i, TICK);
        for (int i = 0; i < 6; i++) g.fill(x + 3 + i, y + 6 - i, x + 4 + i, y + 7 - i, TICK);
    }

    private void tooltip(GuiGraphics g, Font font, DefenceView v, List<Readiness.Line> lines, int mouseX, int mouseY) {
        List<Component> tip = new ArrayList<>();
        int peg = pegAt(mouseX, mouseY);
        int row = rowAt(mouseX, mouseY);
        if (peg != NONE && peg < RALLY_PEG) {
            tip.add(Component.translatable("prep.exile_command.peg." + Alarm.State.values()[peg].name().toLowerCase(Locale.ROOT)));
        } else if (peg == RALLY_PEG) {
            tip.add(Component.translatable("prep.exile_command.peg.rally"));
        } else if (peg == HERALD && v.heralded()) {
            tip.add(Component.translatable("prep.exile_command.heralded"));
        } else if (row != NONE) {
            Readiness.Line l = lines.get(row);
            String key = l.need() == Readiness.Need.ANSWER ? l.answer().name() : l.need().name();
            key = key.toLowerCase(Locale.ROOT);
            tip.add(l.met() ? Component.translatable("prep.exile_command.met." + key)
                    : Component.translatable("prep.exile_command.line." + key, l.count() == Readiness.UNREAD ? "?" : l.count()));
            if (!l.roles().isEmpty()) tip.add(Component.translatable("prep.exile_command.against", roles(l.roles())));
            if (l.stretch() >= 0) tip.add(Component.translatable("prep.exile_command.look", DefenceLayer.point(v, l.stretch())));
        }
        if (!tip.isEmpty()) g.renderComponentTooltip(font, tip, mouseX, mouseY);
    }

    private static Component roles(List<RaidRole> roles) {
        Component out = Component.empty();
        for (int i = 0; i < roles.size(); i++) {
            if (i > 0) out = out.copy().append(", ");
            out = out.copy().append(Component.translatable("raid_role.exile_command." + roles.get(i).id()));
        }
        return out;
    }
}
