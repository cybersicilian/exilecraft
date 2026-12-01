package com.cybersicilian.exile_core.vanity.dye.client;

import com.cybersicilian.exile_core.vanity.VanityItems.Place;
import com.cybersicilian.exile_core.vanity.dye.Dyes;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * A buffer source that draws one worn row in its dye. Asked for a textured entity render type ({@link
 * DyedRenderTypes#dyeable}), it hands out the dyed copy of it instead, so any model drawn through it is dyed: vanilla
 * armour and its trims, modded armour models, the cloak's banner. The glint and anything untextured pass through. A
 * look whose colour is per vertex gets a {@link TintingConsumer}; under a shader pack, or without the shader, every
 * look is a plain tint of its colour on the vanilla type.
 *
 * <p>A blend runs feet to head: each vertex is taken back to the wearer's model space (the pose when the row began)
 * and its height there, between {@code bottom} and {@code top} (model y points down), picks the colour.
 */
public final class DyedBuffers implements MultiBufferSource {
    /** The armour rows' height range in the player model's space: the feet, the top of the head. */
    private static final float BODY_BOTTOM = 1.5f, BODY_TOP = -0.5f;
    /** The cloak's, hanging from the shoulders. */
    private static final float CAPE_BOTTOM = 1.0f, CAPE_TOP = 0.0f;

    private static boolean swapped;

    private final MultiBufferSource inner;
    private final RowDye dye;
    private final Matrix4f toModel;
    private final float bottom, top;
    private final Vector3f scratch = new Vector3f();

    private DyedBuffers(MultiBufferSource inner, RowDye dye, PoseStack pose, float bottom, float top) {
        this.inner = inner;
        this.dye = dye;
        this.toModel = new Matrix4f(pose.last().pose()).invert();
        this.bottom = bottom;
        this.top = top;
    }

    /**
     * The armour layer begins a piece ({@code mixin/vanity/ArmorLayerDyeMixin}): the buffer to draw it through, dyed
     * when {@code wearer} is a player with a dye in that row. Pair with {@link #end}.
     */
    public static MultiBufferSource begin(MultiBufferSource buffer, PoseStack pose, LivingEntity wearer, EquipmentSlot slot) {
        Place row = Place.over(slot);
        MultiBufferSource dyed = row == null ? buffer : wrap(buffer, pose, wearer, row, BODY_BOTTOM, BODY_TOP);
        if (dyed != buffer) {
            CapturedBuffers.swap(dyed);
            swapped = true;
        }
        return dyed;
    }

    /** The armour layer finished the piece: mods' captured buffers go back. */
    public static void end() {
        if (!swapped) return;
        CapturedBuffers.restore();
        swapped = false;
    }

    /** The buffer the cloak draws through: dyed by the cape row's dye. */
    public static MultiBufferSource cape(MultiBufferSource buffer, PoseStack pose, Player wearer) {
        return wrap(buffer, pose, wearer, Place.CAPE, CAPE_BOTTOM, CAPE_TOP);
    }

    private static MultiBufferSource wrap(MultiBufferSource buffer, PoseStack pose, LivingEntity wearer, Place row, float bottom, float top) {
        if (!(wearer instanceof Player p)) return buffer;
        ItemStack stack = Dyes.dye(p, row);
        RowDye dye = stack.isEmpty() ? null : RowDye.of(stack, wearer);
        return dye == null ? buffer : new DyedBuffers(buffer, dye, pose, bottom, top);
    }

    @Override
    public VertexConsumer getBuffer(RenderType type) {
        if (!DyedRenderTypes.dyeable(type)) return inner.getBuffer(type);
        if (!DyeShader.usable()) return new TintingConsumer(inner.getBuffer(type), this, true);
        VertexConsumer out = inner.getBuffer(DyedRenderTypes.of(type, dye.look()));
        return dye.look().program().vertex ? new TintingConsumer(out, this, false) : out;
    }

    /** The dye's colour for a vertex at ({@code x}, {@code y}, {@code z}) as drawn (0xRRGGBB). */
    int colourAt(float x, float y, float z) {
        if (dye.blend() == null) return dye.colour();
        float modelY = toModel.transformPosition(x, y, z, scratch).y;
        return dye.at((bottom - modelY) / (bottom - top));
    }
}
