package com.cybersicilian.exile_legends.factions;

import com.cybersicilian.exile.rules.FactionStanding;
import com.cybersicilian.exile_commons.town.TownGround;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownStock;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_legends.world.ChronicleData;
import com.jamming_dino.jd_resource_nodes.api.NodeFinder;
import com.jamming_dino.jd_resource_nodes.api.NodeStrainAccess;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * The kobold delver (#1283, docs/mob-uses-and-factions.md § 4): an envoy whose faction file gives it the work
 * {@link Faction.Envoy#DELVE} digs instead of keeping a shop. Once a day, while its body is loaded and the town isn't
 * hostile with its faction, it goes to the nearest Resource Node on the town's ground ({@link NodeFinder}, the node
 * index of #1271), draws {@link #HARVESTS} harvests there at the node's purity, and puts the ore into the town's storage
 * ({@link TownStock}). The node carries the strain as after a hand harvest ({@link NodeStrainAccess#addStrain}), so a
 * delver wears a node down as a player would and the pressurizer keeps it alive. Using the delver tells where it digs.
 * Loaded only with Resource Nodes ({@code jd_resource_nodes}); {@link FactionHooks#register} checks.
 */
public final class Delvers {
    /** Harvests a delver draws a day: a day's digging by hand, as a townsperson's job (a normal node: 8 raw ore). */
    public static final int HARVESTS = 4;
    /** The town's nodes: those on its ground. */
    public static final int REACH = TownGround.RADIUS;
    /** Persistent-data key on a delver's body: the last day it dug. */
    static final String DUG = "exile_legends.delver_dug";
    private static final int CHECK_TICKS = 200;

    private Delvers() {
    }

    static void register(IEventBus game) {
        game.addListener(Delvers::onTick);
        game.addListener(Delvers::onInteract);   // after a faction's gift (FactionHooks, also NORMAL, registered first)
    }

    /** A node the delver can work: where, what it yields and how much one harvest gives. */
    public record Vein(BlockPos pos, ResourceLocation item, int perHarvest) {
    }

    /** The nearest loaded, unspent node within {@link #REACH} of the town's centre. */
    public static Optional<Vein> vein(ServerLevel level, SettlementData.Town town) {
        for (NodeFinder.Found f : NodeFinder.nearest(level, town.center, REACH, null, 16)) {
            if (NodeStrainAccess.isSpent(level, f.pos())) continue;
            Optional<NodeStrainAccess.NodeView> view = NodeStrainAccess.view(level, f.pos());
            if (view.isPresent()) {
                return Optional.of(new Vein(f.pos(), view.get().item(), NodeStrainAccess.rule().yield(view.get().purity())));
            }
        }
        return Optional.empty();
    }

    /**
     * One day's digging: draws from the town's nearest node into its storage and strains the node for what was
     * stored. Returns the items stored (0 when it already dug today, has no node, or the stores are full).
     */
    public static int dig(ServerLevel level, SettlementData.Town town, Mob delver, long day) {
        if (delver.getPersistentData().getLong(DUG) >= day) return 0;
        delver.getPersistentData().putLong(DUG, day);
        Optional<Vein> vein = vein(level, town);
        if (vein.isEmpty()) return 0;
        Vein v = vein.get();
        ItemStack haul = new ItemStack(BuiltInRegistries.ITEM.get(v.item()), v.perHarvest() * HARVESTS);
        int stored = haul.getCount() - TownStock.put(level, town, haul, false).getCount();
        if (stored <= 0) {
            Cue.say(delver, Component.translatable("exile_legends.delver.stores_full"));
            return 0;
        }
        NodeStrainAccess.addStrain(level, v.pos(), (double) stored / v.perHarvest());
        delver.getNavigation().moveTo(v.pos().getX() + 0.5, v.pos().getY() + 1, v.pos().getZ() + 0.5, 1.0);
        Cue.done(level, v.pos());
        return stored;
    }

    /** Every ten seconds, each town's loaded delvers dig if they haven't today. */
    static void onTick(ServerTickEvent.Post e) {
        MinecraftServer server = e.getServer();
        if (server.getTickCount() % CHECK_TICKS != 0) return;
        long day = ChronicleData.day(server);
        for (SettlementData.Town town : SettlementData.get(server).towns()) {
            ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION,
                    ResourceLocation.parse(town.dimension == null ? "minecraft:overworld" : town.dimension)));
            if (level == null) continue;
            for (Townsperson p : town.settlement.people) {
                Optional<Faction> f = delversFaction(p.specialist);
                if (f.isPresent() && level.getEntity(p.id) instanceof Mob body && body.isAlive()
                        && FactionStandings.get(server).tier(town.settlement.id, f.get()) != FactionStanding.Tier.HOSTILE) {
                    dig(level, town, body, day);
                }
            }
        }
    }

    /** Using a delver: it says which node it digs and how far off, or that the town has none near. */
    static void onInteract(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getTarget() instanceof Mob body) || event.getHand() != InteractionHand.MAIN_HAND
                || !(body.level() instanceof ServerLevel level)
                || !"resident".equals(body.getPersistentData().getString(FactionHooks.ROLE))) return;
        Optional<Townsperson> person = Optional.empty();
        SettlementData.Town home = null;
        for (SettlementData.Town t : SettlementData.get(level.getServer()).towns()) {
            person = t.settlement.person(body.getUUID());
            if (person.isPresent()) {
                home = t;
                break;
            }
        }
        if (home == null || delversFaction(person.get().specialist).isEmpty()) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        Optional<Vein> vein = vein(level, home);
        Cue.say(body, vein.map(v -> Component.translatable("exile_legends.delver.digs",
                        new ItemStack(BuiltInRegistries.ITEM.get(v.item())).getHoverName(),
                        (int) Math.sqrt(v.pos().distSqr(body.blockPosition()))))
                .orElse(Component.translatable("exile_legends.delver.no_node", home.settlement.name)));
    }

    /** The faction of a specialist who is a delving envoy. */
    private static Optional<Faction> delversFaction(String specialist) {
        return Factions.INSTANCE.ofResident(specialist)
                .filter(f -> f.envoy().map(Faction.Envoy::delves).orElse(false)
                        && f.envoy().get().resident().equals(specialist));
    }
}
