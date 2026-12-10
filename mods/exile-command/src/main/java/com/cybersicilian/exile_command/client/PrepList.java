package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile.rules.command.Alarm;
import com.cybersicilian.exile.rules.defence.RaidRole;
import com.cybersicilian.exile.rules.defence.Readiness;
import com.cybersicilian.exile_command.CommandRegistries;
import com.cybersicilian.exile_command.net.CommandNetwork;
import com.cybersicilian.exile_command.net.DefenceView;
import com.cybersicilian.exile_command.post.Battles;
import com.cybersicilian.exile_command.post.CommandPostBlock;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.Util;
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
 * right-click takes the rally point up), and on a post with a spotter's glass fitted the glass (#2983: click it, then a
 * spot the post sees, and every fire control in range shells it). Below, one row for each thing the town still lacks
 * against what is coming, ranked: the answer's icon, the icons of the roles it answers, how many lack it, and the side to look at. Rows already
 * answered come last, ticked. Click a row to look at its spot. Under the rows stands the battle report (#1924 lane):
 * the fight under way, else the town's last, as foes felled (and by whom: players, units, the town's works), the town's
 * own lost and how long it ran. Words wait on hover.
 */
final class PrepList {
    private static final int WIDTH = 112, PEGS = 20, ROW = 18, PAD = 3, MAX_ROWS = 10, Y = 36, BATTLE_ROWS = 2;
    private static final int BATTLE_BG = 0xC0281818, LIVE = 0xFFFF4040;
    private static final int BG = 0xB0101418, HEAD_BG = 0xD0202830, TEXT = 0xFFE8E8E8, DIM = 0xFF808080, TICK = 0xFF55DD55,
            HOVER = 0x30FFFFFF;
    private static final int[] LAMPS = {0xFF55CC55, 0xFFFFB030, 0xFFFF4040};
    /** Peg cells: the three lamps, the rally banner, the herald's horn, the spotter's glass. */
    private static final int RALLY_PEG = 3, HERALD = 4, SPOTTER = 5, NONE = -1;

    private final TacticalScreen screen;
    /** The banner is picked up: the next click on the ground plants the rally point. */
    boolean placingRally;
    /** The spotter's glass is picked up: the next click on a spot calls fire on it. */
    boolean placingFire;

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

    /** Where the battle report's two rows begin, under the prep rows. */
    private int battleY() {
        return Y + PEGS + lines().size() * ROW + PAD;
    }

    private int bottom() {
        return battleY() + (UnitBook.defence().battle().isPresent() ? BATTLE_ROWS * ROW : 0);
    }

    boolean contains(double x, double y) {
        return x >= x0() && x < x0() + WIDTH && y >= Y && y < bottom();
    }

    private int pegAt(double x, double y) {
        if (y < Y + 3 || y >= Y + 17 || x < x0() + PAD) return NONE;
        int i = (int) ((x - x0() - PAD) / 18);
        return i < SPOTTER || i == SPOTTER && spotter() ? i : NONE;
    }

    private int rowAt(double x, double y) {
        if (x < x0() || x >= x0() + WIDTH || y < Y + PEGS) return NONE;
        int i = (int) ((y - Y - PEGS) / ROW);
        return i < lines().size() ? i : NONE;
    }

    /** Whether the post looked out from has a spotter's glass fitted, as the client's world shows it. */
    private boolean spotter() {
        return Minecraft.getInstance().level != null && CommandPostBlock.spotter(Minecraft.getInstance().level, screen.post);
    }

