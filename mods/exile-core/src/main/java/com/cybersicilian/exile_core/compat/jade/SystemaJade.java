package com.cybersicilian.exile_core.compat.jade;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.bestiary.client.TaxonTooltips;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.EntityAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IEntityComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.TooltipPosition;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.config.IPluginConfig;

/**
 * The Systema's scientific name on Jade's look-at panel, right under the name, in the grey italics the item tooltips
 * use ({@link TaxonTooltips}): a creature's species when you look at it (a townsperson's or player's own species, not
 * their entity type's), a plant's when you look at a tree, flower or crop, and at grass and shrubs once you have studied
 * them ({@code bestiary/PlantLatin}). Client only, reading the same {@code assets/exile_core/systema.json}; players can turn it off in Jade's
 * plugin settings. Jade alone loads this class, so the pack runs without Jade.
 */
@WailaPlugin
public final class SystemaJade implements IWailaPlugin {
    static final ResourceLocation UID = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "systema");
    /** Just after Jade's own name line, which sits at the head. */
    static final int PRIORITY = TooltipPosition.HEAD + 1;

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerEntityComponent(Creatures.INSTANCE, Entity.class);
        registration.registerBlockComponent(Plants.INSTANCE, Block.class);
    }

    static void add(ITooltip tooltip, @Nullable String taxon) {
        if (taxon != null) tooltip.add(Component.literal(taxon).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
    }

    enum Creatures implements IEntityComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, EntityAccessor accessor, IPluginConfig config) {
            add(tooltip, TaxonTooltips.taxon(accessor.getEntity()));
        }

        @Override
        public ResourceLocation getUid() { return UID; }

        @Override
        public int getDefaultPriority() { return PRIORITY; }
    }

    enum Plants implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            add(tooltip, TaxonTooltips.taxon(accessor.getBlock(), accessor.getPickedResult()));
        }

        @Override
        public ResourceLocation getUid() { return UID; }

        @Override
        public int getDefaultPriority() { return PRIORITY; }
    }
}
