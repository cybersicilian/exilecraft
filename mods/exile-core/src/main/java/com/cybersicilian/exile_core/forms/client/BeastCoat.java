package com.cybersicilian.exile_core.forms.client;

import com.cybersicilian.exile.rules.character.Appearance;
import com.cybersicilian.exile.rules.look.Layers;
import com.cybersicilian.exile.rules.look.LookKit;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.character.client.LookKitLoader;
import com.cybersicilian.exile_core.character.client.SleeperSkins;
import com.cybersicilian.exile_core.look.client.LookBaker;
import com.cybersicilian.exile_core.look.client.Shapes;
import com.cybersicilian.exile_core.look.client.WornMesh;
import com.mojang.blaze3d.vertex.PoseStack;
import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.regex.Pattern;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.jetbrains.annotations.Nullable;

/**
 * Werewolves' beast and four-legged (survivalist) forms on the player's own species (#3059: one character engine, the
 * body follows the species). Werewolves keeps the forms and draws them (#3056); this only dresses them from the look:
 * <ul>
 *   <li>the fur is Werewolves' white skin in the look's coat colour ({@link LookKit#coat}: the hair's, else the skin's),
 *       baked once a colour by {@link LookBaker} (Exile Core's {@code mixin/compat/werewolves/client/BeastCoatMixin}
 *       swaps it in for the skin the player picked in Werewolves' own appearance screen);</li>
 *   <li>the look's ears and horns stand on the beast's head and its tail on the beast's hip, each fitted from the
 *       player model's frame to the beast's bone, and the wolf's own ears or tail are hidden under the species' own.</li>
 * </ul>
 * Werewolves' model is read by its parts' names (body, neck, joint, head; hip, tail; earLeft, earRight), not its
 * classes, so nothing here compiles against it; a model without one of them draws as Werewolves drew it. A player in
 * the account's own skin has no look to follow and keeps Werewolves' fur.
 */
public final class BeastCoat {
    /** Werewolves' skins are {@code <form>_<n>.png}; its eighth is the white one a colour is multiplied into. */
    private static final Pattern NUMBERED = Pattern.compile("_\\d+\\.png$");
    static final String WHITE = "_8.png";
    /** The package of Werewolves' renderers for a player in a form. */
    private static final String RENDERERS = "de.teamlapen.werewolves.client.render.player.";
    /** Look slots whose boxes stand on the beast's head, and on its hip. */
    private static final Set<String> ON_HEAD = Set.of("ears", "horns"), ON_HIP = Set.of("tail");
    /**
     * The player head's frame on the beast's: its 8-pixel head box ({@code y} -8 to 0) onto the beast's 7-pixel one
     * ({@code y} -3.5 to 3.5, its face 5 forward of the joint), in sixteenths of a block.
     */
    private static final float HEAD_SCALE = 7 / 8f, HEAD_Y = 3.5f / 16, HEAD_Z = -2f / 16;
    /** The player body's lower back on the beast's hip, where Werewolves roots its own tail (7 down, 2 back). */
    private static final float HIP_Y = -3.5f / 16, HIP_Z = 1f / 16;

    /** Renderers already given the parts layer (Werewolves makes one per form, again on a resource reload). */
    private static final Set<LivingEntityRenderer<?, ?>> DRESSED = Collections.newSetFromMap(new WeakHashMap<>());
    /** Each model's parts as found by name; render thread only. */
    private static final Map<EntityModel<?>, Bones> BONES = new WeakHashMap<>();

    private BeastCoat() {}

    public static void init() { NeoForge.EVENT_BUS.addListener(BeastCoat::onRender); }

    /** The skin a form is drawn in: Werewolves' white fur in the look's coat colour, or {@code drawn} with no look. */
    public static ResourceLocation coat(AbstractClientPlayer player, ResourceLocation drawn) {
        Appearance look = look(player);
        if (look == null || !NUMBERED.matcher(drawn.getPath()).find()) return drawn;
        int colour = LookKitLoader.current().coat(look);
        if (colour == Layers.NO_TINT) return drawn;
        String white = drawn.getNamespace() + ":" + NUMBERED.matcher(drawn.getPath()).replaceFirst(WHITE);
        return LookBaker.texture(new Layers(white, List.of(new Layers.Layer(white, colour))), drawn);
    }

