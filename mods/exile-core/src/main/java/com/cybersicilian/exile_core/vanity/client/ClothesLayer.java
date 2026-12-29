package com.cybersicilian.exile_core.vanity.client;

import com.cybersicilian.exile.rules.look.Layers;
import com.cybersicilian.exile.rules.look.LookKit;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.character.client.Legless;
import com.cybersicilian.exile_core.character.client.OutfitFit;
import com.cybersicilian.exile_core.character.client.SleeperSkins;
import com.cybersicilian.exile_core.look.client.LookBaker;
import com.cybersicilian.exile_core.look.client.Shapes;
import com.cybersicilian.exile_core.look.client.WornMesh;
import com.cybersicilian.exile_core.vanity.Clothes;
import com.cybersicilian.exile_core.vanity.ClothesItem;
import com.cybersicilian.exile_core.vanity.Vanity;
import com.cybersicilian.exile_core.vanity.VanityItems.Place;
import com.cybersicilian.exile_core.vanity.dye.client.DyedBuffers;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.world.item.ItemStack;

/** Draws the clothes in a player's vanity places ({@link ClothesItem}), each row in its dye, a hidden row not at all. */
public final class ClothesLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    /** Inside out: what is worn over something is drawn after it. */
    private static final Place[] ROWS = {Place.FEET, Place.LEGS, Place.WAIST, Place.CHEST, Place.HANDS, Place.NECK, Place.HEAD, Place.FACE};

    public ClothesLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) { super(parent); }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffer, int light, AbstractClientPlayer p, float limbSwing,
                       float limbSwingAmount, float partialTicks, float ageInTicks, float netHeadYaw, float headPitch) {
        if (p.isInvisible()) return;
        boolean slim = false, legless = false;
        List<String> cuts = null;
        for (Place row : ROWS) {
            ItemStack s = shown(p, row);
            if (!(s.getItem() instanceof ClothesItem item)) continue;
            if (cuts == null) {
                slim = p.getSkin().model() == PlayerSkin.Model.SLIM;
                List<LookKit.Worn> look = p.hasData(Characters.DATA.get())
                        ? SleeperSkins.shapes(p.getData(Characters.DATA).look()) : List.of();
                legless = Legless.of(look);
                cuts = OutfitFit.of(p).garmentCuts(look);
            }
            if (legless && bare(item)) continue;
            MultiBufferSource dyed = DyedBuffers.begin(buffer, pose, p, row);
            try {
                drawFitted(pose, dyed, getParentModel(), s, item, slim, ageInTicks, limbSwingAmount, light, cuts);
            } finally {
                DyedBuffers.end();
            }
        }
    }

    private static ItemStack shown(AbstractClientPlayer p, Place row) {
        return row.over != null ? Vanity.shown(p, row.over, ItemStack.EMPTY) : Vanity.worn(p, row);
    }

    /** The shapes of the garments this player shows, for the look's parts to part round (FeatureLayer). */
    public static List<String> shapes(AbstractClientPlayer p, List<LookKit.Worn> look) {
        List<String> out = new ArrayList<>();
        collectShapes(p, look, out);
        return List.copyOf(out);
    }

    /** Append current visible shapes in draw order without retaining live stacks. */
    public static void collectShapes(AbstractClientPlayer p, List<LookKit.Worn> look, List<String> out) {
        boolean legless = Legless.of(look);
        for (Place row : ROWS) {
            if (shown(p, row).getItem() instanceof ClothesItem c && !(legless && bare(c))) out.add(c.piece().shape());
        }
    }

    /** The shapes of the garments among these stacks that are drawn on a body wearing {@code look}. */
    public static List<String> shapes(Collection<ItemStack> stacks, List<LookKit.Worn> look) {
        boolean legless = Legless.of(look);
        return stacks.stream().filter(s -> s.getItem() instanceof ClothesItem c && !(legless && bare(c)))
                .map(s -> ((ClothesItem) s.getItem()).piece().shape()).toList();
    }

    /** Whether a garment is one a body on a tail leaves off: trousers and footwear ({@link Legless#bare}). */
    private static boolean bare(ClothesItem c) {
        return Legless.bare(WornMesh.Fit.valueOf(c.piece().place().name()));
    }

    /** Draws a garment on a model as it is posed; nothing when the stack is not one. */
    public static void draw(PoseStack pose, MultiBufferSource buffer, HumanoidModel<?> model, ItemStack stack, boolean slim,
                            float age, float walk, int light) {
        draw(pose, buffer, model, stack, slim, age, walk, light, List.of());
    }

    /** The same, its boxes cut round the firmer parts of the look it is worn on: a brim parts round ears and horns. */
    public static void draw(PoseStack pose, MultiBufferSource buffer, HumanoidModel<?> model, ItemStack stack, boolean slim,
                            float age, float walk, int light, List<LookKit.Worn> on) {
        if (!(stack.getItem() instanceof ClothesItem item) || bare(item) && Legless.of(on)) return;
        drawFitted(pose, buffer, model, stack, item, slim, age, walk, light,
                LookKit.around(LookKit.garment(item.piece().shape()), on));
    }

    private static void drawFitted(PoseStack pose, MultiBufferSource buffer, HumanoidModel<?> model, ItemStack stack,
                                   ClothesItem item, boolean slim, float age, float walk, int light, List<String> cuts) {
        Dressed d = DRESSED.computeIfAbsent(new Key(item, item.colour(stack), item.second(stack), slim), ClothesLayer::dress);
        Layers look = d.look();
        String shape = item.piece().shape();
        Shapes.garment(shape, d.fit(), look, slim, cuts)
                .ifPresent(mesh -> mesh.draw(pose, buffer.getBuffer(RenderType.entityCutoutNoCull(LookBaker.texture(look, null))),
                        model, age, Math.min(walk, 1), false, light, OverlayTexture.NO_OVERLAY));
    }

    /**
     * The layers a garment's texture is baked from, or empty when the stack is not one drawn on a body wearing {@code on}:
     * what a figure prepares before it draws (SleeperSkins#prepared, #3075).
     */
    public static Optional<Layers> layers(ItemStack stack, boolean slim, List<LookKit.Worn> on) {
        if (!(stack.getItem() instanceof ClothesItem item) || bare(item) && Legless.of(on)) return Optional.empty();
        return Optional.of(DRESSED.computeIfAbsent(new Key(item, item.colour(stack), item.second(stack), slim), ClothesLayer::dress).look());
    }

    /** Whether what a head place shows hides the crown of the head, and the hair standing on it. */
    public static boolean coversCrown(ItemStack head) {
        return !head.isEmpty() && (!(head.getItem() instanceof ClothesItem c) || c.piece().covers());
    }

    /** A garment as drawn: its piece, its two cloth colours and the arms' build. */
    private record Key(ClothesItem item, int colour, int second, boolean slim) {}

    private record Dressed(Layers look, WornMesh.Fit fit) {}

    /**
     * Each garment's layers and fit, worked out once (FPS pass, #1880): every player's clothes rebuilt their texture
     * paths and layer lists every frame. Bounded by pieces x dyes x builds.
     */
    private static final Map<Key, Dressed> DRESSED = new ConcurrentHashMap<>();

    private static Dressed dress(Key k) {
        Clothes.Piece p = k.item().piece();
        List<Layers.Layer> over = new ArrayList<>();
        if (p.cloth()) over.add(new Layers.Layer(p.texture("", k.slim()), k.colour()));
        if (p.second()) over.add(new Layers.Layer(p.texture("_second", k.slim()), k.second()));
        if (p.trim()) over.add(new Layers.Layer(p.texture("_trim", k.slim()), Layers.NO_TINT));
        return new Dressed(new Layers("", List.copyOf(over)), WornMesh.Fit.valueOf(p.place().name()));
    }
}
