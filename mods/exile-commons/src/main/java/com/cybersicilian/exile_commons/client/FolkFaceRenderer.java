package com.cybersicilian.exile_commons.client;

import com.cybersicilian.exile.rules.look.Layers;
import com.cybersicilian.exile.rules.look.LookKit;
import com.cybersicilian.exile_commons.look.FolkFace;
import com.cybersicilian.exile_commons.look.Looks;
import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import com.cybersicilian.exile_core.character.client.LookKitLoader;
import com.cybersicilian.exile_core.look.client.LookBaker;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.SkullModelBase;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.SkullBlockRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.SkullBlock;

/**
 * Draws a face item ({@link FolkFace}, #2146) as vanilla draws a player head: the skull model wearing the person's look,
 * baked from the look kit as {@link FolkRenderer} bakes the whole body. A look not baked yet shows the plain skin for a
 * frame or two ({@link LookBaker#ready}), so a board of thirty faces bakes over a few frames, not in one stall.
 */
@net.neoforged.fml.common.EventBusSubscriber(modid = com.cybersicilian.exile_commons.ExileCommons.MOD_ID,
        value = net.neoforged.api.distmarker.Dist.CLIENT)
public final class FolkFaceRenderer extends BlockEntityWithoutLevelRenderer {
    private static final ResourceLocation FALLBACK = ResourceLocation.withDefaultNamespace("textures/entity/player/wide/steve.png");
    /** Faces kept between frames: picking a look is not free, and a board asks for every face every frame. */
    private static final int KEPT = 256;
    private static final Map<FolkFace, Layers> LAYERS = new HashMap<>();
    @Nullable private static LookKit keptKit;
    @Nullable private static Looks keptLooks;
    @Nullable private Map<SkullBlock.Type, SkullModelBase> models;

    @net.neoforged.bus.api.SubscribeEvent
    public static void diary(net.neoforged.fml.event.lifecycle.FMLClientSetupEvent event) {
        event.enqueueWork(() -> com.cybersicilian.exile_core.ledger.client.DiaryPortrait.register(tag ->
                FolkFace.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, tag).result()
                        .<java.util.function.Supplier<ResourceLocation>>map(face -> () -> {
                            var skin = texture(face);
                            return FALLBACK.equals(skin) ? null : skin;
                        }).orElse(null)));
    }

    FolkFaceRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext ctx, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (models == null) models = SkullBlockRenderer.createSkullRenderers(Minecraft.getInstance().getEntityModels());
        SkullModelBase model = models.get(SkullBlock.Types.PLAYER);
        if (model == null) return;
        FolkFace face = stack.get(CommonsRegistries.FOLK_FACE.get());
        SkullBlockRenderer.renderSkull(null, 180f, 0f, pose, buffers, light, model, RenderType.entityCutoutNoCullZOffset(texture(face)));
    }

    /** The face's baked look, or the plain skin while there is none to draw yet. */
    private static ResourceLocation texture(@Nullable FolkFace face) {
        if (face == null) return FALLBACK;
        LookKit kit = LookKitLoader.current();
        Looks looks = LooksLoader.current();
        if (kit != keptKit || looks != keptLooks || LAYERS.size() > KEPT) {
            LAYERS.clear();
            keptKit = kit;
            keptLooks = looks;
        }
        Layers layers = LAYERS.computeIfAbsent(face, f -> kit.layers(looks.pick(kit, f.who()).body())
                .orElseGet(() -> new Layers("", List.of())));
        return LookBaker.prepare(layers, FALLBACK, false) ? LookBaker.texture(layers, FALLBACK) : FALLBACK;
    }
}
