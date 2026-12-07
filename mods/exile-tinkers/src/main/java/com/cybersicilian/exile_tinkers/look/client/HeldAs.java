package com.cybersicilian.exile_tinkers.look.client;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.prefab.Prefabs;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

/**
 * Prefab tools drawn as another mod's item ({@link Prefabs#HELD_AS}): the source item has no baked model (its model's
 * parent is {@code builtin/entity}) and its mod draws it with its own item renderer, keyed by its item. The prefab's
 * model inherits that parent, and this renderer hands each draw to the source item's renderer with a stand-in stack
 * of the source item, so Ice and Fire's death worm gauntlets and tide trident look as they do on Ice and Fire's own
 * items (#2496). It needs no compile link to the mod; a source item that isn't there draws nothing.
 */
public final class HeldAs extends BlockEntityWithoutLevelRenderer {
    private final Map<Item, ItemStack> standIns = new HashMap<>();

    private HeldAs() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext ctx, PoseStack pose, MultiBufferSource buffers,
                             int light, int overlay) {
        ItemStack standIn = standIns.computeIfAbsent(stack.getItem(), HeldAs::standIn);
        if (!standIn.isEmpty()) {
            IClientItemExtensions.of(standIn).getCustomRenderer().renderByItem(standIn, ctx, pose, buffers, light,
                    overlay);
        }
    }

    /** The source item {@code prefab} is drawn as, or an empty stack when it has none or its mod is absent. */
    private static ItemStack standIn(Item prefab) {
        ResourceLocation source = Prefabs.HELD_AS.get(BuiltInRegistries.ITEM.getKey(prefab).getPath());
        Item item = source == null ? Items.AIR : BuiltInRegistries.ITEM.get(source);
        return item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item);
    }

    @EventBusSubscriber(modid = ExileTinkers.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class Setup {
        private Setup() {
        }

        @SubscribeEvent
        public static void onClientExtensions(RegisterClientExtensionsEvent event) {
            List<Item> prefabs = new ArrayList<>();
            for (String name : Prefabs.HELD_AS.keySet()) {
                Item item = BuiltInRegistries.ITEM.get(ExileTinkers.id(name));
                if (item != Items.AIR) {
                    prefabs.add(item);
                }
            }
            if (prefabs.isEmpty()) {
                return;
            }
            event.registerItem(new IClientItemExtensions() {
                @Nullable
                private HeldAs renderer;

                @Override
                public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                    if (renderer == null) {
                        renderer = new HeldAs();
                    }
                    return renderer;
                }
            }, prefabs.toArray(Item[]::new));
        }
    }
}
