package com.cybersicilian.exile_genomics;

import com.cybersicilian.exile.rules.genome.Genome;
import com.cybersicilian.exile_genomics.packet.SeedPacketContents;
import com.cybersicilian.exile_genomics.packet.SeedPacketItem;
import com.cybersicilian.exile_genomics.packet.SeedPackets;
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
 * Exile Genomics (#54): the one genome for everything you breed, crops first. The genetics itself is pure rules in
 * libs/exile-rules ({@code com.cybersicilian.exile.rules.genome}); this mod puts genes on seeds and planted crops,
 * crosses crops that stand side by side, and reads genes with the Breeder's Loupe. Gene sets are data
 * ({@link GenomeKind}). Seeds of one kind fold into a seed packet that keeps each seed whole ({@link SeedPackets}). Design: the design document's "Bees and genetics"; docs/genomics.md.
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
    public static final DeferredHolder<MapCodec<? extends IGlobalLootModifier>, MapCodec<CropHarvest>> CROP_HARVEST =
            LOOT_MODIFIERS.register("crop_harvest", () -> CropHarvest.CODEC);
    public static final DeferredItem<BreedersLoupe> BREEDERS_LOUPE = ITEMS.registerItem("breeders_loupe", BreedersLoupe::new);
    /** What a seed packet holds: one kind of seed in lines, each seed kept whole (genes and all). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<SeedPacketContents>> SEED_PACKET_CONTENTS =
            COMPONENTS.registerComponentType("seed_packet", b -> b.persistent(SeedPacketContents.CODEC).networkSynchronized(SeedPacketContents.STREAM));
    /** Formed by itself from two or more stacks of one seed ({@link SeedPackets}); never crafted. */
    public static final DeferredItem<SeedPacketItem> SEED_PACKET = ITEMS.registerItem("seed_packet", SeedPacketItem::new);

    public ExileGenomics(IEventBus modBus, ModContainer container) {
        PlantedGenes.type = PLANTED;
        PlantedGenes.pollen = HAND_POLLEN;
        COMPONENTS.register(modBus);
        ATTACHMENTS.register(modBus);
        LOOT_MODIFIERS.register(modBus);
        ITEMS.register(modBus);
        modBus.addListener((DataPackRegistryEvent.NewRegistry e) ->
                e.dataPackRegistry(GenomeKind.REGISTRY, GenomeKind.CODEC, GenomeKind.CODEC));
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) e.accept(BREEDERS_LOUPE);
        });
        CropEvents.init();
        CropPerks.init();   // Farming's Backcross and Hand Pollination, Foraging's Wild Seed (#2421)
        SeedPackets.init();   // seeds of one kind fold into a packet
        if (net.neoforged.fml.ModList.get().isLoaded("complicated_bees")) {   // the loupe reads bees (#804)
            modBus.addListener((net.neoforged.neoforge.event.RegisterGameTestsEvent e) ->
                    e.register(com.cybersicilian.exile_genomics.gametest.BeeLoupeGameTest.class));
        }
    }
}
