package com.cybersicilian.exile_core.compat.jade;

import com.cybersicilian.exile.rules.LookAtRules;
import com.cybersicilian.exile.rules.LookAtRules.Line;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.WorkPreview;
import com.cybersicilian.exile_core.multiblock.form.FormedParts;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.ui.client.dusk.Dusk;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import snownee.jade.api.Accessor;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.EntityAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IEntityComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.JadeIds;
import snownee.jade.api.TooltipPosition;
import snownee.jade.api.config.IPluginConfig;
import snownee.jade.api.theme.IThemeHelper;
import snownee.jade.api.ui.IElement;
import snownee.jade.api.ui.IElementHelper;

/**
 * The client's half of the look-at panel's reads ({@link LookAtJade}): it runs after every other provider, finds each
 * line by the id of the provider that wrote it (Jade tags every element so), and swaps a line the looker does not read
 * for the line's icon, a muted ?, and on the right the icon of the skill that would read it. Creative-only lines go.
 * The figures on the lines read are then read at the looker's Precision ({@link LookAtFigures}).
 * Creative and Spectator see the panel as Jade draws it.
 */
public final class LookAtMask {
    /** After every provider, Jade's own tail lines (the mod name) included. */
    static final int PRIORITY = TooltipPosition.TAIL * 100;
    static final int ICON = 8;
    static final int UNREAD = 0xFF000000 | Dusk.MUTED;

    private LookAtMask() {}

    enum ForBlock implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            // Any formed cell shares its control panel's title. Keep Jade's fallback until the master syncs.
            if (FormedParts.isFormed(accessor.getBlockState())) {
                FormedParts.loadedMaster(accessor.getLevel(), accessor.getPosition())
                        .map(MachinePanels::name)
                        .filter(name -> !(name.getContents() instanceof TranslatableContents t) || I18n.exists(t.getKey()))
                        .ifPresent(name -> tooltip.replace(JadeIds.CORE_OBJECT_NAME, IThemeHelper.get().title(name)));
            }
            ObservationJade.Glance.BLOCK.show(tooltip, accessor);
            mask(tooltip, accessor, LookAtJade.Reads.BLOCK.decodeFromData(accessor));
            // The player's chosen output is always readable. Keep its name off the cells they aim at.
            if (accessor.getBlockEntity() instanceof WorkPreview work) {
                ItemStack part = work.target();
                if (part.isEmpty()) return;
                Component pattern = work.patternName();
                boolean named = !pattern.getString().isEmpty();
                if (named) tooltip.add(pattern);
                tooltip.add(named ? part.getHoverName().copy().withStyle(ChatFormatting.GRAY) : part.getHoverName());
            }
        }

        @Override
        public ResourceLocation getUid() { return LookAtJade.UID; }

        @Override
        public int getDefaultPriority() { return PRIORITY; }

        @Override
        public boolean isRequired() { return true; }
    }

    enum ForEntity implements IEntityComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, EntityAccessor accessor, IPluginConfig config) {
            ObservationJade.Glance.ENTITY.show(tooltip, accessor);
            mask(tooltip, accessor, LookAtJade.Reads.ENTITY.decodeFromData(accessor));
        }

        @Override
        public ResourceLocation getUid() { return LookAtJade.UID; }

        @Override
        public int getDefaultPriority() { return PRIORITY; }

        @Override
        public boolean isRequired() { return true; }
    }

    /** Hides or masks every line the server's bits say the looker does not read; no bits read as no skills. */
    static void mask(ITooltip tooltip, Accessor<?> accessor, Optional<byte[]> data) {
        Player me = accessor.getPlayer();
        if (me == null || me.isCreative() || me.isSpectator()) return;
        LookAtRules rules = LookAtTable.rules();
        BitSet known = data.map(BitSet::valueOf).orElseGet(BitSet::new);
        for (ResourceLocation tag : tags(tooltip)) {
            int i = rules.match(tag.toString());
            if (i < 0 || known.get(i)) continue;
            Line line = rules.line(i);
            switch (line.show()) {
                case ALWAYS -> { }
                case CREATIVE -> tooltip.remove(tag);
                case SKILL -> tooltip.replace(tag, old -> unread(line));
            }
        }
        LookAtFigures.read(tooltip, accessor);   // what is read, read at the looker's Precision (#2142)
    }

    /** Every provider id on the panel, top to bottom, ours left out. */
    static Set<ResourceLocation> tags(ITooltip tooltip) {
        Set<ResourceLocation> out = new LinkedHashSet<>();
        for (int i = 0; i < tooltip.size(); i++) {
            for (IElement.Align align : IElement.Align.values()) {
                for (IElement e : tooltip.get(i, align)) {
                    ResourceLocation tag = e.getTag();
                    if (tag != null && !tag.equals(LookAtJade.UID)) out.add(tag);
                }
            }
        }
        return out;
    }

    /** One row in place of the line: its icon, a ?, and the reading skill's icon on the right. */
    static List<List<IElement>> unread(Line line) {
        IElementHelper h = IElementHelper.get();
        List<IElement> row = new ArrayList<>();
        IElement icon = icon(line.icon());
        if (icon != null) {
            row.add(icon);
            row.add(h.spacer(2, 0));
        }
        row.add(h.text(Component.literal("?").withColor(UNREAD)));
        String skill = line.firstSkill();
        if (skill != null) {
            row.add(h.sprite(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "ledger/skill/" + skill), ICON, ICON)
                    .align(IElement.Align.RIGHT));
        }
        List<List<IElement>> out = new ArrayList<>();
        out.add(row);
        return out;
    }

    /** {@code "item:<id>"} as a small item, {@code "sprite:<id>"} as a GUI sprite; null for none or an unknown item. */
    @Nullable
    static IElement icon(@Nullable String spec) {
        if (spec == null) return null;
        IElementHelper h = IElementHelper.get();
        if (spec.startsWith("item:")) {
            Item item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(spec.substring("item:".length())));
            return item == Items.AIR ? null : h.smallItem(new ItemStack(item));
        }
        if (spec.startsWith("sprite:")) return h.sprite(ResourceLocation.parse(spec.substring("sprite:".length())), ICON, ICON);
        return null;
    }
}
