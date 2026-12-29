package com.cybersicilian.exile_core.storage.client;

import com.cybersicilian.exile_core.storage.Bookcases;
import com.cybersicilian.exile_core.ui.client.dusk.Dusk;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Vector4f;

/** Jade supplies a filtered name. The level pass finds its spine, the HUD draws at a readable size. */
public final class BookTitle {
    private record Read(BlockPos pos, Direction side, int slot, Component name, long until) {}
    private record Label(float x, float y, Component name) {}
    private static Read read;
    private static Label label;

    private BookTitle() {}

    static void clear() {
        read = null;
        label = null;
    }

    public static void show(BlockPos pos, Direction side, int slot, Component name) {
        var level = Minecraft.getInstance().level;
        if (level != null) read = new Read(pos.immutable(), side, slot, name, level.getGameTime() + 4);
    }

    static void project(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_WEATHER) return;
        label = null;
        var mc = Minecraft.getInstance();
        Read r = read;
        if (r == null) return;
        if (mc.level == null || mc.screen != null || mc.options.hideGui || mc.level.getGameTime() > r.until
                || !(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK
                || !r.pos.equals(hit.getBlockPos()) || r.side != hit.getDirection()
                || Bookcases.target(mc.level.getBlockState(r.pos), hit) != r.slot) {
            read = null;
            return;
        }
        boolean chiseled = mc.level.getBlockState(r.pos).is(Blocks.CHISELED_BOOKSHELF);
        Vec3 top = BookcaseModel.spineTop(r.pos, r.side, r.slot, chiseled);
        if (top == null) {
            read = null;
            return;
        }
        Vec3 to = top.add(Vec3.atLowerCornerOf(r.pos)).subtract(event.getCamera().getPosition());
        var clip = new Vector4f((float) to.x, (float) to.y, (float) to.z, 1)
                .mul(event.getModelViewMatrix()).mul(event.getProjectionMatrix());
        if (clip.w > 0 && Math.abs(clip.x) <= clip.w && Math.abs(clip.y) <= clip.w) {
            label = new Label((1 + clip.x / clip.w) / 2, (1 - clip.y / clip.w) / 2, r.name);
        }
    }

    static void draw(RenderGuiEvent.Post event) {
        Label l = label;
        label = null;
        if (l == null) return;
        var g = event.getGuiGraphics();
        var font = Minecraft.getInstance().font;
        var lines = font.split(l.name, Math.max(1, Math.min(200, g.guiWidth() - 16)));
        if (lines.isEmpty()) return;
        int width = lines.stream().mapToInt(font::width).max().orElse(0) + 10;
        int height = lines.size() * font.lineHeight + 6;
        int anchor = Math.round(l.x * g.guiWidth());
        int x = Math.clamp(anchor - width / 2, 2, Math.max(2, g.guiWidth() - width - 2));
        int y = Math.max(2, Math.round(l.y * g.guiHeight()) - height - 5);
        g.fill(x, y, x + width, y + height, 0xEE000000 | Dusk.PANEL);
        g.renderOutline(x, y, width, height, 0xFF000000 | Dusk.LINE);
        int tip = Math.clamp(anchor, x + 3, x + width - 4);
        for (int i = 0; i < 3; i++) {
            g.fill(tip - 2 + i, y + height + i, tip + 3 - i, y + height + i + 1, 0xFF000000 | Dusk.GILT);
        }
        for (int i = 0; i < lines.size(); i++) {
            var line = lines.get(i);
            g.drawString(font, line, x + (width - font.width(line)) / 2, y + 4 + i * font.lineHeight, Dusk.TEXT, false);
        }
    }
}
