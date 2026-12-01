package com.cybersicilian.exile_legends.factions;

import com.cybersicilian.exile.rules.FactionStanding;
import com.cybersicilian.exile_commons.resident.SpecialistArrivals;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.ResidentBodies;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_legends.ExileLegends;
import com.cybersicilian.exile_legends.world.ChronicleData;
import com.jamming_dino.jd_resource_nodes.api.NodeStrainAccess;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * #1283: a town friendly with the kobold warrens takes in their delver (a kobold, as a Commons resident), which digs the
 * town's Resource Node into its storage: a normal iron node gives {@link Delvers#HARVESTS} harvests of two raw iron,
 * strains the node by as many harvests, and digs once a day. Needs Mobs of Mythology and Resource Nodes.
 */
@GameTestHolder(ExileLegends.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DelverGameTest {
    private static final BlockPos NODE = new BlockPos(3, 1, 3), CHEST = new BlockPos(1, 1, 1);

    private DelverGameTest() {}

    @GameTest(template = "empty")
    public static void aFriendlyTownsKoboldDelverDigsItsNodeIntoTheStores(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        MinecraftServer server = level.getServer();
        Optional<Faction> kobolds = Factions.INSTANCE.all().stream()
                .filter(f -> f.envoy().map(Faction.Envoy::delves).orElse(false)).findFirst();
        if (kobolds.isEmpty()) { h.fail("no faction with a delver is loaded (Mobs of Mythology?)"); return; }
        Faction f = kobolds.get();
        Faction.Envoy envoy = f.envoy().get();
        h.setBlock(NODE, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("jd_resource_nodes", "node_iron_normal")));
        h.setBlock(CHEST, Blocks.CHEST);
        SettlementData.Town town = SettlementData.get(server).found(level, h.absolutePos(new BlockPos(1, 2, 1)), "Delvingham");
        FactionStandings standings = FactionStandings.get(server);
        UUID id = town.settlement.id;

        long day = ChronicleData.day(server) + 1;
        while (!standings.tier(id, f).spares()) standings.apply(id, f, FactionStanding.Event.GIFT, day++);
        boolean ready = SpecialistArrivals.waiting(level, town).stream()
                .filter(w -> w.id().toString().equals(envoy.resident())).anyMatch(SpecialistArrivals.Waiting::ready);
        if (!ready) { h.fail("a friendly town should be ready for " + envoy.resident()); return; }

        // It moves in as the dawn step does it: on the town's books, then spawned from the pending list.
        Townsperson person = new Townsperson(UUID.randomUUID(), envoy.resident());
        person.spawnPending = true;
        town.settlement.people.add(person);
        if (!ResidentBodies.spawn(level, town, person).orElse(false)) { h.fail("no body was made for the delver"); return; }
        if (!(level.getEntity(person.id) instanceof Mob body)
                || !BuiltInRegistries.ENTITY_TYPE.getKey(body.getType()).toString().equals(envoy.entity())) {
            h.fail("the delver should be a " + envoy.entity());
            return;
        }
        if (!"resident".equals(body.getPersistentData().getString(FactionHooks.ROLE))) { h.fail("the delver isn't marked a resident"); return; }

        BlockPos node = h.absolutePos(NODE);
        long today = ChronicleData.day(server);
        h.startSequence()
                .thenWaitUntil(() -> {   // the node is in the index once its block entity has loaded
                    if (Delvers.vein(level, town).filter(v -> v.pos().equals(node)).isEmpty()) h.fail("the town's node isn't found");
                })
                .thenExecute(() -> {
                    int stored = Delvers.dig(level, town, body, today);
                    int expected = Delvers.HARVESTS * NodeStrainAccess.rule().yield(
                            com.jamming_dino.jd_resource_nodes.strain.Purity.NORMAL);
                    if (stored != expected) h.fail("the delver should store " + expected + " raw iron, stored " + stored);
                    if (!(level.getBlockEntity(h.absolutePos(CHEST)) instanceof ChestBlockEntity chest)
                            || chest.countItem(Items.RAW_IRON) != expected) {
                        h.fail("the raw iron should be in the town's chest");
                    }
                    if (NodeStrainAccess.strain(level, node).orElse(0) < Delvers.HARVESTS) h.fail("the node should carry the dig's strain");
                    if (Delvers.dig(level, town, body, today) != 0) h.fail("a delver digs once a day");
                })
                .thenSucceed();
    }
}
