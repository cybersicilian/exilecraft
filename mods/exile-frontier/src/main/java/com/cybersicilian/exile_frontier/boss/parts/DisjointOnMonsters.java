package com.cybersicilian.exile_frontier.boss.parts;

import com.cybersicilian.exile_frontier.ExileFrontier;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.saksolm.monsterexpansion.event.MonsterPreDamageEvent;

/**
 * Disjoint on Monster Expansion's own monsters (docs/bosses/30-hundredcar.md § Drawsteel; #3459): "every creature
 * with Monster Expansion parts" answers Drawsteel. Frontier's bosses and beasts take it through
 * {@link BossParts#wear}; a rakoth, a leivekilth and the rest keep their part health in Monster Expansion, which asks
 * here how much harder a blow strikes its parts than its body ({@code MonsterPreDamageEvent#setPartScale}). A Disjoint
 * tool answers {@link Disjoint#BONUS}; the monster's own health takes no more.
 */
@EventBusSubscriber(modid = ExileFrontier.MOD_ID)
public final class DisjointOnMonsters {
    private DisjointOnMonsters() {
    }

    @SubscribeEvent
    public static void onPartStruck(MonsterPreDamageEvent event) {
        float scale = Disjoint.on(event.getSource());
        if (scale != 1.0F) event.setPartScale(event.getPartScale() * scale);
    }
}
