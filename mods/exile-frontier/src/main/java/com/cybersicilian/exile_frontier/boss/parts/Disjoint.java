package com.cybersicilian.exile_frontier.boss.parts;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Predicate;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/**
 * Disjoint, Drawsteel's lesson (docs/bosses/30-hundredcar.md § Drawsteel, #3078): a blow from a Disjoint tool strikes
 * a foe's breakable part half again as hard. The body takes no more: only what the part itself takes toward breaking
 * grows ({@link BossParts#wear}; the Hundredcar's coupling pins). Frontier knows no tool traits, so another mod says
 * which tools are Disjoint ({@link #registerTool}; Exile Tinkers, by its {@code disjoint} modifier). The tool is the
 * one in the striker's main hand as the blow lands, so a bow's shot counts while the bow is still held.
 */
public final class Disjoint {
    public static final float BONUS = 1.5F;
    private static final List<Predicate<ItemStack>> TOOLS = new CopyOnWriteArrayList<>();

    private Disjoint() {
    }

    /** Lets another mod say which of its tools are Disjoint (for example, by a tool trait). */
    public static void registerTool(Predicate<ItemStack> test) {
        TOOLS.add(test);
    }

    /** What a part takes of a blow by {@code source}: {@link #BONUS} from a Disjoint tool, else 1. */
    public static float on(DamageSource source) {
        if (source == null || !(source.getEntity() instanceof LivingEntity striker)) return 1.0F;
        ItemStack held = striker.getMainHandItem();
        if (held.isEmpty()) return 1.0F;
        for (Predicate<ItemStack> test : TOOLS) if (test.test(held)) return BONUS;
        return 1.0F;
    }
}