    private static @Nullable Appearance look(AbstractClientPlayer player) {
        if (!player.hasData(Characters.DATA.get())) return null;
        Appearance look = SleeperSkins.drawn(player, player.getData(Characters.DATA).look());
        return look.own() ? null : look;
    }

    /** Before a form is drawn: its renderer gets the parts layer once, and the wolf's ears and tail give way. */
    private static void onRender(RenderLivingEvent.Pre<?, ?> e) {
        if (!(e.getEntity() instanceof AbstractClientPlayer player) || !e.getRenderer().getClass().getName().startsWith(RENDERERS)) return;
        if (DRESSED.add(e.getRenderer())) dress(e.getRenderer());
        Bones bones = BONES.computeIfAbsent(e.getRenderer().getModel(), Bones::of);
        if (bones == null) return;
        Appearance look = look(player);
        List<LookKit.Worn> worn = look == null ? List.of() : SleeperSkins.shapes(look);
        boolean ears = worn.stream().anyMatch(w -> w.slot().equals("ears")), tail = worn.stream().anyMatch(w -> ON_HIP.contains(w.slot()));
        for (ModelPart ear : bones.ears()) ear.visible = !ears;
        if (bones.tail() != null) bones.tail().visible = !tail;
    }

    private static <T extends LivingEntity, M extends EntityModel<T>> void dress(LivingEntityRenderer<T, M> renderer) {
        renderer.addLayer(new Parts<>(renderer));
    }

    /**
     * A form's model's parts, found by name: the chain from the body to the head and to the hip, the ears on the head,
     * the tail on the hip. Null for a model without a public {@code body} or without the head and hip under it.
     */
    record Bones(List<ModelPart> toHead, List<ModelPart> toHip, List<ModelPart> ears, @Nullable ModelPart tail) {
        static @Nullable Bones of(EntityModel<?> model) {
            try {
                Field f = model.getClass().getField("body");
                if (!(f.get(model) instanceof ModelPart body)) return null;
                ModelPart neck = body.getChild("neck"), joint = neck.getChild("joint"), head = joint.getChild("head");
                ModelPart hip = body.getChild("hip");
                return new Bones(List.of(body, neck, joint, head), List.of(body, hip),
                        children(head, "earLeft", "earRight"), children(hip, "tail").stream().findFirst().orElse(null));
            } catch (ReflectiveOperationException | NoSuchElementException e) {
                return null;
            }
        }

        private static List<ModelPart> children(ModelPart parent, String... names) {
            return Arrays.stream(names).filter(parent::hasChild).map(parent::getChild).toList();
        }
    }

    /** Draws the look's ears and horns on the form's head and its tail on the form's hip. */
    static final class Parts<T extends LivingEntity, M extends EntityModel<T>> extends RenderLayer<T, M> {
        Parts(RenderLayerParent<T, M> parent) { super(parent); }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, int light, T entity, float limbSwing, float limbSwingAmount,
                           float partialTicks, float ageInTicks, float netHeadYaw, float headPitch) {
            if (!(entity instanceof AbstractClientPlayer player) || entity.isInvisible()) return;
            Bones bones = BONES.get(getParentModel());
            Appearance look = bones == null ? null : look(player);
            if (look == null) return;
            int overlay = LivingEntityRenderer.getOverlayCoords(entity, 0);
            for (LookKit.Worn w : SleeperSkins.shapes(look)) {
                boolean head = ON_HEAD.contains(w.slot());
                if (!head && !ON_HIP.contains(w.slot())) continue;
                Shapes.mesh(w.shape(), look.slender()).ifPresent(mesh -> {
                    pose.pushPose();
                    for (ModelPart part : head ? bones.toHead() : bones.toHip()) part.translateAndRotate(pose);
                    if (head) {
                        pose.translate(0, HEAD_Y, HEAD_Z);
                        pose.scale(HEAD_SCALE, HEAD_SCALE, HEAD_SCALE);
                    } else {
                        pose.translate(0, HIP_Y, HIP_Z);
                    }
                    mesh.drawBone(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(LookBaker.texture(w.layers(), null))),
                            head ? WornMesh.Bone.HEAD : WornMesh.Bone.BODY, light, overlay);
                    pose.popPose();
                });
            }
        }
    }
}
