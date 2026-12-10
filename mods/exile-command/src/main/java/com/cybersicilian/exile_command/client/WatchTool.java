package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile.rules.command.GuardPosts;
import com.cybersicilian.exile_command.net.CommandNetwork;
import com.cybersicilian.exile_command.net.DefenceView;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/**
 * The town's guard posts in the view (#1923; G toggles the layer, shown by default): each post a helmet where a guard
 * stands it or an empty stand where nobody does, its beat a dotted walk, and round a manned post the ring its guard
 * watches. Picking up the posts tool (the stand on the layer bar, or an "unmanned posts" row of the prep list) sets
 * posts: click the ground or a wall top for a post, click a post to pick it, shift-click to lengthen the picked post's
 * beat, right-click a post to take it up (right-click the picked post with a beat to still it instead). Esc puts the
 * tool down. Words wait on hover.
 */
final class WatchTool {
    static final int MANNED = 0xFF7FB8FF, EMPTY = 0xFFFFB030, PICKED = 0xFFFFFFFF, SIGHT = 0x507FB8FF;
    private static final int SIGHT_DOTS = 48, ICON_LIFT = 2;
    private static boolean shown = true;

    private final TacticalScreen screen;
    /** The posts tool is picked up: clicks on the ground set posts. */
    boolean posting;
    /** The post picked for its beat, or -1. */
    private int picked = -1;

    WatchTool(TacticalScreen screen) {
        this.screen = screen;
    }

    static void toggle() {
        shown = !shown;
    }

    static boolean shown() {
        return shown;
    }

    void pickUp(boolean up) {
        posting = up;
        picked = -1;
        if (up) {
            shown = true;
            screen.input.armed = null;
            screen.plans.drop();
            screen.prep.placingRally = false;
            screen.prep.placingFire = false;
        }
    }

    boolean key(int key) {
        if (key == GLFW.GLFW_KEY_ESCAPE && posting) {
            pickUp(false);
            return true;
        }
        return false;
    }

    /** The post under screen point (x, y): its icon, or the ground within {@link GuardPosts#PICK} of it; -1 for none. */
    int postAt(double x, double y) {
        List<DefenceView.Post> posts = UnitBook.defence().posts();
        for (int i = 0; i < posts.size(); i++) {
            double[] s = TacticalView.project(icon(posts.get(i)), screen.width, screen.height);
            if (s != null && Math.abs(x - s[0]) <= 8 && Math.abs(y - s[1]) <= 8) return i;
        }
        BlockPos seen = screen.input.seenAt(x, y);
        if (seen == null) return -1;
        List<GuardPosts.Post> spots = new ArrayList<>();
        for (DefenceView.Post p : posts) spots.add(new GuardPosts.Post(new GuardPosts.Spot(p.at().getX(), p.at().getY(), p.at().getZ())));
        return GuardPosts.pick(spots, new GuardPosts.Spot(seen.getX(), seen.getY() + 1, seen.getZ()));
    }

    /** A press while the tool is up (every press is the tool's then); false otherwise. */
    boolean click(double x, double y, int button) {
        if (!posting) return false;
        int at = postAt(x, y);
        if (button == 1) {
            if (at < 0) {
                pickUp(false);
            } else if (at == picked && !UnitBook.defence().posts().get(at).beat().isEmpty()) {
                send(new CommandNetwork.EditPost(CommandNetwork.EditPost.STILL, at, BlockPos.ZERO));
            } else {
                send(new CommandNetwork.EditPost(CommandNetwork.EditPost.REMOVE, at, BlockPos.ZERO));
                picked = at == picked ? -1 : at < picked ? picked - 1 : picked;
            }
            return true;
        }
        if (button != 0) return true;
        if (at >= 0) {
            picked = at == picked ? -1 : at;
            click();
            return true;
        }
        BlockPos seen = screen.input.seenAt(x, y);
        if (seen == null) return true;
        if (picked >= 0 && Screen.hasShiftDown()) {
            send(new CommandNetwork.EditPost(CommandNetwork.EditPost.BEAT, picked, seen));
        } else {
            send(new CommandNetwork.EditPost(CommandNetwork.EditPost.ADD, -1, seen));
            picked = UnitBook.defence().posts().size(); // the new post, so a shift-click lengthens its beat
        }
        screen.mark(Vec3.atBottomCenterOf(seen.above()).add(0, 0.05, 0), MANNED);
        return true;
    }

    /** Looks at the first post with nobody on it and picks the tool up (the prep list's row). */
    void lookAtUnmanned() {
        UnitBook.defence().posts().stream().filter(p -> !p.manned()).findFirst()
                .ifPresent(p -> TacticalView.lookAt(Vec3.atCenterOf(p.at())));
        pickUp(true);
    }

    private static void send(CustomPacketPayload msg) {
        if (Minecraft.getInstance().getConnection() == null) return;
        PacketDistributor.sendToServer(msg);
        click();
    }

    private static void click() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.0F, 0.7F));
    }

    private static Vec3 icon(DefenceView.Post p) {
        return Vec3.atBottomCenterOf(p.at()).add(0, ICON_LIFT, 0);
    }

    // --- drawing ---

    void render(GuiGraphics g, Font font, int mouseX, int mouseY) {
        if (!shown && !posting) return;
        List<DefenceView.Post> posts = UnitBook.defence().posts();
        int w = screen.width, h = screen.height;
        for (int i = 0; i < posts.size(); i++) {
            DefenceView.Post p = posts.get(i);
            int color = i == picked ? PICKED : p.manned() ? MANNED : EMPTY;
            Vec3 foot = Vec3.atBottomCenterOf(p.at()).add(0, 0.05, 0);
            if (p.manned()) Draw.ring(g, w, h, foot, GuardPosts.SIGHT, SIGHT, SIGHT_DOTS);
            Draw.ring(g, w, h, foot, 0.7, color);
            Vec3 last = foot;
            for (BlockPos b : p.beat()) {
                Vec3 next = Vec3.atBottomCenterOf(b).add(0, 0.05, 0);
                Draw.path(g, w, h, last, next, color);
                last = next;
            }
            double[] s = TacticalView.project(icon(p), w, h);
            if (s != null) g.renderItem(new ItemStack(p.manned() ? Items.IRON_HELMET : Items.ARMOR_STAND), (int) s[0] - 8, (int) s[1] - 8);
        }
        if (posting) {
            g.drawCenteredString(font, Component.translatable(picked >= 0 ? "watch.exile_command.posting_picked" : "watch.exile_command.posting"),
                    w / 2, h / 2 + 24, 0xFFFFD27F);
        }
        int hovered = shown ? postAt(mouseX, mouseY) : -1;
        if (hovered >= 0 && !screen.prep.contains(mouseX, mouseY)) tooltip(g, font, posts.get(hovered), mouseX, mouseY);
    }

    private void tooltip(GuiGraphics g, Font font, DefenceView.Post p, int mouseX, int mouseY) {
        List<Component> tip = new ArrayList<>();
        tip.add(Component.translatable(p.manned() ? "watch.exile_command.manned" : "watch.exile_command.unmanned"));
        if (!p.beat().isEmpty()) tip.add(Component.translatable("watch.exile_command.beat", p.beat().size()));
        if (posting) tip.add(Component.translatable("watch.exile_command.edit"));
        g.renderComponentTooltip(font, tip, mouseX, mouseY);
    }

    /** Whether the posts tool claims the hover (so the unit under the cursor shows no card). */
    boolean claimsHover(double x, double y) {
        return posting || shown && postAt(x, y) >= 0;
    }
}
