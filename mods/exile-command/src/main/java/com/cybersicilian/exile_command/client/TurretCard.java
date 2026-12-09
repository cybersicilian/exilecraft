package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile.rules.Turrets;
import com.cybersicilian.exile_command.net.CommandNetwork;
import com.cybersicilian.exile_command.net.DefenceView;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import javax.annotation.Nullable;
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
 * A turret's card (#1924; docs/plans/command-post-rts.md §3, "aim" and "feed"). Click a turret in the view (no unit in
 * front of it) and its card stands over it: the turret and the rounds in reach, whom it shoots first (click steps it,
 * right-click steps back), its lamp (lit while it fires, dark while it stands down; click to switch) and the feed barrel
 * (ticked while the town's haulers keep its crate stocked; click to switch). A turret another mod made shows its card
 * greyed: the post can only point at it. Words wait on hover.
 */
final class TurretCard {
    private static final int CELL = 18, PAD = 3, W = PAD * 2 + CELL * 4, H = 22, LIFT = 14;
    private static final int BG = 0xD0202830, EDGE = 0xFFB89A5A, DIM = 0xA0101418, TEXT = 0xFFE8E8E8, HOVER = 0x30FFFFFF;
    private static final int ROUNDS = 0, PRIORITY = 1, LAMP = 2, FEED = 3, NONE = -1;

    private final TacticalScreen screen;
    @Nullable private BlockPos open;

    TurretCard(TacticalScreen screen) {
        this.screen = screen;
    }

    private Optional<DefenceView.Gun> gun() {
        return open == null ? Optional.empty() : UnitBook.defence().gun(open);
    }

    /** The card's top-left on screen, over its turret; null when the turret is off screen or the card is shut. */
    @Nullable
    private int[] corner() {
        if (open == null) return null;
        double[] p = TacticalView.project(Vec3.atCenterOf(open), screen.width, screen.height);
        if (p == null) return null;
        int x = (int) Math.max(2, Math.min(screen.width - W - 2, p[0] - W / 2.0));
        int y = (int) Math.max(2, p[1] - H - LIFT);
        return new int[] {x, y};
    }

    private int cellAt(double x, double y) {
        int[] c = corner();
        if (c == null || y < c[1] + 2 || y >= c[1] + 2 + CELL || x < c[0] + PAD) return NONE;
        int i = (int) ((x - c[0] - PAD) / CELL);
        return i <= FEED ? i : NONE;
    }

    private boolean inside(double x, double y) {
        int[] c = corner();
        return c != null && x >= c[0] && x < c[0] + W && y >= c[1] && y < c[1] + H;
    }

    boolean contains(double x, double y) {
        return inside(x, y);
    }

    boolean key(int key) {
        if (key == GLFW.GLFW_KEY_ESCAPE && open != null) {
            open = null;
            return true;
        }
        return false;
    }

    /** A press on the card, or a left press on a turret in the view; any other press shuts the card and isn't the card's. */
    boolean click(double x, double y, int button) {
        int cell = cellAt(x, y);
        if (cell != NONE) {
            gun().ifPresent(g -> act(g, cell, button));
            return true;
        }
        if (inside(x, y)) return true;
        open = null;
        if (button != 0 || screen.input.armed != null || screen.input.entityAt(x, y, screen.inSight) != null) return false;
        BlockPos seen = screen.input.seenAt(x, y);
        if (seen == null || UnitBook.defence().gun(seen).isEmpty()) return false;
        open = seen.immutable();
        click();
        return true;
    }

    private void act(DefenceView.Gun g, int cell, int button) {
        if (cell == ROUNDS) {
            TacticalView.lookAt(Vec3.atCenterOf(g.pos()));
            return;
        }
        if (!g.card()) return;
        Turrets.Priority p = g.priority();
        boolean down = g.stoodDown(), fed = g.fed();
        switch (cell) {
            case PRIORITY -> p = button == 1 ? back(p) : p.next();
            case LAMP -> down = !down;
            case FEED -> fed = !fed;
            default -> {
                return;
            }
        }
        if (Minecraft.getInstance().getConnection() == null) return;
        PacketDistributor.sendToServer(new CommandNetwork.SetTurret(g.pos(), p, down, fed));
        click();
    }

    private static Turrets.Priority back(Turrets.Priority p) {
        Turrets.Priority[] all = Turrets.Priority.values();
        return all[(p.ordinal() + all.length - 1) % all.length];
    }

    private static void click() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.0F, 0.6F));
    }

    static ItemStack priority(Turrets.Priority p) {
        return new ItemStack(switch (p) {
            case RAIDERS -> Items.OMINOUS_BOTTLE;
            case NEAREST -> Items.TARGET;
            case FLIERS -> Items.PHANTOM_MEMBRANE;
            case STRONGEST -> Items.IRON_CHESTPLATE;
        });
    }

    // --- drawing ---

    void render(GuiGraphics g, Font font, int mouseX, int mouseY) {
        Optional<DefenceView.Gun> gun = gun();
        int[] c = corner();
        if (gun.isEmpty() || c == null || Minecraft.getInstance().level == null) {
            if (gun.isEmpty()) open = null; // the turret is gone or out of the readout
            return;
        }
        DefenceView.Gun t = gun.get();
        int x = c[0], y = c[1];
        g.fill(x - 1, y - 1, x + W + 1, y + H + 1, EDGE);
        g.fill(x, y, x + W, y + H, BG);
        int hovered = cellAt(mouseX, mouseY);
        if (hovered != NONE) g.fill(x + PAD + hovered * CELL - 1, y + 1, x + PAD + hovered * CELL + 17, y + 20, HOVER);
        ItemStack self = new ItemStack(Minecraft.getInstance().level.getBlockState(t.pos()).getBlock());
        g.renderItem(self.isEmpty() ? new ItemStack(Items.DISPENSER) : self, x + PAD, y + 2);
        String n = t.rounds() < 0 ? "?" : Integer.toString(t.rounds());
        g.drawString(font, n, x + PAD + 17 - font.width(n), y + 12, t.dry() ? 0xFFFF5050 : TEXT);
        int px = x + PAD + PRIORITY * CELL, lx = x + PAD + LAMP * CELL, fx = x + PAD + FEED * CELL;
        g.renderItem(priority(t.priority()), px, y + 2);
        PrepList.lamp(g, lx + 1, y + 3, 0xFF55CC55, t.card() && !t.stoodDown());
        g.renderItem(new ItemStack(Items.BARREL), fx, y + 2);
        if (t.fed()) PrepList.tick(g, fx + 8, y + 8);
        if (!t.card()) g.fill(px - 1, y + 1, fx + 17, y + 20, DIM);
        // a thread down to the turret, so the card reads as its
        g.fill(x + W / 2, y + H + 1, x + W / 2 + 1, y + H + LIFT - 4, EDGE);
        tooltip(g, font, t, hovered, mouseX, mouseY);
    }

    private static void tooltip(GuiGraphics g, Font font, DefenceView.Gun t, int cell, int mouseX, int mouseY) {
        List<Component> tip = new ArrayList<>();
        switch (cell) {
            case ROUNDS -> tip.add(t.rounds() < 0 ? Component.translatable("turret_card.exile_command.rounds_unknown")
                    : Component.translatable("turret_card.exile_command.rounds", t.rounds()));
            case PRIORITY -> tip.add(Component.translatable("turret_card.exile_command.priority."
                    + t.priority().name().toLowerCase(Locale.ROOT)));
            case LAMP -> tip.add(Component.translatable(t.stoodDown() ? "turret_card.exile_command.stood_down" : "turret_card.exile_command.firing"));
            case FEED -> tip.add(Component.translatable(t.fed() ? "turret_card.exile_command.fed" : "turret_card.exile_command.not_fed"));
            default -> {
                return;
            }
        }
        if (!t.card() && cell != ROUNDS) tip.add(Component.translatable("turret_card.exile_command.no_card"));
        g.renderComponentTooltip(font, tip, mouseX, mouseY);
    }
}