    boolean key(int key) {
        if (key == GLFW.GLFW_KEY_ESCAPE && (placingRally || placingFire)) {
            placingRally = false;
            placingFire = false;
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
        if (peg == SPOTTER) {
            pickUpGlass(button == 0 && !placingFire);
            return true;
        }
        int row = rowAt(x, y);
        if (row != NONE) {
            look(lines().get(row));
            return true;
        }
        if (!placingRally && !placingFire) return contains(x, y);
        if (button == 0) {
            BlockPos seen = screen.input.seenAt(x, y);
            if (seen == null) return true;
            send(placingFire ? new CommandNetwork.CallFire(seen) : new CommandNetwork.SetRally(seen, false));
            screen.mark(Vec3.atBottomCenterOf(seen.above()).add(0, 0.05, 0), placingFire ? DefenceLayer.RED : DefenceLayer.RALLY);
        }
        placingRally = false;
        placingFire = false;
        return true;
    }

    private void pickUpBanner(boolean up) {
        putDownTools(up);
        placingRally = up;
        if (up) placingFire = false;
    }

    private void pickUpGlass(boolean up) {
        putDownTools(up);
        placingFire = up;
        if (up) placingRally = false;
    }

    /** Picking up the banner or the glass puts down whatever else the hand held. */
    private void putDownTools(boolean up) {
        if (!up) return;
        screen.watch.pickUp(false);
        screen.input.armed = null;
        screen.plans.drop();
    }

    /**
     * A row's spot: its stretch, the first dry turret, (no rally point yet) the banner picked up, or (posts standing
     * empty) the first of them, with the posts tool picked up.
     */
    private void look(Readiness.Line l) {
        DefenceView v = UnitBook.defence();
        if (l.stretch() >= 0) TacticalView.lookAt(DefenceLayer.stretch(v, l.stretch()));
        else if (l.need() == Readiness.Need.DRY_TURRETS && !v.dry().isEmpty()) TacticalView.lookAt(Vec3.atCenterOf(v.dry().get(0)));
        else if (l.need() == Readiness.Need.RALLY) pickUpBanner(true);
        else if (l.need() == Readiness.Need.POSTS) screen.watch.lookAtUnmanned();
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
        if (spotter()) {
            int gx = x + PAD + SPOTTER * 18;
            if (placingFire) g.fill(gx - 1, Y + 1, gx + 17, Y + 19, 0x60FFFFFF);
            g.renderItem(new ItemStack(CommandRegistries.SPOTTERS_GLASS.get()), gx, Y + 2);
        }
        for (int i = 0; i < lines.size(); i++) row(g, font, v, lines.get(i), x, Y + PEGS + i * ROW, rowAt(mouseX, mouseY) == i);
        v.battle().ifPresent(b -> battle(g, font, b, x, battleY()));
        if (placingRally || placingFire) {
            g.drawCenteredString(font, Component.translatable(placingFire ? "prep.exile_command.placing_fire" : "prep.exile_command.placing_rally"),
                    screen.width / 2, screen.height / 2 + 24, 0xFFFFD27F);
        }
        tooltip(g, font, v, lines, mouseX, mouseY);
    }

    /** The battle report's two rows: felled, lost and how long; then who felled them. */
    private static void battle(GuiGraphics g, Font font, Battles.Report b, int x, int y) {
        g.fill(x, y, x + WIDTH, y + BATTLE_ROWS * ROW, BATTLE_BG);
        g.renderItem(new ItemStack(Items.IRON_SWORD), x + PAD, y + 1);
        g.drawString(font, Integer.toString(b.felled()), x + 22, y + 5, TEXT);
        g.renderItem(new ItemStack(Items.SKELETON_SKULL), x + 40, y + 1);
        g.drawString(font, Integer.toString(b.lost()), x + 58, y + 5, b.lost() > 0 ? LIVE : TEXT);
        String time = minutes(b.ticks());
        g.drawString(font, time, x + WIDTH - PAD - font.width(time), y + 5, TEXT);
        if (b.running() && Util.getMillis() / 500 % 2 == 0) g.fill(x + WIDTH - 3, y + 1, x + WIDTH - 1, y + 3, LIVE);
        int y2 = y + ROW;
        by(g, font, new ItemStack(Items.PLAYER_HEAD), b.byPlayers(), x + PAD, y2);
        by(g, font, new ItemStack(Items.IRON_HELMET), b.byUnits(), x + PAD + 34, y2);
        by(g, font, DefenceIcons.turret(), b.byWorks(),
                x + PAD + 68, y2);
    }

    private static void by(GuiGraphics g, Font font, ItemStack icon, int n, int x, int y) {
        DefenceIcons.small(g, icon, x, y + 4);
        g.drawString(font, Integer.toString(n), x + 11, y + 5, n > 0 ? TEXT : DIM);
    }

    /** "45s" under a minute, else whole minutes. */
    private static String minutes(long ticks) {
        long s = ticks / 20;
        return s < 60 ? s + "s" : s / 60 + "m";
    }

    /** A round lamp, lit when the alarm stands there. */
    static void lamp(GuiGraphics g, int x, int y, int color, boolean lit) {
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

    static void tick(GuiGraphics g, int x, int y) {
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
        } else if (peg == SPOTTER) {
            tip.add(Component.translatable("prep.exile_command.peg.spotter"));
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
        } else if (v.battle().isPresent() && mouseX >= x0() && mouseX < x0() + WIDTH && mouseY >= battleY() && mouseY < bottom()) {
            Battles.Report b = v.battle().get();
            tip.add(Component.translatable(b.running() ? "prep.exile_command.battle.running" : "prep.exile_command.battle.last",
                    b.felled(), b.lost(), minutes(b.ticks())));
            tip.add(Component.translatable("prep.exile_command.battle.by", b.byPlayers(), b.byUnits(), b.byWorks()));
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
