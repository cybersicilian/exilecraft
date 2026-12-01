package com.cybersicilian.exile_core.compat.incubation;

import com.cybersicilian.exile_core.ExileCore;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.teamabnormals.incubation.common.block.BirdNestBlock;
import com.teamabnormals.incubation.common.block.EmptyNestBlock;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Every bird nests (#599). Incubation's nests took only Blueprint's {@code EggLayer}s (the chicken, Abnormals' turkey);
 * here every bird in the Systema (class Aves) lays into them. The plan, {@code data/exile_core/exile/nests/birds.json},
 * is generated from the taxonomy by {@code tools/bestiary/gen_bird_eggs.py}: each bird's egg (its mod's own, a kin's
 * of the same species, or an Exile Core egg drawn for it) and the eggs that need a nest. For every loaded bird this
 * registers its Exile Core egg and a hay and a twig {@link BirdNestBlock} for its egg (Incubation's own blocks, which
 * register themselves with the empty nest), and gives the bird a {@link NestGoal}: lay into a nest, and when fed, sit
 * on its nest and hatch an egg into a chick. Birds that already are {@code EggLayer}s keep Incubation's laying goal and
 * only hatch. Nothing else is touched: other animals get no goal. Loaded only with Incubation (Exile Core loads after
 * it, so its empty nests exist when these register).
 */
public final class BirdNests {
    public static final String MODID = "incubation";
    private static final String PLAN = "/data/exile_core/exile/nests/birds.json";
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileCore.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);
    private static final List<DeferredItem<Item>> OWN_EGGS = new ArrayList<>();
    /** Bird entity type to its egg item, for the birds whose mod is loaded. */
    private static Map<ResourceLocation, ResourceLocation> birds = Map.of();

    private BirdNests() {}

    public static void init(IEventBus modBus, IEventBus game) {
        JsonObject plan = load();
        ModList mods = ModList.get();
        Map<ResourceLocation, ResourceLocation> loaded = new LinkedHashMap<>();
        plan.getAsJsonObject("birds").entrySet().forEach(e -> {
            ResourceLocation bird = ResourceLocation.parse(e.getKey());
            ResourceLocation egg = ResourceLocation.parse(e.getValue().getAsString());
            if (loadedNamespace(mods, bird) && loadedNamespace(mods, egg)) loaded.put(bird, egg);
        });
        birds = Map.copyOf(loaded);
        loaded.values().stream().distinct().filter(egg -> egg.getNamespace().equals(ExileCore.MODID))
                .forEach(egg -> OWN_EGGS.add(ITEMS.registerSimpleItem(egg.getPath(), new Item.Properties().stacksTo(16))));
        plan.getAsJsonObject("nests").entrySet().forEach(e -> {
            ResourceLocation egg = ResourceLocation.parse(e.getKey());
            if (!loaded.containsValue(egg)) return;
            for (String kind : List.of("hay", "twig")) {
                BLOCKS.register(kind + "_" + e.getValue().getAsString() + "_nest", () -> nest(kind, egg));
            }
        });
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.INGREDIENTS) OWN_EGGS.forEach(e::accept);
        });
        modBus.addListener((RegisterGameTestsEvent e) -> e.register(BirdNestGameTest.class));
        game.addListener(BirdNests::onJoin);
    }

    /** The egg {@code type} lays, if it is a loaded bird whose egg exists. */
    public static Optional<Item> eggOf(EntityType<?> type) {
        ResourceLocation egg = birds.get(BuiltInRegistries.ENTITY_TYPE.getKey(type));
        if (egg == null) return Optional.empty();
        Item item = BuiltInRegistries.ITEM.get(egg);
        return item == Items.AIR ? Optional.empty() : Optional.of(item);
    }

    /** The loaded birds, entity type to egg item id. */
    public static Map<ResourceLocation, ResourceLocation> birds() { return birds; }

    private static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || !(event.getEntity() instanceof Animal bird)) return;
        Optional<Item> egg = eggOf(bird.getType());
        if (egg.isEmpty() || bird.goalSelector.getAvailableGoals().stream().anyMatch(g -> g.getGoal() instanceof NestGoal)) return;
        bird.goalSelector.addGoal(3, new NestGoal(bird, egg.get()));
    }

    private static Block nest(String kind, ResourceLocation egg) {
        Block empty = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath(MODID, kind + "_nest"));
        if (!(empty instanceof EmptyNestBlock emptyNest)) {
            throw new IllegalStateException("incubation:" + kind + "_nest is not registered before Exile Core's nests");
        }
        return new BirdNestBlock(() -> BuiltInRegistries.ITEM.get(egg), emptyNest, BlockBehaviour.Properties.ofFullCopy(emptyNest));
    }

    private static boolean loadedNamespace(ModList mods, ResourceLocation id) {
        return id.getNamespace().equals("minecraft") || id.getNamespace().equals(ExileCore.MODID) || mods.isLoaded(id.getNamespace());
    }

    private static JsonObject load() {
        try (InputStream in = BirdNests.class.getResourceAsStream(PLAN)) {
            if (in == null) throw new IllegalStateException("missing " + PLAN);
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
