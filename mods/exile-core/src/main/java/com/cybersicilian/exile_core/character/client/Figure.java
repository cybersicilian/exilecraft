package com.cybersicilian.exile_core.character.client;

import com.cybersicilian.exile.rules.character.Appearance;
import com.cybersicilian.exile.rules.look.Build;
import com.cybersicilian.exile.rules.look.LookKit;
import com.cybersicilian.exile_core.look.client.LookBaker;
import com.cybersicilian.exile_core.look.client.WornMesh;
import com.cybersicilian.exile_core.mixin.character.PlayerInfoAccessor;
import com.cybersicilian.exile_core.mixin.character.MinecraftProfileAccessor;
import com.cybersicilian.exile_core.vanity.VanityItems.Place;
import com.cybersicilian.exile_core.vanity.client.ClothesLayer;
import com.cybersicilian.exile_core.vanity.client.CloakLayer;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.AnimationUtils;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * The sleeper as it will wake, standing on the pod's plinth in the middle of the creation sheet: the player model in
 * the built look (or the account's own skin) and the clothes picked, at its species' height, breathing, its head
 * following the pointer. Dragging turns it. Drawn as the inventory draws the player, but from the model alone, so
 * nothing the awake body wears or holds shows on a new sleeper. The Look page's cells are small ones ({@link #cell}).
 *
 * <p>Nothing here bakes a look on the render thread: the figure and each cell first ask that all they wear be baked
 * ({@link SleeperSkins#prepared}), which paints what isn't on a preparer thread. Until it is, the figure keeps the last
 * one it drew whole (or the dotted slot on its first frame) and a cell its dotted slot (#3075).
 */
final class Figure {
    /** Blocks from the feet to the top of the head of a Human (the player model at the player renderer's scale). */
    private static final float HEIGHT = 1.8f;
    private static PlayerModel<LivingEntity> wide, slim;
    /** Degrees the figure is turned from facing the viewer; dragging changes it. */
    float yaw = -20;
    /** Each species' picture. */
    private static final Map<String, Appearance> PORTRAITS = new HashMap<>();
    /** The look the overlays were cut for, under which resource generation, and its overlays as a mesh. */
    private @Nullable Appearance meshed;
    private int meshedGeneration = -1;
    private @Nullable WornMesh overlays;
    /** What the figure last drew whole: drawn again while a new look or new clothes are still being prepared. */
    private @Nullable Shown shown;

    /** A figure ready to draw: its look, build, clothes and species scale, and the generation its textures belong to. */
    private record Shown(Appearance look, Build build, Map<Place, ItemStack> clothes, float scale, int generation) {}

    /** A body to draw: its texture and arms, its overlays as a mesh (null for the model's flat ones), and its boxes. */
    private record Body(ResourceLocation texture, boolean slim, @Nullable WornMesh overlays, List<LookKit.Worn> shapes) {}

    /** A look's body, with {@code overlays} if it is a built one, else the account's own skin. */
    private static Body body(Appearance look, @Nullable WornMesh overlays) {
        PlayerSkin own = ownSkin();
        return SleeperSkins.texture(look, own.texture()).map(t -> new Body(t, look.slender(), overlays, SleeperSkins.shapes(look)))
                .orElseGet(() -> new Body(own.texture(), own.model() == PlayerSkin.Model.SLIM, null, List.of()));
    }

    /** The account's own skin, as the tab list has it (never a sleeper's built look). */
    static PlayerSkin ownSkin() {
        Minecraft mc = Minecraft.getInstance();
        var uuid = mc.getUser().getProfileId();
        if (mc.getConnection() == null) {
            var profile = AccountProfile.ready(((MinecraftProfileAccessor) mc).exile$profileFuture(), uuid);
            if (profile != null) {
                try { return mc.getSkinManager().lookupInsecure(profile).get(); }
                catch (RuntimeException ignored) { /* Failed skin download: keep the account's default. */ }
            }
            return DefaultPlayerSkin.get(uuid);
        }
        PlayerInfo info = mc.getConnection().getPlayerInfo(uuid);
        return info != null ? ((PlayerInfoAccessor) info).exile$ownSkin().get() : DefaultPlayerSkin.get(uuid);
    }

    /**
     * Draws a look in its clothes with its feet at ({@code cx}, {@code feetY}), a Human standing {@code tall} pixels,
     * scaled by the species' {@code scale}; {@code mx}/{@code my} is the pointer the head follows.
     */
    void render(GuiGraphics g, Appearance look, Build build, Map<Place, ItemStack> clothes, int cx, int feetY, int tall,
                float scale, int mx, int my, float age) {
        plinth(g, cx, feetY, tall);
        PlayerSkin own = ownSkin();
        int generation = LookBaker.generation();
        if (SleeperSkins.prepared(look, own, clothes.values(), true)) shown = new Shown(look, build, clothes, scale, generation);
        Shown s = shown;
        if (s == null || s.generation() != generation) {   // nothing whole yet, or its textures went with a reload
            Icon.SLOT.draw(g, cx - Icon.SIZE / 2, (int) (feetY - tall * scale / 2) - Icon.SIZE / 2);
            return;
        }
        if (!s.look().equals(meshed) || meshedGeneration != generation) {
            meshed = s.look();
            meshedGeneration = generation;
            overlays = SleeperSkins.image(s.look(), own.texture()).map(i -> WornMesh.overlays(i, s.look().slender())).orElse(null);
        }
        int headY = (int) (feetY - tall * s.scale() * 0.9f);
        draw(g, body(s.look(), overlays), s.build(), s.clothes(), cx, feetY, tall / HEIGHT * s.scale(), yaw, neck(yaw, mx - cx),
                Mth.clamp((my - headY) / 90f, -0.5f, 0.5f), age);
    }

    /** Degrees the head may turn from the body, as a living player's may. */
    private static final float NECK = 75;

    /**
     * The head's turn from the body (radians, + to the figure's own right) that faces the pointer {@code dx} pixels right of
     * the figure. The figure faces the viewer, so its right is the viewer's left, and its body is already turned
     * {@code bodyYaw} degrees ({@link #draw}: the face points {@code bodyYaw - headYaw} degrees right of the viewer).
     * Past the neck's reach the head turns as far as it can toward the pointer.
     */
    private static float neck(float bodyYaw, int dx) {
        float bearing = Mth.clamp(dx / 60f, -0.8f, 0.8f) * Mth.RAD_TO_DEG;
        return Mth.clamp(Mth.wrapDegrees(bodyYaw - bearing), -NECK, NECK) * Mth.DEG_TO_RAD;
    }

    /** What a cell shows of a look ({@code LookKit.Slot#view}): pixels a block is drawn at and the height at its middle. */
    private enum View {
        HEAD(1.35f, 1.66f, -28), PORTRAIT(1.25f, 1.72f, -28), BODY(0.5f, 0.93f, -24), BACK(0.56f, 0.98f, 150);

        private final float zoom, middle, yaw;

        View(float zoom, float middle, float yaw) {
            this.zoom = zoom;
            this.middle = middle;
            this.yaw = yaw;
        }

        static View of(String id) {
            return switch (id) {
                case "head" -> HEAD;
                case "back" -> BACK;
                default -> BODY;
            };
        }
    }

    /** Draws the part of a look a slot is seen on in a cell at ({@code x}, {@code y}). */
    static void cell(GuiGraphics g, Appearance look, Build build, String slotView, int x, int y, int w, int h) {
        cell(g, look, build, View.of(slotView), Map.of(), x, y, w, h);
    }

    /** A species' picture in a list, 16 pixels square: the head of its {@link LookKit#portrait}. */
    static void portrait(GuiGraphics g, String species, int x, int y) {
        cell(g, PORTRAITS.computeIfAbsent(species, Draft.kit()::portrait), Draft.kit().form(species).build(), View.PORTRAIT, Map.of(),
                x, y, 16, 16);
    }

    /**
     * A character standing whole in its clothes in a cell {@code h} pixels tall: the world and server lists' cards
     * ({@link SlotStrip}).
     */
    static void standing(GuiGraphics g, Appearance look, String species, Map<Place, ItemStack> clothes, int x, int y, int w, int h) {
        cell(g, look, Draft.kit().build(species, look), View.BODY, clothes, x, y, w, h);
    }

    /** The portraits are the kit's: forgotten when it reloads. */
    static void forgetPortraits() { PORTRAITS.clear(); }

    private static void cell(GuiGraphics g, Appearance look, Build build, View v, Map<Place, ItemStack> clothes, int x, int y,
                             int w, int h) {
        if (!SleeperSkins.prepared(look, ownSkin(), clothes.values(), false)) {   // painted off the render thread: the dotted slot until then
            Icon.SLOT.draw(g, x + (w - Icon.SIZE) / 2, y + (h - Icon.SIZE) / 2);
            return;
        }
        float px = h * v.zoom;
        g.enableScissor(x, y, x + w, y + h);
        draw(g, body(look, null), build, clothes, x + w / 2f, y + h / 2f + (v == View.BODY ? v.middle : v.middle - build.neck() / 17) * px, px,
                v.yaw, 0, 0, 0);
        g.disableScissor();
    }

    private static void draw(GuiGraphics g, Body b, Build build, Map<Place, ItemStack> clothes, float cx, float feetY, float px, float yaw,
                             float headYaw, float headPitch, float age) {
        PlayerModel<LivingEntity> model = model(b.slim());
        pose(model, build, age, headYaw, headPitch);
        if (Legless.of(b.shapes())) Legless.hide(model);
        PoseStack pose = g.pose();
        pose.pushPose();
        pose.translate(cx, feetY, 150);
        pose.scale(px, px, -px);
        pose.mulPose(Axis.ZP.rotationDegrees(180));
        pose.mulPose(Axis.YP.rotationDegrees(yaw));   // 0 faces the viewer, as the inventory's player does
        // As the player renderer: model space is upside down, the player model is drawn at 15/16, feet at 1.501.
        pose.scale(-1, -1, 1);
        pose.scale(0.9375f, 0.9375f, 0.9375f);
        pose.translate(0, -1.501f, 0);
        Lighting.setupForEntityInInventory();
        worn(pose, g.bufferSource(), model, b, build, clothes, age);
        g.flush();
        Lighting.setupFor3DItems();
        pose.popPose();
    }

    private static void worn(PoseStack pose, MultiBufferSource buffer, PlayerModel<LivingEntity> model, Body b, Build build,
                             Map<Place, ItemStack> clothes, float age) {
        int light = LightTexture.FULL_BRIGHT, overlay = OverlayTexture.NO_OVERLAY;
        if (b.overlays() != null) {
            for (ModelPart p : new ModelPart[] {model.hat, model.jacket, model.rightSleeve, model.leftSleeve, model.rightPants,
                    model.leftPants}) p.visible = false;
        }
        model.renderToBuffer(pose, buffer.getBuffer(RenderType.entityTranslucent(b.texture())), light, overlay);
        if (b.overlays() != null) b.overlays().draw(pose, buffer.getBuffer(RenderType.entityCutoutNoCull(b.texture())), model,
                age, 0, false, light, overlay);
        ItemStack cloak = clothes.getOrDefault(Place.CAPE, ItemStack.EMPTY);
        FeatureLayer.draw(pose, buffer, model, b.shapes(), b.slim(), new FeatureLayer.Hidden(
                ClothesLayer.coversCrown(clothes.getOrDefault(Place.HEAD, ItemStack.EMPTY)), !cloak.isEmpty()), age, 0, light, overlay,
                ClothesLayer.shapes(clothes.values(), b.shapes()));
        clothes.values().forEach(s -> ClothesLayer.draw(pose, buffer, model, s, b.slim(), age, 0, light, b.shapes()));
        if (!cloak.isEmpty()) CloakLayer.still(pose, buffer, light, cloak, build);
    }

    /** The pod's floor: a dark ellipse of shadow under the feet. */
    private static void plinth(GuiGraphics g, int cx, int feetY, int tall) {
        int r = Math.max(16, tall / 3);
        for (int i = -3; i <= 3; i++) {
            int half = (int) (r * Math.sqrt(1 - (i / 3.5) * (i / 3.5)));
            g.fill(cx - half, feetY + i, cx + half, feetY + i + 1, 0x40000000);
        }
    }

    private static PlayerModel<LivingEntity> model(boolean slimArms) {
        if (wide == null) {
            var models = Minecraft.getInstance().getEntityModels();
            wide = new PlayerModel<>(models.bakeLayer(ModelLayers.PLAYER), false);
            slim = new PlayerModel<>(models.bakeLayer(ModelLayers.PLAYER_SLIM), true);
        }
        return slimArms ? slim : wide;
    }

    /** Standing at rest: arms breathing as an idle player's do, the head turned toward the pointer. */
    private static void pose(PlayerModel<LivingEntity> m, Build build, float age, float headYaw, float headPitch) {
        m.young = false;
        m.crouching = false;
        m.riding = false;
        m.attackTime = 0;
        m.setAllVisible(true);
        for (ModelPart p : new ModelPart[] {m.head, m.body, m.rightArm, m.leftArm, m.rightLeg, m.leftLeg}) p.resetPose();
        m.head.yRot = headYaw;
        m.head.xRot = headPitch;
        AnimationUtils.bobArms(m.rightArm, m.leftArm, age);
        SpeciesBody.apply(m, build);
        m.hat.copyFrom(m.head);
        m.jacket.copyFrom(m.body);
        m.rightSleeve.copyFrom(m.rightArm);
        m.leftSleeve.copyFrom(m.leftArm);
        m.rightPants.copyFrom(m.rightLeg);
        m.leftPants.copyFrom(m.leftLeg);
    }

    /** Turns the figure by a horizontal drag of {@code dx} pixels. */
    void drag(double dx) { yaw = Mth.wrapDegrees(yaw + (float) dx * 1.5f); }
}
