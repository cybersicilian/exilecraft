package com.cybersicilian.exile_frontier.bestiary;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.reach.ReachFauna;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * The one bestiary rule only Frontier can enforce: every living Frontier entity type ships a page (design rule: no
 * mob without a bestiary entry). Exile Core's book (#19) loads and validates every namespace's pages, and warns about
 * any living type without one; Frontier keeps this as a hard error for its own mobs. It looks for the file in the
 * data packs rather than in Core's loaded book, so it does not depend on which listener reloads first.
 */
public final class BestiaryCheck implements ResourceManagerReloadListener {
    /**
     * Every living Frontier entity type. Adding one means: attributes in {@code ExileFrontier.attributes}, a
     * renderer in {@code FrontierClient}, a loot table, and a bestiary entry; this list makes the last one a
     * startup error instead of a forgotten page.
     */
    public static final List<DeferredHolder<EntityType<?>, ? extends EntityType<?>>> LIVING = List.of(
            FrontierRegistries.TOLLING_RING, FrontierRegistries.TOLLING_BELL,
            FrontierRegistries.FOUNDRY_KEEPER,
            FrontierRegistries.SLAG_REGENT,
            FrontierRegistries.GALE_ORRERY, FrontierRegistries.ORRERY_PLANET,
            FrontierRegistries.SPLINTER_MATRIARCH, FrontierRegistries.SPLINTERLING,
            FrontierRegistries.VOHR_YM_TERAT,
            FrontierRegistries.KAPLAN,
            FrontierRegistries.CARETAKER, FrontierRegistries.DREAD_RIDER,
            FrontierRegistries.REMEMBERED_FALL, FrontierRegistries.BROKEN_CHORD, FrontierRegistries.FIRST_VOICE,
            com.cybersicilian.exile_frontier.boss.hundredcar.HundredcarRegistry.HUNDREDCAR,
            com.cybersicilian.exile_frontier.boss.lichlord.LichLordRegistry.COURT_PRISONER,
            com.cybersicilian.exile_frontier.moon.MoonFauna.DUSTSKIPPER, com.cybersicilian.exile_frontier.moon.MoonFauna.SHARDSKIPPER,
            com.cybersicilian.exile_frontier.moon.MoonFauna.MOONRAM, com.cybersicilian.exile_frontier.moon.MoonFauna.RINGHORN,
            com.cybersicilian.exile_frontier.moon.MoonFauna.AIRLEECH, com.cybersicilian.exile_frontier.moon.MoonFauna.TIDEWRAITH,
            com.cybersicilian.exile_frontier.moon.MoonFauna.MARE_LURKER,
            com.cybersicilian.exile_frontier.wilds.WildFauna.WALL_SKINK, com.cybersicilian.exile_frontier.wilds.WildFauna.CANYON_LEAPER, com.cybersicilian.exile_frontier.wilds.WildFauna.GLOOM_SKINK,
            com.cybersicilian.exile_frontier.wilds.WildFauna.ROOTLING, com.cybersicilian.exile_frontier.wilds.WildFauna.ROOTLING_MENDER, com.cybersicilian.exile_frontier.wilds.WildFauna.STUMP_BRUTE,
            com.cybersicilian.exile_frontier.wilds.WildFauna.THORNBACK, com.cybersicilian.exile_frontier.wilds.WildFauna.QUILLCASTER,
            com.cybersicilian.exile_frontier.wilds.WildFauna.STONEWASP_GRUB, com.cybersicilian.exile_frontier.wilds.WildFauna.STONEWASP_WARDER, com.cybersicilian.exile_frontier.wilds.WildFauna.STONEWASP_SPITTER,
            com.cybersicilian.exile_frontier.wilds.WildFauna.ASHPICKER, com.cybersicilian.exile_frontier.wilds.WildFauna.PYRE_KITE, com.cybersicilian.exile_frontier.wilds.WildFauna.BONEBREAKER,
            com.cybersicilian.exile_frontier.wardens.Wardens.WINDER, com.cybersicilian.exile_frontier.wardens.Wardens.WATCHLAMP,
            com.cybersicilian.exile_frontier.wardens.Wardens.USHER, com.cybersicilian.exile_frontier.wardens.Wardens.DOORWARD,
            com.cybersicilian.exile_frontier.galerider.GaleRiders.GALE_RIDER,
            com.cybersicilian.exile_frontier.ampeel.AmpEels.AMP_EEL,
            com.cybersicilian.exile_frontier.sandswimmer.SandSwimmers.SAND_SWIMMER,
            com.cybersicilian.exile_frontier.dissonance.Shardlings.SHARDLING,
            ReachFauna.COIL_GRAZER, ReachFauna.ARC_STALKER, ReachFauna.SPIRE_RAIDER,
            ReachFauna.SPARKCUR, ReachFauna.STORMHOUND, ReachFauna.COILGNAW,
            ReachFauna.PRISM_GRAZER, ReachFauna.GLINT_HUNTER, ReachFauna.MIRROR_RAIDER,
            ReachFauna.SLAGSHELL, ReachFauna.KILN_STALKER, ReachFauna.SLAG_RAIDER,
            ReachFauna.BRASS_DRONE, ReachFauna.PENDULUM_STALKER, ReachFauna.GEAR_RAIDER);

    @Override
    public void onResourceManagerReload(ResourceManager manager) {
        int missing = 0;
        for (DeferredHolder<EntityType<?>, ? extends EntityType<?>> type : LIVING) {
            ResourceLocation id = type.getId();
            if (manager.getResource(id.withPath(p -> "exile/bestiary/" + p + ".json")).isEmpty()) {
                missing++;
                ExileFrontier.LOG.error("No bestiary entry for {}: every Frontier mob and boss needs one (#18)", id);
            }
        }
        if (missing > 0) ExileFrontier.LOG.error("{} Frontier mobs without a bestiary page", missing);
    }
}
