package com.cybersicilian.exile_core.compat.jade;

import com.cybersicilian.exile.rules.belt.BeltBody;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.compat.belt.BeltBodies;
import com.simibubi.create.content.kinetics.belt.BeltBlock;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.config.IPluginConfig;
import snownee.jade.api.ui.IElementHelper;

/**
 * A belt's body on its look-at card (#2617 item 3, #2392): the lacing's icon, then the body's name, its speed cap and
 * what it carries, e.g. "Steel mesh belt: up to 256 RPM, whole stacks". The body is synced to the client with the
 * belt, so nothing is asked of the server. Jade alone loads this class; the belt's part only with Create.
 */
@WailaPlugin
public final class BeltBodyJade implements IWailaPlugin {
    static final ResourceLocation UID = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "belt_body");

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        if (ModList.get().isLoaded("create")) Body.register(registration);
    }

    /** Loaded only with Create. */
    enum Body implements IBlockComponentProvider {
        INSTANCE;

        static void register(IWailaClientRegistration registration) {
            registration.registerBlockComponent(INSTANCE, BeltBlock.class);
        }

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            if (accessor.getBlockEntity() == null) return;
            BeltBody body = BeltBodies.of(accessor.getBlockEntity());
            ItemStack icon = BuiltInRegistries.ITEM.getTag(BeltBodies.lacing(body))
                    .flatMap(set -> set.stream().findFirst()).map(h -> new ItemStack(h.value())).orElse(ItemStack.EMPTY);
            Component text = Component.translatable("exile_core.belt_body.card", Component.translatable("exile_core.belt_body." + body.id()),
                    body.capRpm(), Component.translatable(body.fullStacks() ? "exile_core.belt_body.whole_stacks" : "exile_core.belt_body.one_item"));
            if (body.sealed()) text = Component.translatable("exile_core.belt_body.card_sealed", text);
            if (icon.isEmpty()) tooltip.add(text);
            else ThiefJade.line(tooltip, IElementHelper.get().item(icon, 0.5f), text);
        }

        @Override
        public ResourceLocation getUid() { return UID; }

        @Override
        public int getDefaultPriority() { return ThiefJade.PRIORITY + 3; }
    }
}
