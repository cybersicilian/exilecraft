package com.cybersicilian.exile_genomics;

import com.cybersicilian.exile.rules.genome.Genome;
import com.cybersicilian.exile.rules.genome.BioticLine;
import com.cybersicilian.exile_core.holder.HolderItem;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DataPackRegistryEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.slf4j.Logger;

/**
 * Exile Genomics (#54): the one genome for everything you breed, crops first, then livestock (#316). The genetics itself is pure rules in
 * libs/exile-rules ({@code com.cybersicilian.exile.rules.genome}); this mod puts genes on seeds and planted crops,
 * crosses crops that stand side by side, and reads genes with the Breeder's Loupe. Gene sets are data
 * ({@link GenomeKind}). Seeds of one kind fold into a seed packet, and bees of one species into a bee box: Exile Core
 * holders that keep each one whole (docs/holders.md). Design: the design document's "Bees and genetics"; docs/genomics.md.
 */
@Mod(ExileGenomics.MODID)
public final class ExileGenomics {
    public static final String MODID = "exile_genomics";
    public static final Logger LOGGER = LogUtils.getLogger();

    private static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, MODID);
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, MODID);
    private static final DeferredRegister<MapCodec<? extends IGlobalLootModifier>> LOOT_MODIFIERS =
            DeferredRegister.create(NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MODID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<BioticLine>> BIOTIC =
            COMPONENTS.registerComponentType("biotic", b -> b.persistent(GenomeCodecs.BIOTIC)
                    .networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.fromCodec(GenomeCodecs.BIOTIC)));

    /** The genome a seed (later a bee, a sapling, a spawn egg of a bred line) carries. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Genome>> GENOME =
            COMPONENTS.registerComponentType("genome", b -> b.persistent(GenomeCodecs.GENOME).networkSynchronized(GenomeCodecs.GENOME_STREAM));
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<PlantedGenes>> PLANTED =
            ATTACHMENTS.register("planted", () -> AttachmentType.builder(PlantedGenes::new)
                    .serialize(PlantedGenes.CODEC, p -> !p.isEmpty()).build());
    /** Hand-brushed pollen on crops (Farming's Hand Pollination, {@link CropPerks}). */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<PlantedGenes>> HAND_POLLEN =
            ATTACHMENTS.register("hand_pollen", () -> AttachmentType.builder(PlantedGenes::new)
                    .serialize(PlantedGenes.CODEC, p -> !p.isEmpty()).build());
    /** Failed mutation tries per field (#1013, {@link CropMutations}). */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<CropMutations.Tries>> MUTATION_TRIES =
            ATTACHMENTS.register("mutation_tries", () -> AttachmentType.builder(CropMutations.Tries::new)
                    .serialize(CropMutations.Tries.CODEC, t -> !t.isEmpty()).build());
    /** A livestock animal's genome (#316, {@link LivestockGenetics}); saved only once it has one. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Genome>> LIVESTOCK_GENOME =
            ATTACHMENTS.register("livestock_genome", () -> AttachmentType.builder(() -> LivestockGenetics.NONE)
                    .serialize(GenomeCodecs.GENOME, g -> !g.species().isEmpty()).build());
    public static final DeferredHolder<MapCodec<? extends IGlobalLootModifier>, MapCodec<CropHarvest>> CROP_HARVEST =
            LOOT_MODIFIERS.register("crop_harvest", () -> CropHarvest.CODEC);
    public static final DeferredItem<BreedersLoupe> BREEDERS_LOUPE = ITEMS.registerItem("breeders_loupe", BreedersLoupe::new);
    /** Holders (Exile Core): every seed of one kind, and every bee of one species, line by line, genes and all. */
    public static final DeferredItem<HolderItem> SEED_PACKET = ITEMS.registerItem("seed_packet", HolderItem::new);
    public static final DeferredItem<HolderItem> BEE_BOX = ITEMS.registerItem("bee_box", HolderItem::new);

    public ExileGenomics(IEventBus modBus, ModContainer container) {
        PlantedGenes.type = PLANTED;
        PlantedGenes.pollen = HAND_POLLEN;
        CropMutations.Tries.type = MUTATION_TRIES;
        LivestockGenetics.type = LIVESTOCK_GENOME;
        COMPONENTS.register(modBus);
        ATTACHMENTS.register(modBus);
        LOOT_MODIFIERS.register(modBus);
        ITEMS.register(modBus);
        PinnedPackets.register(modBus);
        com.cybersicilian.exile_genomics.library.SeedLibrary.register(modBus);   // seeds of every kind, line by line (#2684)
        modBus.addListener((DataPackRegistryEvent.NewRegistry e) ->
                e.dataPackRegistry(GenomeKind.REGISTRY, GenomeKind.CODEC, GenomeKind.CODEC));
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) e.accept(BREEDERS_LOUPE);
        });
        CropEvents.init();
        BioticEvents.init();
        LivestockGenetics.init();   // livestock roll genes, pass them on at breeding, drop by yield (#316)
        CropPerks.init();   // Farming's Backcross and Hand Pollination, Foraging's Wild Seed (#2421)
        HolderItem.LINE_NOTES.add(com.cybersicilian.exile_genomics.SeedLines::note);   // a holder's lines name their genes
        BeeGenes.registerKindKey();   // the bee box holds one species
        HolderItem.CARRIED.add(BeeGenes::discover);   // a boxed bee carried is discovered, as a loose one is (#2715)
        PinnedPackets.init();   // a packet pinned by a crop replants it
        com.cybersicilian.exile_core.greenhouse.GreenhouseHub.install(new GreenhouseBreeding());   // the greenhouse breeds crosses (#2678)
        if (net.neoforged.fml.ModList.get().isLoaded("complicated_bees")) {   // the loupe reads bees (#804)
            modBus.addListener((net.neoforged.neoforge.event.RegisterGameTestsEvent e) ->
                    e.register(com.cybersicilian.exile_genomics.gametest.BeeLoupeGameTest.class));
        }
    }
}
