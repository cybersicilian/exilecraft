package com.cybersicilian.exile_frontier.boss.kaplan;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import com.cybersicilian.exile_frontier.registry.LoreItem;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * What Kaplan's broken parts drop (docs/bosses/23-kaplan.md § Parts and § Drops; #2835): a Bellwood billet from each
 * clamp hoop broken by blows, and Kaplan's Beard from the axe's beard. Both are plain {@link LoreItem}s until Exile
 * Tinkers takes Bellwood as a handle and binding material (its role, Unpinning) and the Beard as a trophy part.
 * Registered here so the Frontier's main registry does not grow.
 */
public final class KaplanDrops {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileFrontier.MOD_ID);

    /** Charred bell-frame oak from a clamp hoop. Fire-proof: it lands on a burning deck. */
    public static final DeferredItem<Item> BELLWOOD_BILLET = ITEMS.registerItem("bellwood_billet", LoreItem::new,
            new Item.Properties().fireResistant());
    /** The bearded edge of his felling axe: the fight's trophy part. */
    public static final DeferredItem<Item> KAPLANS_BEARD = ITEMS.registerItem("kaplans_beard", LoreItem::new,
            new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON).fireResistant());

    /** How far in from the Span's rails a drop is laid, so it doesn't roll off the edge. */
    private static final double RAIL = 2.0;
    /** The landing's z from the arena's origin, south of the Pit's edge: where a drop goes when no bay stands. */
    private static final int LANDING = KaplanArena.PIT_SOUTH + 3;

    private KaplanDrops() {
    }

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        modBus.addListener(KaplanDrops::tab);
    }

    private static void tab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTab() != FrontierRegistries.TAB.get()) return;
        event.accept(BELLWOOD_BILLET.get());
        event.accept(KAPLANS_BEARD.get());
    }

    /**
     * Server: {@code item} broke off him at {@code from}. It is laid on the deck of the standing bay nearest under that
     * point (else on the landing), never dropped from his height into the Pit; out of a fight it drops where it broke.
     */
    static void drop(KaplanEntity him, ServerLevel level, Vec3 from, Item item) {
        Vec3 at = from;
        if (him.fighting()) {
            KaplanArena arena = him.arena();
            int bay = standingNear(him.bays(), arena.nearestBay(from.z));
            double z = bay < 0 ? arena.origin().getZ() + LANDING + 0.5 : arena.bayZ(bay);
            double x = Mth.clamp(from.x, arena.x() - KaplanArena.SPAN_HALF + RAIL, arena.x() + KaplanArena.SPAN_HALF - RAIL);
            at = new Vec3(x, arena.walkY() + 0.25, z);
        }
        ItemEntity dropped = new ItemEntity(level, at.x, at.y, at.z, new ItemStack(item));
        dropped.setDefaultPickUpDelay();
        level.addFreshEntity(dropped);
    }

    /** The standing bay nearest {@code bay} (itself first, then outward), or -1 if none stands. */
    private static int standingNear(SpanBays bays, int bay) {
        for (int d = 0; d < KaplanArena.BAYS; d++) {
            if (bays.standing(bay - d)) return bay - d;
            if (bays.standing(bay + d)) return bay + d;
        }
        return -1;
    }
}
