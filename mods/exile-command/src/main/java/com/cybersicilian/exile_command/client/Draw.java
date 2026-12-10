package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile_command.role.Roles;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.phys.Vec3;

/** The view's 2D marks over the world: rings on the ground, dotted paths, health bars, alert arrows, the compass. */
final class Draw {
    private Draw() {
    }

    /** A unit's name for the view: its own name, else its trade ("Builder"), else its kind. */
    static Component name(PathfinderMob e) {
        if (e.hasCustomName()) return e.getDisplayName();
        return Roles.profession(e).filter(p -> !p.isEmpty())
                .<Component>map(p -> Component.literal(Character.toUpperCase(p.charAt(0)) + p.substring(1).replace('_', ' ')))
                .orElse(e.getType().getDescription());
    }

    /** A ring of dots on the ground round {@code center}. */
    static void ring(GuiGraphics g, int w, int h, Vec3 center, double radius, int color) {
        ring(g, w, h, center, radius, color, 16);
    }

    /** A ring of {@code dots} dots on the ground round {@code center} (more for a wide ring). */
    static void ring(GuiGraphics g, int w, int h, Vec3 center, double radius, int color, int dots) {
        for (int i = 0; i < dots; i++) {
            double a = Math.PI * 2 * i / dots;
            double[] p = TacticalView.project(center.add(Math.cos(a) * radius, 0, Math.sin(a) * radius), w, h);
            if (p != null) g.fill((int) p[0] - 1, (int) p[1] - 1, (int) p[0] + 1, (int) p[1] + 1, color);
        }
    }

    /** A dotted line between two world points, sampled every half block. */
    static void path(GuiGraphics g, int w, int h, Vec3 a, Vec3 b, int color) {
        int steps = Math.max(1, (int) (a.distanceTo(b) * 2));
        for (int i = 0; i <= steps; i += 2) {
            double[] p = TacticalView.project(a.lerp(b, (double) i / steps), w, h);
            if (p != null) g.fill((int) p[0], (int) p[1], (int) p[0] + 1, (int) p[1] + 1, color);
        }
    }

    static void healthBar(GuiGraphics g, int w, int h, Vec3 head, float health, float max) {
        double[] p = TacticalView.project(head, w, h);
        if (p == null) return;
        int x = (int) p[0] - 8, y = (int) p[1];
        float f = Mth.clamp(health / Math.max(1F, max), 0, 1);
        int color = f > 0.5F ? 0xFF55DD55 : f > 0.25F ? 0xFFDDDD55 : 0xFFDD5555;
        g.fill(x - 1, y - 1, x + 17, y + 2, 0xAA000000);
        g.fill(x, y, x + Math.round(16 * f), y + 1, color);
    }

    static void healthBar(GuiGraphics g, int w, int h, LivingEntity e, Vec3 head) {
        healthBar(g, w, h, head, e.getHealth(), e.getMaxHealth());
    }

    /**
     * An arrow near the screen's edge pointing round to {@code target}, for a unit under attack out of view:
     * ahead is up, right is right, behind is down.
     */
    static void edgeArrow(GuiGraphics g, int w, int h, Vec3 camera, float viewYaw, Vec3 target, int color) {
        float rel = Mth.wrapDegrees(bearing(camera, target) - viewYaw);
        double a = Math.toRadians(rel);
        double cx = w / 2.0, cy = h / 2.0, rx = w / 2.0 - 14, ry = h / 2.0 - 14;
        int x = (int) (cx + Math.sin(a) * rx), y = (int) (cy - Math.cos(a) * ry);
        for (int i = 0; i < 5; i++) {
            // A small wedge: widest at the back, a point toward the unit.
            int bx = x - (int) (Math.sin(a) * i * 2), by = y + (int) (Math.cos(a) * i * 2);
            g.fill(bx - i, by - i, bx + i + 1, by + i + 1, color);
        }
    }

    /** Yaw (Minecraft's: 0 south, 90 west) that faces {@code to} from {@code from}. */
    static float bearing(Vec3 from, Vec3 to) {
        return (float) (Mth.atan2(to.z - from.z, to.x - from.x) * Mth.RAD_TO_DEG) - 90F;
    }

    /** The compass strip along the top: the eight points and ticks every 15 degrees of heading round the view's yaw. */
    static void compass(GuiGraphics g, Font font, int w, float yaw) {
        String[] names = {"S", "SW", "W", "NW", "N", "NE", "E", "SE"};
        int cx = w / 2, half = 120, y = 4;
        g.fill(cx - half, y, cx + half, y + 12, 0x66000000);
        int first = Mth.ceil((yaw - 90) / 15F) * 15;
        for (int heading = first; heading <= yaw + 90; heading += 15) {
            int x = cx + Math.round((heading - yaw) * half / 90F);
            int h = Math.floorMod(heading, 360);
            if (h % 45 == 0) {
                String n = names[h / 45];
                g.drawString(font, n, x - font.width(n) / 2, y + 2, n.length() == 1 ? 0xFFFFD27F : 0xFFDDDDDD);
            } else {
                g.fill(x, y + 4, x + 1, y + 8, 0xFFAAAAAA);
            }
        }
        g.fill(cx, y + 12, cx + 1, y + 15, 0xFFFFFFFF);
    }
}
