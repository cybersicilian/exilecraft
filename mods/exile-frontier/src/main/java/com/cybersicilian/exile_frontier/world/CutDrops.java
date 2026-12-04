package com.cybersicilian.exile_frontier.world;

import com.cybersicilian.exile_frontier.ExileFrontier;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;

/**
 * No mob drops an item tagged {@code exile_frontier:cut_from_drops}. A loot table override already keeps cut gear
 * out of a mob's table, but some bosses drop what they hold in code instead (Aquamirae's Captain Cornelia drops her
 * Tidepiercer from {@code dropEquipment}), which no data pack can reach. The tag lists the cut gear of every mod
 * that does this; players' own deaths are left alone.
 */
public final class CutDrops {
    public static final TagKey<Item> CUT = TagKey.create(Registries.ITEM, ExileFrontier.id("cut_from_drops"));

    private CutDrops() {
    }

    @SubscribeEvent
    public static void onDrops(LivingDropsEvent event) {
        if (event.getEntity() instanceof Player) {
            return;
        }
        event.getDrops().removeIf(drop -> drop.getItem().is(CUT));
    }
}
