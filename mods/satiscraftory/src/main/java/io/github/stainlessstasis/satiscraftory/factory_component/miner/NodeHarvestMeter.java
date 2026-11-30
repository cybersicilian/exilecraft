package io.github.stainlessstasis.satiscraftory.factory_component.miner;

import com.jamming_dino.jd_resource_nodes.api.NodeStrainAccess;
import com.jamming_dino.jd_resource_nodes.strain.NodeStrain;
import io.github.stainlessstasis.manifold.factory_component.RunMeter;
import io.github.stainlessstasis.manifold.factory_component.producer.Producer;
import io.github.stainlessstasis.manifold.pollution.PollutionMeter;
import net.minecraft.core.GlobalPos;
import net.minecraft.resources.ResourceLocation;

/**
 * A miner's producer meter (#1141): the engine tells it each item the miner makes, on either clock, and it runs the
 * node's own strain rule on the miner's {@link MinerNodeLinks.Link}. Each item is {@code 1 / yield} of a harvest of
 * strain; the next item takes {@code refill / yield} ticks at the strain the node now carries; a spent node stops the
 * miner. So a miner mines a node exactly as fast as the node refills (Resource Nodes' purity yield and strain
 * stretch), runs on while unloaded, and the pressurizer's relief keeps it going. Pollution still goes to the engine's
 * {@link PollutionMeter}.
 */
final class NodeHarvestMeter implements RunMeter {
    private final RunMeter pollution;
    private final Producer producer;
    private final MinerNodeLinks links;
    private final GlobalPos miner;

    private NodeHarvestMeter(RunMeter pollution, Producer producer, MinerNodeLinks links, GlobalPos miner) {
        this.pollution = pollution;
        this.producer = producer;
        this.links = links;
        this.miner = miner;
    }

    /** Gives the miner's producer this meter and its node's current pace. */
    static void attach(MinerNodeLinks links, GlobalPos miner, Producer producer) {
        producer.setRunMeter(new NodeHarvestMeter(new PollutionMeter(miner), producer, links, miner));
        MinerNodeLinks.Link link = links.get(miner);
        if (link != null) pace(producer, link);
    }

    @Override
    public void ran(ResourceLocation kind, long ticks) {
        pollution.ran(kind, ticks);
        MinerNodeLinks.Link link = links.get(miner);
        if (link == null) return;
        double harvest = 1.0 / NodeStrainAccess.rule().yield(link.purity);
        link.strain += harvest;
        link.owed += harvest;
        links.setDirty();
        pace(producer, link);
    }

    /** Sets the producer's item, interval and activity from the node's account. */
    static void pace(Producer producer, MinerNodeLinks.Link link) {
        NodeStrain rule = NodeStrainAccess.rule();
        producer.setItemId(link.item);
        if (rule.isSpent(link.strain, link.purity)) {
            producer.setActive(false);
            return;
        }
        int refill = rule.refillTicks(NodeStrainAccess.baseRefillTicks(), link.strain, link.purity);
        producer.setInterval(Math.max(1, (long) Math.ceil((double) refill / rule.yield(link.purity))));
        producer.setActive(true);
    }
}
