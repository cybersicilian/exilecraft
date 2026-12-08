package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.InkLine.opt;
import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.tr;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.FADED;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.GOLD;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.RED_INK;

import com.cybersicilian.exile_core.client.perf.PerfClient;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * The Video spread: every video setting the game has, in the book. With Sodium, its pages and every other mod's are
 * gathered by topic (Quality, Effects, Culling, Performance, Shaders, Misc: {@code client.perf.VideoTopic}), each topic a
 * leaf named in a pencilled row under the title and circled when open, each page a heading within it, and what Sight
 * and Comfort already hold left out; without Sodium, a leaf of vanilla's video options that Sight leaves out. With Iris,
 * the Shaders leaf opens with shaders on or off, the packs in the folder to choose among, the folder itself, and the
 * chosen pack's own option menus (the one screen left outside the book: each pack draws its own), Iris's own settings
 * after them. A leaf's options run down the left page and on to the right; a longer
 * one goes on to further spreads behind a pencilled arrow at the foot.
 */
final class VideoSpread {
    private final InkFlow flow;
    private final OptionInk ink;
    private List<InkLine.Leaf> leaves;
    private int leaf, from;
    /** Where each spread of the open leaf began, to step back. */
    private final List<Integer> starts = new ArrayList<>();

    VideoSpread(InkFlow flow, OptionInk ink) {
        this.flow = flow;
        this.ink = ink;
    }

    void turned() {
        reread();
        from = 0;
        starts.clear();
    }

    /** The options are read again (after a pack is chosen, or the graphics profile changes them). */
    void reread() { leaves = null; }

    void draw(LedgerCtx c) {
        if (leaves == null) {
            ink.reset();
            leaves = leaves();
        }
        leaf = Math.min(leaf, leaves.size() - 1);
        c.header(tr("settings.video"), c.lx());
        int y = names(c, c.top() + 21) + 4;
        List<InkLine> lines = leaves.get(leaf).lines();
        int next = flow.write(c, c.lx(), y, lines, from);
        int after = flow.write(c, c.rx(), c.top(), lines, next, c.bottom() - 12);
        int fy = c.bottom() - 8, rw = LedgerCtx.w();
        if (!starts.isEmpty()) arrow(c, c.rx(), fy, tr("settings.earlier"), () -> from = starts.remove(starts.size() - 1));
        if (after < lines.size()) {
            Component later = tr("settings.later");
            arrow(c, c.rx() + rw - c.font().width(later), fy, later, () -> {
                starts.add(from);
                from = after;
            });
        }
    }

    /** The leaves' names in a pencilled row, wrapping; returns the y under it. */
    private int names(LedgerCtx c, int y) {
        int x = c.lx(), right = c.lx() + LedgerCtx.w();
        for (int i = 0; i < leaves.size(); i++) {
            Component name = leaves.get(i).name();
            int w = c.font().width(name);
            if (x > c.lx() && x + w > right) {
                x = c.lx();
                y += 12;
            }
            boolean on = i == leaf, hover = !on && c.mouseX() >= x - 1 && c.mouseX() < x + w + 1 && c.mouseY() >= y - 2 && c.mouseY() < y + 9;
            if (on) InkFlow.ring(c.g(), x, y, w, RED_INK);
            c.text(name, x, y, on ? RED_INK : hover ? GOLD : FADED);
            int to = i;
            c.hot().add(x - 1, y - 2, w + 2, 11, on ? null : () -> {
                leaf = to;
                from = 0;
                starts.clear();
            }, null);
            x += w + 7;
        }
        return y + 11;
    }

    private static void arrow(LedgerCtx c, int x, int y, Component text, Runnable act) {
        int w = c.font().width(text);
        boolean hover = c.mouseX() >= x && c.mouseX() < x + w && c.mouseY() >= y - 1 && c.mouseY() < y + 9;
        c.text(text, x, y, hover ? GOLD : RED_INK);
        c.hot().add(x, y - 1, w, 10, act, null);
    }

    // ---- The leaves -----------------------------------------------------------------------------------------------

    /** Sodium's topics, the shader lines leading its Shaders leaf; without Sodium, vanilla's leftovers and Shaders. */
    private List<InkLine.Leaf> leaves() {
        List<InkLine> shaders = PerfClient.hasShaders() ? shaders() : List.of();
        List<InkLine.Leaf> out = new ArrayList<>(PerfClient.videoLeaves(shaders));
        if (out.isEmpty()) {
            Options o = Minecraft.getInstance().options;
            out.add(new InkLine.Leaf(tr("settings.video_more"), List.of(opt(o.biomeBlendRadius()), opt(o.mipmapLevels()),
                    opt(o.entityDistanceScaling()), opt(o.prioritizeChunkUpdates()))));
            if (!shaders.isEmpty()) out.add(new InkLine.Leaf(tr("settings.shaders"), shaders));
        }
        return out;
    }

    private List<InkLine> shaders() {
        List<InkLine> lines = new ArrayList<>();
        lines.add(new InkLine.Opt(OptionInstance.createBoolean("exile_core.ledger.settings.shaders_on", PerfClient.shadersOn(), on -> {
            PerfClient.shaders(on);
            reread();
        })));
        lines.add(InkLine.head("shader_packs"));
        String chosen = PerfClient.shadersOn() ? PerfClient.shaderPack() : "";
        for (String pack : PerfClient.shaderPacks()) {
            String name = pack.endsWith(".zip") ? pack.substring(0, pack.length() - 4) : pack;
            lines.add(new InkLine.Pick(Component.literal(name), null, pack.equals(chosen), () -> {
                PerfClient.chooseShaderPack(pack);
                reread();
            }));
        }
        Path folder = PerfClient.shaderFolder();
        if (folder != null) {
            lines.add(new InkLine.Link(tr("settings.link.shader_folder"), tr("settings.link.shader_folder.tip"),
                    () -> Util.getPlatform().openFile(folder.toFile())));
        }
        if (!chosen.isEmpty()) {
            lines.add(new InkLine.Link(tr("settings.link.shader_options"), tr("settings.link.shader_options.tip"), () -> {
                Minecraft mc = Minecraft.getInstance();
                Screen next = PerfClient.shadersScreen(mc.screen);
                if (next != null) mc.setScreen(next);
            }));
        }
        return lines;
    }
}
