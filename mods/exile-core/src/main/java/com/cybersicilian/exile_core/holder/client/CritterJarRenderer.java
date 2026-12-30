package com.cybersicilian.exile_core.holder.client;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.critters.CritterNet;
import com.cybersicilian.exile_core.critters.NettedCritterItem;
import com.cybersicilian.exile_core.holder.HolderItem;
import com.cybersicilian.exile_core.holder.HolderLines;
import com.cybersicilian.exile_core.holder.Holders;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;

/**
 * The critter jar drawn alive (#2714, docs/holders.md): the jar's own sprite ({@code item/critter_jar_glass}), and in
 * it the critter it holds as its own entity model at jar scale, turning and bobbing, so you see what you caught.
 * <ul>
 *   <li><b>In the hand, the GUI and on the belt</b> the selected critter moves inside the glass.</li>
 *   <li><b>Set on a shelf</b> (any display that draws items fixed, or dropped on the ground) the jar is a small
 *   terrarium: a moss floor and up to {@link #TERRARIUM} of its critters side by side.</li>
 * </ul>
 * A netted critter is made from the creature saved when it was caught; a bottled butterfly from the butterfly of its
 * species ({@code butterflies:bottled_butterfly_<species>} is {@code butterflies:<species>}). Anything else in the jar
 * is drawn as its item at half size in the window, as before. Entities are made once per line and kept for the level.
 */
