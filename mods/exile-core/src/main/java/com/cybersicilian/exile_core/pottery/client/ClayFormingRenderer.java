package com.cybersicilian.exile_core.pottery.client;

import com.cybersicilian.exile.rules.pottery.ClayForm;
import com.cybersicilian.exile.rules.pottery.ClayPattern;
import com.cybersicilian.exile_core.pottery.ClayFormingBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * The clay being formed: every laid voxel as a little block of clay (inner faces skipped), the working layer's
 * still-missing cells as a pale ghost, the layers above it fainter still (the whole form, #286), and clay the form
 * doesn't want tinted red, throbbing slowly so the spots to pinch catch the eye from any side. The one voxel a pinch
 * would take is outlined by {@link ClayAim}.
 *
 * <p>Pressing and pinching are animated (Ian, 2026-11-29). The renderer remembers each spot's last-seen voxels and,
 * when a sync adds or removes one, plays a short tween: a pressed voxel lands squashed flat and wide and springs up
 * to a cube; a pinched one lifts off and shrinks away. Client-only memory, keyed weakly by block entity.
 */
public class ClayFormingRenderer implements BlockEntityRenderer<ClayFormingBlockEntity> {
    private static final float V = 1f / ClayPattern.SIZE;
    private static final int CLAY = 0xFFFFFFFF;
    /** Clay to pinch away: throbs between these two reds, once a second. */
    private static final int WRONG = 0xFFE07060, WRONG_HOT = 0xFFFF3A28;
    private static final int GHOST = 0x60FFFFFF;
    /** The layers above the working one, fainter still: the whole form in view, so pieces that start alike differ. */
    private static final int FAINT = 0x22FFFFFF;
    /** Tween lengths, in ticks. */
    private static final float PRESS_TICKS = 5f, PINCH_TICKS = 6f;
    /** More voxels than this changing in one sync is a load or a reset, not a hand: no tween. */
    private static final int MAX_TWEENED = 2;

    private record Tween(int x, int y, int z, boolean press, long start) {}

    private static final class Memory {
        long[] layers;
        long seen;
        final List<Tween> tweens = new ArrayList<>();
    }

    private final Map<ClayFormingBlockEntity, Memory> memory = new WeakHashMap<>();

    @Override
    public void render(ClayFormingBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        ClayForm form = be.form();
        ClayPattern pattern = be.pattern();
        TextureAtlasSprite clay = Boxes.sprite(Boxes.CLAY);
        PoseStack.Pose p = pose.last();
        int working = pattern == null ? -1 : form.workingLayer(pattern);
        float now = be.getLevel() == null ? 0 : be.getLevel().getGameTime() + partialTick;
        Memory mem = remember(be, form, (long) now);

        int wrongColour = mix(WRONG, WRONG_HOT, 0.5f + 0.5f * (float) Math.sin(now * Math.PI / 10f));
        VertexConsumer solid = buffers.getBuffer(RenderType.cutout());
        for (int y = 0; y < ClayPattern.MAX_LAYERS; y++) {
            long layer = form.layer(y);
            if (layer == 0) continue;
            long wrong = pattern == null ? 0 : form.extra(pattern, y);
            for (int z = 0; z < ClayPattern.SIZE; z++) {
                for (int x = 0; x < ClayPattern.SIZE; x++) {
                    if ((layer & ClayPattern.bit(x, z)) == 0) continue;
                    int faces = 0;
                    for (Direction d : Direction.values()) {
                        if (!form.get(x + d.getStepX(), y + d.getStepY(), z + d.getStepZ())) faces |= 1 << d.ordinal();
                    }
                    int colour = (wrong & ClayPattern.bit(x, z)) != 0 ? wrongColour : CLAY;
                    Tween tw = tweenAt(mem, x, y, z, true);
                    if (tw != null) {
                        pressed(solid, p, clay, x, y, z, (now - tw.start()) / PRESS_TICKS, colour, light);
                        continue;
                    }
                    Boxes.box(solid, p, clay, x * V, y * V, z * V, (x + 1) * V, (y + 1) * V, (z + 1) * V,
                            colour, light, OverlayTexture.NO_OVERLAY, faces);
                }
            }
        }

        for (Tween tw : mem.tweens) {
            if (!tw.press()) pinched(solid, p, clay, tw.x(), tw.y(), tw.z(), (now - tw.start()) / PINCH_TICKS, light);
        }

        if (working < 0) return;
        VertexConsumer glass = buffers.getBuffer(Sheets.translucentCullBlockSheet());
        for (int y = working; y < pattern.height(); y++) {
            ghost(glass, p, clay, form.missing(pattern, y), y, y == working ? GHOST : FAINT, light);
        }
    }

    /** Blends two opaque colours, {@code t} from 0 (a) to 1 (b). */
    private static int mix(int a, int b, float t) {
        int r = Math.round(((a >> 16) & 0xFF) + (((b >> 16) & 0xFF) - ((a >> 16) & 0xFF)) * t);
        int g = Math.round(((a >> 8) & 0xFF) + (((b >> 8) & 0xFF) - ((a >> 8) & 0xFF)) * t);
        int bl = Math.round((a & 0xFF) + ((b & 0xFF) - (a & 0xFF)) * t);
        return 0xFF000000 | r << 16 | g << 8 | bl;
    }

    /** One layer's still-missing cells as pale, slightly inset boxes. */
    private static void ghost(VertexConsumer vc, PoseStack.Pose p, TextureAtlasSprite s, long cells, int y, int colour, int light) {
        if (cells == 0) return;
        float inset = 0.15f * V;
        for (int z = 0; z < ClayPattern.SIZE; z++) {
            for (int x = 0; x < ClayPattern.SIZE; x++) {
                if ((cells & ClayPattern.bit(x, z)) == 0) continue;
                Boxes.box(vc, p, s, x * V + inset, y * V, z * V + inset, (x + 1) * V - inset,
                        (y + 1) * V - inset, (z + 1) * V - inset, colour, light, OverlayTexture.NO_OVERLAY, Boxes.ALL);
            }
        }
    }

    /** Diffs this spot's voxels against the last frame's, starting tweens for a voxel or two pressed or pinched. */
    private Memory remember(ClayFormingBlockEntity be, ClayForm form, long now) {
        long[] layers = form.layers();
        Memory mem = memory.get(be);
        if (mem == null) {
            mem = new Memory();
            mem.layers = layers;
            mem.seen = now;
            memory.put(be, mem);
            return mem;
        }
        mem.tweens.removeIf(t -> now - t.start() > Math.max(PRESS_TICKS, PINCH_TICKS));
        // off screen for a while: catch up silently rather than replaying stale presses
        boolean fresh = now - mem.seen <= 3;
        if (fresh && !java.util.Arrays.equals(layers, mem.layers)) {
            List<Tween> found = new ArrayList<>();
            for (int y = 0; y < Math.min(layers.length, mem.layers.length); y++) {
                long added = layers[y] & ~mem.layers[y], removed = mem.layers[y] & ~layers[y];
                for (int z = 0; z < ClayPattern.SIZE; z++) {
                    for (int x = 0; x < ClayPattern.SIZE; x++) {
                        long bit = ClayPattern.bit(x, z);
                        if ((added & bit) != 0) found.add(new Tween(x, y, z, true, now));
                        if ((removed & bit) != 0) found.add(new Tween(x, y, z, false, now));
                    }
                }
            }
            if (found.size() <= MAX_TWEENED) mem.tweens.addAll(found);
        }
        mem.layers = layers;
        mem.seen = now;
        return mem;
    }

    private static Tween tweenAt(Memory mem, int x, int y, int z, boolean press) {
        for (Tween t : mem.tweens) {
            if (t.press() == press && t.x() == x && t.y() == y && t.z() == z) return t;
        }
        return null;
    }

    /** A pressed voxel: lands flat and wide, springs up past a cube and settles (t from 0 to 1). */
    private static void pressed(VertexConsumer vc, PoseStack.Pose p, TextureAtlasSprite s, int x, int y, int z, float t,
                                int colour, int light) {
        t = Math.max(0f, Math.min(1f, t));
        float spring = 1f + 0.12f * (float) Math.sin(t * Math.PI) - 0.45f * (1f - t) * (1f - t);
        float sy = Math.max(0.3f, spring), sxz = 1f + 0.3f * (1f - t) * (1f - t);
        float half = V * sxz / 2f, cx = (x + 0.5f) * V, cz = (z + 0.5f) * V;
        Boxes.box(vc, p, s, cx - half, y * V, cz - half, cx + half, y * V + V * sy, cz + half, colour, light,
                OverlayTexture.NO_OVERLAY, Boxes.ALL);
    }

    /** A pinched-off voxel: lifts, tips and shrinks away (t from 0 to 1). */
    private static void pinched(VertexConsumer vc, PoseStack.Pose p, TextureAtlasSprite s, int x, int y, int z, float t, int light) {
        if (t < 0f || t >= 1f) return;
        float k = 1f - t, half = V * k / 2f, cx = (x + 0.5f) * V, cz = (z + 0.5f) * V;
        float lift = V * (0.4f + 1.6f * t);
        Boxes.box(vc, p, s, cx - half, y * V + lift, cz - half, cx + half, y * V + lift + V * k, cz + half, CLAY, light,
                OverlayTexture.NO_OVERLAY, Boxes.ALL);
    }
}
