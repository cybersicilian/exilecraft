package com.cybersicilian.exile_core.compat.computercraft;

import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/** A local marker carries the camera. The player stays at the controls and remains vulnerable. */
final class TurtleView extends Screen {
    private final int id;
    private final Entity camera;
    private final CameraType original;
    private final KeyMapping[] keys;
    private int remaining;
    private boolean ended;

    private TurtleView(Minecraft mc, Entity camera, int id) {
        super(Component.translatable("exile_core.programming.drive"));
        this.camera = camera;
        this.id = id;
        original = mc.options.getCameraType();
        var o = mc.options;
        keys = new KeyMapping[]{o.keyUp, o.keyDown, o.keyLeft, o.keyRight, o.keyJump, o.keyShift};
    }

    static void receive(TurtleDrive.View v) {
        var mc = Minecraft.getInstance();
        if (mc.screen instanceof TurtleView active && active.id == v.session()) {
            if (v.ticks() <= 0) {
                active.ended = true;
                active.onClose();
            } else active.move(v);
            return;
        }
        // A delayed update cannot reopen a dismissed session.
        if (v.ticks() != TurtleDrive.DURATION || mc.level == null || mc.player == null) return;
        var entity = EntityType.MARKER.create(mc.level);
        if (mc.screen != null || mc.getCameraEntity() != mc.player || entity == null) {
            PacketDistributor.sendToServer(new TurtleDrive.Key(v.session(), 0));
            return;
        }
        var view = new TurtleView(mc, entity, v.session());
        view.move(v);
        mc.setScreen(view);
        if (mc.screen == view) {
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            mc.setCameraEntity(entity);
            PacketDistributor.sendToServer(new TurtleDrive.Key(v.session(), TurtleDrive.OPENED));
        } else PacketDistributor.sendToServer(new TurtleDrive.Key(v.session(), 0));
    }

    private void move(TurtleDrive.View v) {
        remaining = v.ticks();
        Direction facing = Direction.from3DDataValue(v.facing());
        Vec3 pos = v.at().getCenter().add(0, .28, 0).relative(facing, .48);
        camera.setPos(pos);
        camera.xOld = camera.xo = pos.x;
        camera.yOld = camera.yo = pos.y;
        camera.zOld = camera.zo = pos.z;
        camera.setYRot(facing.toYRot());
        camera.yRotO = facing.toYRot();
        camera.setXRot(0);
        camera.xRotO = 0;
    }

    @Override public void tick() {
        if (--remaining <= 0 || minecraft.level != camera.level() || minecraft.getCameraEntity() != camera
                || minecraft.player == null || !minecraft.player.isAlive()) onClose();
    }

    @Override public void removed() {
        if (minecraft.player != null && minecraft.getCameraEntity() == camera) minecraft.setCameraEntity(minecraft.player);
        if (minecraft.options.getCameraType() == CameraType.FIRST_PERSON) minecraft.options.setCameraType(original);
        if (!ended && minecraft.getConnection() != null) PacketDistributor.sendToServer(new TurtleDrive.Key(id, 0));
        ended = true;
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override public boolean keyPressed(int key, int scan, int mods) {
        if (key == 256) return super.keyPressed(key, scan, mods);
        for (int i = 0; i < keys.length; i++) if (keys[i].matches(key, scan)) return send(i);
        return super.keyPressed(key, scan, mods);
    }

    @Override public boolean mouseClicked(double x, double y, int button) {
        for (int i = 0; i < keys.length; i++) if (keys[i].matchesMouse(button)) return send(i);
        return super.mouseClicked(x, y, button);
    }

    private boolean send(int index) {
        PacketDistributor.sendToServer(new TurtleDrive.Key(id, index + 1));
        return true;
    }

    @Override public void renderBackground(GuiGraphics g, int x, int y, float partial) {}

    @Override public void render(GuiGraphics g, int x, int y, float partial) {
        var label = Component.translatable("exile_core.programming.time", (remaining + 19) / 20);
        g.drawCenteredString(font, label, width / 2, 12, 0xfff2d4);
        var help = Component.translatable("exile_core.programming.keys",
                keys[0].getTranslatedKeyMessage(), keys[1].getTranslatedKeyMessage(),
                keys[2].getTranslatedKeyMessage(), keys[3].getTranslatedKeyMessage(),
                keys[4].getTranslatedKeyMessage(), keys[5].getTranslatedKeyMessage());
        var lines = font.split(help, Math.max(70, width - 20));
        int top = height - lines.size() * 10 - 10;
        g.fill(4, top - 4, width - 4, height - 6, 0xa0000000);
        for (var line : lines) {
            g.drawCenteredString(font, line, width / 2, top, 0xffffff);
            top += 10;
        }
    }
}
