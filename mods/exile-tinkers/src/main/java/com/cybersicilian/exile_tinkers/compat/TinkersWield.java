package com.cybersicilian.exile_tinkers.compat;

import com.cybersicilian.exile_core.combat.WieldLevels;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import java.util.OptionalInt;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import slimeknights.tconstruct.library.materials.definition.IMaterial;
import slimeknights.tconstruct.library.materials.definition.MaterialManager;

/** Built tools take the handling rating of their latest head material. Materials use the
 * {@code #exile_tinkers:wield/act_N} tags. Without a match the ordinary item table applies. */
public final class TinkersWield {
    /** Default handling rating per Act, from docs/progression/README.md § Acts (tools/progression/pacing.py reads it). */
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

    /** The handling rating of the latest Act among the stack's head materials; empty for anything that isn't a built tool. */
    static OptionalInt required(ItemStack stack) {
        for (int act = ACTS.length - 1; act >= 0; act--) {
            if (HeadMaterials.anyHeadIn(stack, ACTS[act])) return OptionalInt.of(ACT_LEVELS[act]);
        }
        return OptionalInt.empty();
    }
}