public final class CritterJarRenderer extends BlockEntityWithoutLevelRenderer {
    /** The jar's flat sprite, drawn first; the item model itself is {@code builtin/entity} so this renderer draws it. */
    static final ModelResourceLocation GLASS =
            ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "item/critter_jar_glass"));
    /** Critters a jar on a shelf shows. */
    static final int TERRARIUM = 4;
    /** A critter's longest side in the jar, as a share of the item's size. */
    private static final float FIT = 0.42F;
    private static final String BOTTLED = "bottled_butterfly_";
    private static final int KEPT = 64;

    /** Set by {@link HolderBelt} while it draws: a jar on the belt shows its selected critter, not a terrarium. */
    static boolean onBelt;

    private static final Map<Integer, Optional<Entity>> MADE = new LinkedHashMap<>(16, 0.75F, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Integer, Optional<Entity>> eldest) {
            return size() > KEPT;
        }
    };
    @Nullable private static Level madeIn;

    static {
        NeoForge.EVENT_BUS.addListener((LevelEvent.Unload e) -> {
            if (!e.getLevel().isClientSide() || e.getLevel() != madeIn) return;
            madeIn = null;
            MADE.clear();
        });
    }

    private CritterJarRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }

    static void init(IEventBus modBus) {
        modBus.addListener((ModelEvent.RegisterAdditional e) -> e.register(GLASS));
        modBus.addListener((RegisterClientExtensionsEvent e) -> e.registerItem(new IClientItemExtensions() {
            @Nullable private CritterJarRenderer renderer;

            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                if (renderer == null) renderer = new CritterJarRenderer();
                return renderer;
            }
        }, Holders.CRITTER_JAR.get()));
    }

    /** Whether {@code critter} is drawn alive (so the GUI decorator leaves out its flat icon). */
    static boolean live(ItemStack critter) {
        Level level = Minecraft.getInstance().level;
        return level != null && entity(level, critter) != null;
    }

    @Override
    public void renderByItem(ItemStack jar, ItemDisplayContext ctx, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        Minecraft mc = Minecraft.getInstance();
        BakedModel glass = mc.getModelManager().getModel(GLASS);
        pose.pushPose();
        pose.translate(0.5F, 0.5F, 0.5F);   // ItemRenderer.render centres the model itself
        mc.getItemRenderer().render(jar, ItemDisplayContext.NONE, false, pose, buffers, light, overlay, glass);
        pose.popPose();
        HolderLines c = HolderItem.lines(jar);
        Level level = mc.level;
        if (c.isEmpty() || level == null) return;
        boolean terrarium = !onBelt && (ctx == ItemDisplayContext.FIXED || ctx == ItemDisplayContext.GROUND);
        List<ItemStack> shown = new ArrayList<>();
        if (terrarium) for (HolderLines.Line l : c.lines()) if (shown.size() < TERRARIUM) shown.add(l.item());
        if (!terrarium) shown.add(c.selectedItem());
        float partial = mc.getTimer().getGameTimeDeltaPartialTick(false);
        float t = (level.getGameTime() % 24000L) + partial;
        var habitat = terrarium ? com.cybersicilian.exile_core.skills.Diorama.floor(jar) : null;
        if (terrarium) floor(mc, pose, buffers, light, overlay, habitat);
        for (int i = 0; i < shown.size(); i++) {
            float x = 0.5F + (i - (shown.size() - 1) / 2F) * 0.17F;
            if (habitat != null) x += 0.08F * Mth.sin(t * 0.045F + i);
            float share = shown.size() > 1 ? 0.6F : 1F;
            Entity e = entity(level, shown.get(i));
            if (e != null) critter(mc, e, x, share, t, partial, i, pose, buffers, light);
            else if (ctx != ItemDisplayContext.GUI) icon(mc, shown.get(i), x, share, pose, buffers, light, overlay, level, i);
        }
    }

    /** One critter standing in the jar at {@code x}, turning slowly and bobbing as if it were moving about. */
    private static void critter(Minecraft mc, Entity e, float x, float share, float t, float partial, int i, PoseStack pose,
                                MultiBufferSource buffers, int light) {
        float size = Math.max(0.1F, Math.max(e.getBbWidth(), e.getBbHeight()));
        float s = FIT * share / size;
        e.tickCount = (int) t;   // its own animations (a butterfly's wings) run on its age
        if (e instanceof LivingEntity le) {
            le.yBodyRot = le.yBodyRotO = 0F;
            le.yHeadRot = le.yHeadRotO = 0F;
        }
        pose.pushPose();
        pose.translate(x, 0.2F + 0.03F * Mth.sin(t * 0.12F + i * 1.7F), 0.5F);
        pose.scale(s, s, s);
        pose.mulPose(Axis.YP.rotationDegrees((t * 1.5F + i * 90F) % 360F));
        EntityRenderDispatcher d = mc.getEntityRenderDispatcher();
        d.setRenderShadow(false);
        d.render(e, 0, 0, 0, 0F, partial, pose, buffers, light);
        d.setRenderShadow(true);
        pose.popPose();
    }

    /** Something with no creature to draw: its item, flat, in the window. */
    private static void icon(Minecraft mc, ItemStack item, float x, float share, PoseStack pose, MultiBufferSource buffers, int light,
                             int overlay, Level level, int i) {
        pose.pushPose();
        pose.translate(x, 0.45F, 0.5F);
        pose.scale(0.45F * share, 0.45F * share, 0.45F * share);
        mc.getItemRenderer().renderStatic(item, ItemDisplayContext.NONE, light, overlay, pose, buffers, level, i);
        pose.popPose();
    }

    /** The terrarium's moss floor, across the bottom of the jar. */
    private static void floor(Minecraft mc, PoseStack pose, MultiBufferSource buffers, int light, int overlay,
                              @Nullable net.minecraft.world.level.block.state.BlockState habitat) {
        pose.pushPose();
        pose.translate(0.22F, 0.12F, 0.4F);
        pose.scale(0.56F, 0.56F, 0.2F);
        if (habitat != null) pose.scale(1F,0.17F,1F);
        mc.getBlockRenderer().renderSingleBlock(habitat == null ? Blocks.MOSS_CARPET.defaultBlockState() : habitat,
                pose, buffers, light, overlay);
        pose.popPose();
    }

    /** The creature a line of the jar shows, made once and kept; null when it has none. */
    @Nullable
    static Entity entity(Level level, ItemStack critter) {
        if (level != madeIn) {
            MADE.clear();
            madeIn = level;
        }
        return MADE.computeIfAbsent(ItemStack.hashItemAndComponents(critter), k -> make(level, critter)).orElse(null);
    }

    private static Optional<Entity> make(Level level, ItemStack critter) {
        NettedCritterItem.Netted n = critter.get(CritterNet.NETTED.get());
        Optional<Entity> made;
        if (n != null) {
            made = EntityType.create(n.entity().copyTag(), level);
        } else {
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(critter.getItem());
            if (!id.getPath().startsWith(BOTTLED)) return Optional.empty();
            ResourceLocation type = ResourceLocation.fromNamespaceAndPath(id.getNamespace(), id.getPath().substring(BOTTLED.length()));
            made = BuiltInRegistries.ENTITY_TYPE.getOptional(type).map(t -> (Entity) t.create(level));
        }
        made.ifPresent(e -> {   // a still copy: no name tag over it, nothing it would do in the world
            e.setCustomName(null);
            e.setCustomNameVisible(false);
            e.setSilent(true);
        });
        return made;
    }
}
