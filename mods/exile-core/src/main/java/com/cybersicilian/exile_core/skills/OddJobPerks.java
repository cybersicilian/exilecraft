package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.food.FoodPoisoningEvent;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.behavior.BlockPosTracker;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.item.ItemTossEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;

/**
 * Odd-job perks that each hang on one event that already happens (#2421): Antivenom's Strong Stomach (food can't poison
 * you: Exile's spoiled-food poisoning is cancelled before it sickens you, and a vanilla food's poison or hunger
 * doesn't take) and Bartering's Shiny (a dropped gold nugget draws the piglins near to it).
 */
public final class OddJobPerks {
    public static final String STRONG_STOMACH = "antivenom.strong_stomach", SHINY = "bartering.shiny";
    /** Shiny: how far piglins see the glint from. */
    static final double SHINY_REACH = 16;

    private OddJobPerks() {}

    public static void init() {
        // Ahead of SicknessSources, which turns the poisoning into a sickness and cancels it.
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, OddJobPerks::onPoisoning);
        NeoForge.EVENT_BUS.addListener(OddJobPerks::onEffect);
        NeoForge.EVENT_BUS.addListener(OddJobPerks::onToss);
    }

    private static void onPoisoning(FoodPoisoningEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && NicheActs.real(p) && ExileSkills.has(p, STRONG_STOMACH)) e.setCanceled(true);
    }

    /** A food's own poison or hunger (rotten flesh, a spider eye) lands while the food is still in hand being eaten. */
    private static void onEffect(MobEffectEvent.Applicable e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !p.isUsingItem() || !p.getUseItem().has(DataComponents.FOOD)) return;
        MobEffect effect = e.getEffectInstance().getEffect().value();
        if ((effect == MobEffects.POISON.value() || effect == MobEffects.HUNGER.value()) && ExileSkills.has(p, STRONG_STOMACH)) {
            e.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
        }
    }

    /** Shiny: every piglin near that isn't fighting walks over to the dropped nugget and looks at it. */
    private static void onToss(ItemTossEvent e) {
        ItemEntity nugget = e.getEntity();
        if (!nugget.getItem().is(Items.GOLD_NUGGET) || !(e.getPlayer() instanceof ServerPlayer p) || !NicheActs.real(p)
                || !ExileSkills.has(p, SHINY)) return;
        Vec3 at = nugget.position();
        for (AbstractPiglin piglin : p.serverLevel().getEntitiesOfClass(AbstractPiglin.class,
                nugget.getBoundingBox().inflate(SHINY_REACH), pg -> pg.isAlive() && pg.getTarget() == null)) {
            // Piglins steer by their brain: a walk target and a look target, as their own wanted-item behaviour sets.
            piglin.getBrain().setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(at, 1.0F, 1));
            piglin.getBrain().setMemory(MemoryModuleType.LOOK_TARGET, new BlockPosTracker(at));
        }
    }
}
