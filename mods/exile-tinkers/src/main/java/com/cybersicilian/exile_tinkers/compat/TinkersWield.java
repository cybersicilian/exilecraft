package com.cybersicilian.exile_tinkers.compat;

import com.cybersicilian.exile_core.combat.WieldLevels;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import java.util.OptionalInt;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import slimeknights.tconstruct.library.materials.definition.IMaterial;
import slimeknights.tconstruct.library.materials.definition.MaterialManager;

/**
 * The level a Tinkers weapon asks of its wielder (#241): the act of its latest head material, at that act's default
 * skill level. Tinkers tools are one item whatever they are made of, so Exile Core's wield table can't price them.
 * Which act a material belongs to is data, the Tinkers material tags {@code #exile_tinkers:wield/act_N} (from the
 * Materials tab, docs/progression/README.md § Acts); a tool with no head in any of them asks nothing.
 */
public final class TinkersWield {
    /** Default skill level per act, from docs/progression/README.md § Acts (tools/progression/pacing.py reads it). */
    private static final int[] ACT_LEVELS = {1, 5, 10, 15, 22, 30, 38, 46, 55, 65, 75};

    @SuppressWarnings("unchecked")
    private static final TagKey<IMaterial>[] ACTS = new TagKey[ACT_LEVELS.length];

    static {
        for (int act = 0; act < ACTS.length; act++) ACTS[act] = MaterialManager.getTag(ExileTinkers.id("wield/act_" + act));
    }

    private TinkersWield() {}

    public static void register() {
        WieldLevels.addSource(TinkersWield::required);
        com.cybersicilian.exile_core.skills.SentinelPerks.nativeRepair((gear, apply) -> {
            if (!(gear.getItem() instanceof slimeknights.tconstruct.library.tools.item.IModifiable)
                    || !slimeknights.tconstruct.library.tools.nbt.ToolStack.isInitialized(gear)) return false;
            var tool = slimeknights.tconstruct.library.tools.nbt.ToolStack.from(gear);
            if (!tool.isBroken()) return false;
            if (apply) {
                int max = tool.getStats().getInt(slimeknights.tconstruct.library.tools.stat.ToolStats.DURABILITY);
                tool.setDamage(Math.max(0, max - Math.max(1, max / 4)));
            }
            return true;
        });
        com.cybersicilian.exile_core.skills.FeatTools.splinteringMaterials(HeadMaterials::splinters);
    }

    /** The level the latest act among the stack's head materials asks; empty for anything that isn't a built tool. */
    static OptionalInt required(ItemStack stack) {
        for (int act = ACTS.length - 1; act >= 0; act--) {
            if (HeadMaterials.anyHeadIn(stack, ACTS[act])) return OptionalInt.of(ACT_LEVELS[act]);
        }
        return OptionalInt.empty();
    }
}
