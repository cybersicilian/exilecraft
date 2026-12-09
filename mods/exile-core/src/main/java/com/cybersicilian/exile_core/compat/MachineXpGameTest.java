package com.cybersicilian.exile_core.compat;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Building any machine the table names pays its builder, whatever its mod (#544): before, only the namespaces a compat
 * class opted in (Create, AE2, Oritech, CC) paid, so 30 of the tables never did. Checks one machine from every loaded
 * namespace with a table (Exile Core's wire bundle, Create's with -PwithMagic) plus a stand-in row on a
 * vanilla block, a namespace no compat class names, so the default run checks the rule too.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class MachineXpGameTest {
    private static final ResourceLocation STAND_IN = ResourceLocation.withDefaultNamespace("blast_furnace");

    private MachineXpGameTest() {}

    @GameTest(template = "empty")
    public static void everyTabledMachinePaysItsBuilder(GameTestHelper helper) {
        Map<String, ResourceLocation> oneEach = new TreeMap<>();
        MachineXpTable.INSTANCE.rows().forEach((id, row) -> {
            if (row.build() > 0 && BuiltInRegistries.BLOCK.containsKey(id)) oneEach.merge(id.getNamespace(), id, (a, b) -> a.compareTo(b) <= 0 ? a : b);
        });
        MachineXpTable.Machine replaced = MachineXpTable.INSTANCE.override(STAND_IN, new MachineXpTable.Machine(5, 0));
        oneEach.putIfAbsent(STAND_IN.getNamespace(), STAND_IN);
        ServerPlayer player = MockPlayers.join(helper, "machinist");
        try {
            ServerLevel level = helper.getLevel();
            List<String> unpaid = new ArrayList<>();
            int y = 1;
            for (ResourceLocation id : oneEach.values()) {
                BlockPos rel = new BlockPos(0, y++, 0);
                helper.setBlock(rel, BuiltInRegistries.BLOCK.get(id));
                BlockSnapshot snapshot = BlockSnapshot.create(level.dimension(), level, helper.absolutePos(rel));
                NeoForge.EVENT_BUS.post(new BlockEvent.EntityPlaceEvent(snapshot, Blocks.STONE.defaultBlockState(), player));
                if (!MachineBuilding.ledger(player).machinesBuilt().contains(id.toString())) unpaid.add(id.toString());
            }
            ExileCore.LOGGER.info("Machine XP GameTest checked {}", oneEach.values());
            if (!unpaid.isEmpty()) helper.fail("Placing these tabled machines paid no Engineering: " + unpaid);
            helper.succeed();
        } finally {
            MachineXpTable.INSTANCE.override(STAND_IN, replaced);
            MockPlayers.leave(player);
        }
    }

    /** A machine's first run of a recipe {@code recipe_skills} names trains that skill, else Engineering (#99). */
    @GameTest(template = "empty")
    public static void aFirstRunTrainsTheRecipesSkill(GameTestHelper helper) {
        helper.assertTrue(MachineBuilding.skillOf(ResourceLocation.fromNamespaceAndPath("create", "milling/wool")) == Skill.TAILORING,
                "milling wool is spinning: Tailoring");
        helper.assertTrue(MachineBuilding.skillOf(ResourceLocation.fromNamespaceAndPath("create", "pressing/iron_ingot")) == Skill.ENGINEERING,
                "any other machine recipe: Engineering");
        helper.succeed();
    }
}
