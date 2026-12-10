package com.cybersicilian.exile_core.vanity.dye.client;

import com.cybersicilian.exile_core.render.client.TintingConsumer;
import com.cybersicilian.exile_core.vanity.VanityItems.Place;
import com.cybersicilian.exile_core.vanity.dye.Dyes;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import javax.annotation.Nullable;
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
 * look whose colour is per vertex is recoloured by the shared {@link TintingConsumer}; under a shader pack, or without
 * the shader, every look is a plain tint of its colour on the vanilla type.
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
        return begin(buffer, pose, wearer, Place.over(slot));
    }

    /** {@link #begin(MultiBufferSource, PoseStack, LivingEntity, EquipmentSlot)} for a vanity row by place (none: undyed). */
    public static MultiBufferSource begin(MultiBufferSource buffer, PoseStack pose, LivingEntity wearer, Place row) {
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

    /**
     * The buffer a whole thing draws through in {@code dye} (#1538): a companion or mount ({@code wearer}, its height
     * {@code bottom} to {@code top} in the pose given, y up), or a dyed piece drawn by the item renderer (no wearer).
     * Empty or no dye: {@code buffer} as it is.
     */
    public static MultiBufferSource whole(MultiBufferSource buffer, PoseStack pose, ItemStack dye, @Nullable LivingEntity wearer,
                                          float bottom, float top) {
        RowDye d = dye.isEmpty() ? null : RowDye.of(dye, wearer);
        return d == null ? buffer : new DyedBuffers(buffer, d, pose, bottom, top);
    }

    /**
     * The buffer a worn piece draws through in {@code dye}, in the wearer's model space as a render layer has it (an
     * Accessories piece with a model of its own, #3181): a blend runs feet to the top of the head. Empty or no dye:
     * {@code buffer} as it is.
     */
    public static MultiBufferSource worn(MultiBufferSource buffer, PoseStack pose, ItemStack dye, @Nullable LivingEntity wearer) {
        return whole(buffer, pose, dye, wearer, BODY_BOTTOM, BODY_TOP);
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
        if (!DyeShader.usable()) return tint(inner.getBuffer(type), true);
        VertexConsumer out = inner.getBuffer(DyedRenderTypes.of(type, dye.look()));
        return dye.look().program().vertex ? tint(out, false) : out;
    }

    /**
     * Each vertex in its dye colour ({@link #colourAt}). For the dye shader's vertex looks the dye colour replaces the
     * vertex colour, scaled by that colour's lightness (so a dark leather or a banner's dark pattern stays darker);
     * under a shader pack it multiplies the vertex colour, as vanilla tints leather.
     */
    private VertexConsumer tint(VertexConsumer out, boolean multiply) {
        return new TintingConsumer().recolour(out, (argb, x, y, z) -> {
            int c = colourAt(x, y, z);
            if (multiply) return TintingConsumer.multiply(argb, c);
            float k = 0.25f + 0.75f * (0.299f * (argb >> 16 & 0xFF) + 0.587f * (argb >> 8 & 0xFF) + 0.114f * (argb & 0xFF)) / 255f;
            return argb & 0xFF000000 | (int) ((c >> 16 & 0xFF) * k) << 16 | (int) ((c >> 8 & 0xFF) * k) << 8 | (int) ((c & 0xFF) * k);
        }, TintingConsumer.KEEP_LIGHT);
    }

    /** The dye's colour for a vertex at ({@code x}, {@code y}, {@code z}) as drawn (0xRRGGBB). */
    int colourAt(float x, float y, float z) {
        if (dye.blend() == null) return dye.colour();
        float modelY = toModel.transformPosition(x, y, z, scratch).y;
        return dye.at((bottom - modelY) / (bottom - top));
    }
}
