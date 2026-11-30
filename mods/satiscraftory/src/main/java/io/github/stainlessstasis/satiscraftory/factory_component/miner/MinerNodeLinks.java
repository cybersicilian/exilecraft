package io.github.stainlessstasis.satiscraftory.factory_component.miner;

import com.jamming_dino.jd_resource_nodes.strain.Purity;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.stainlessstasis.manifold.factory.FactoryNetwork;
import io.github.stainlessstasis.manifold.factory_component.producer.Producer;
import io.github.stainlessstasis.manifold.port.SavedDataType;
import io.github.stainlessstasis.satiscraftory.Satiscraftory;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Which Resource Nodes node each miner mines, and the miner's running account of that node: its strain as the miner
 * last knew it plus what it mined since, and the strain it still owes the node (#1141). The account lives here, not
 * in the miner's block entity, because the engine runs a miner while its chunk is unloaded; the miner settles it with
 * the node whenever both are loaded ({@link MinerBlockEntity#settle}). One server-wide file, like the engine's own.
 */
@EventBusSubscriber(modid = Satiscraftory.MODID)
public final class MinerNodeLinks extends SavedData {
    /** One miner's node: where it is, what it yields, and the strain account. Mutable; mark the data dirty after. */
    public static final class Link {
        private static final Codec<Purity> PURITY_CODEC = Codec.STRING.xmap(Purity::valueOf, Enum::name);
        static final Codec<Link> CODEC = RecordCodecBuilder.create(i -> i.group(
                BlockPos.CODEC.fieldOf("node").forGetter(link -> link.node),
                ResourceLocation.CODEC.fieldOf("item").forGetter(link -> link.item),
                PURITY_CODEC.fieldOf("purity").forGetter(link -> link.purity),
                Codec.DOUBLE.fieldOf("strain").forGetter(link -> link.strain),
                Codec.DOUBLE.fieldOf("owed").forGetter(link -> link.owed)
        ).apply(i, Link::new));

        final BlockPos node;
        ResourceLocation item;
        Purity purity;
        double strain;
        double owed;

        Link(BlockPos node, ResourceLocation item, Purity purity, double strain, double owed) {
            this.node = node.immutable();
            this.item = item;
            this.purity = purity;
            this.strain = strain;
            this.owed = owed;
        }
    }

    private record Entry(GlobalPos miner, Link link) {
        static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(
                GlobalPos.CODEC.fieldOf("miner").forGetter(Entry::miner),
                Link.CODEC.fieldOf("link").forGetter(Entry::link)
        ).apply(i, Entry::new));
    }

    public static final SavedDataType<MinerNodeLinks> TYPE = new SavedDataType<>(
            Satiscraftory.id("miner_node_links"),
            MinerNodeLinks::new,
            Entry.CODEC.listOf().xmap(MinerNodeLinks::fromEntries, MinerNodeLinks::entries)
    );

    private final Map<GlobalPos, Link> byMiner = new HashMap<>();

    public static MinerNodeLinks get(ServerLevel level) {
        return TYPE.get(level.getServer().overworld().getDataStorage());
    }

    private static MinerNodeLinks fromEntries(List<Entry> entries) {
        MinerNodeLinks links = new MinerNodeLinks();
        entries.forEach(entry -> links.byMiner.put(entry.miner(), entry.link()));
        return links;
    }

    private List<Entry> entries() {
        return byMiner.entrySet().stream().map(e -> new Entry(e.getKey(), e.getValue())).toList();
    }

    @Override
    public @NotNull CompoundTag save(@NotNull CompoundTag tag, HolderLookup.@NotNull Provider registries) {
        return TYPE.save(this, tag, registries);
    }

    public @Nullable Link get(GlobalPos miner) {
        return byMiner.get(miner);
    }

    public void put(GlobalPos miner, Link link) {
        byMiner.put(miner, link);
        setDirty();
    }

    public void remove(GlobalPos miner) {
        if (byMiner.remove(miner) != null) setDirty();
    }

    /** Whether another miner than {@code except} already mines the node at {@code node}. One miner per node. */
    public boolean isTaken(GlobalPos node, @Nullable GlobalPos except) {
        for (Map.Entry<GlobalPos, Link> entry : byMiner.entrySet()) {
            if (entry.getKey().equals(except) || !entry.getKey().dimension().equals(node.dimension())) continue;
            if (entry.getValue().node.equals(node.pos())) return true;
        }
        return false;
    }

    /** Restored producers come back with the engine's plain meter; give every linked miner its node meter again. */
    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        ServerLevel overworld = event.getServer().overworld();
        MinerNodeLinks links = get(overworld);
        FactoryNetwork network = FactoryNetwork.get(overworld);
        for (GlobalPos miner : List.copyOf(links.byMiner.keySet())) {
            Producer producer = network.getProducer(miner);
            if (producer == null) {
                links.remove(miner);
                continue;
            }
            NodeHarvestMeter.attach(links, miner, producer);
        }
    }
}
