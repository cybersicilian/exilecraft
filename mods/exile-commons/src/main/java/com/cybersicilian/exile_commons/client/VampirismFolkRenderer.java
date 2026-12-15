package com.cybersicilian.exile_commons.client;

import com.cybersicilian.exile_commons.look.Looks;
import com.cybersicilian.exile_commons.look.Wearer;
import com.cybersicilian.exile_core.character.client.LookKitLoader;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.npc.VillagerDataHolder;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * Vampirism's people drawn as everyone else is (#3059: one character engine): its vampires and hunters, their elders,
 * trainers and task masters, and its bitten and angry villagers are {@link FolkRenderer} folk of a species read from
 * their id ({@link Looks#anyone}), dressed by role from the look kit ({@code exile_looks/afflicted.json}: the vampire's
 * dark coat, the hunter's hat, coat and bandolier), with a vampire's pallor, red irises and fangs on the vampires
 * ({@link Wearer#VAMPIRE}, as a vampire player is drawn). A villager keeps its trade and its village's accent, as a
 * zombie villager does. The entities stay Vampirism's: every spawn, tag, faction and goal still means them, and their
 * held weapons and armour are drawn as on anyone. The baron, the minions (dressed by their players in Vampirism) and
 * the creatures keep Vampirism's own renderers.
 */
public final class VampirismFolkRenderer extends FolkRenderer<Mob> {
    static final String MOD = "vampirism";
    /** The roles in afflicted.json. */
    static final String VAMPIRE = "vampire", VAMPIRE_ELDER = "vampire_elder", HUNTER = "vampire_hunter", HUNTER_ELDER = "hunter_elder";

    /** One of Vampirism's kinds of person: the role their clothes come from ("" for a villager's own trade), and whether they are a vampire. */
    record Kind(String role, boolean vampire) {}

    /** Vampirism's people by entity id; the {@code _imob} kinds are the same people, hostile to all. */
    static final Map<String, Kind> KINDS = Map.ofEntries(
            Map.entry("vampire", new Kind(VAMPIRE, true)), Map.entry("vampire_imob", new Kind(VAMPIRE, true)),
            Map.entry("advanced_vampire", new Kind(VAMPIRE_ELDER, true)), Map.entry("advanced_vampire_imob", new Kind(VAMPIRE_ELDER, true)),
            Map.entry("task_master_vampire", new Kind(VAMPIRE_ELDER, true)),
            Map.entry("hunter", new Kind(HUNTER, false)), Map.entry("hunter_imob", new Kind(HUNTER, false)),
            Map.entry("advanced_hunter", new Kind(HUNTER_ELDER, false)), Map.entry("advanced_hunter_imob", new Kind(HUNTER_ELDER, false)),
            Map.entry("hunter_trainer", new Kind(HUNTER_ELDER, false)), Map.entry("task_master_hunter", new Kind(HUNTER_ELDER, false)),
            Map.entry("villager_converted", new Kind("", true)), Map.entry("villager_angry", new Kind("", false)));

    /**
     * Who one of them is drawn as. Asked several times a frame for each, so it is worked out once a tick and kept per
     * entity (weak keys: an unloaded one is dropped; render thread only).
     */
    private record Afflicted(UUID lookSeed, String outfit, String village, String species, String affliction, int tick)
            implements Wearer {
        private static final Map<Mob, Afflicted> SEEN = new WeakHashMap<>();

        static Afflicted of(Mob e) {
            Afflicted last = SEEN.get(e);
            if (last != null && last.tick == e.tickCount) return last;
            Kind kind = KINDS.getOrDefault(BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getPath(), new Kind(VAMPIRE, true));
            String outfit = kind.role(), village = "";
            if (e instanceof VillagerDataHolder v) {
                if (outfit.isEmpty()) outfit = ZombieFolkRenderer.trade(v.getVillagerData());
                village = ZombieFolkRenderer.village(v.getVillagerData());
            }
            Afflicted now = new Afflicted(e.getUUID(), outfit, village, last != null ? last.species : Looks.anyone(LookKitLoader.current(), e.getUUID()),
                    kind.vampire() ? Wearer.VAMPIRE : "", e.tickCount);
            SEEN.put(e, now);
            return now;
        }
    }

    public VampirismFolkRenderer(EntityRendererProvider.Context context) {
        super(context, Afflicted::of);
        addLayer(new HumanoidArmorLayer<>(this, new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR)),
                new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR)), context.getModelManager()));
    }

    /**
     * Draws each of {@link #KINDS} Vampirism registered with this renderer, when Vampirism is loaded (Commons orders
     * itself after it, so this replaces Vampirism's own). Every one is a {@code Mob} in Vampirism (its {@code
     * VampirismEntity} and villagers), which its type can't say, hence the one cast.
     */
    static void register(EntityRenderersEvent.RegisterRenderers event) {
        for (String id : KINDS.keySet()) {
            BuiltInRegistries.ENTITY_TYPE.getOptional(ResourceLocation.fromNamespaceAndPath(MOD, id))
                    .ifPresent(type -> event.registerEntityRenderer(mobs(type), VampirismFolkRenderer::new));
        }
    }

    @SuppressWarnings("unchecked")   // Vampirism's people are all Mobs (above)
    private static EntityType<Mob> mobs(EntityType<?> type) { return (EntityType<Mob>) type; }
}
