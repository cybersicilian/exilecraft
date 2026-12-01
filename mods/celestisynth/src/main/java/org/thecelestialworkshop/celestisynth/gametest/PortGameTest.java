package org.thecelestialworkshop.celestisynth.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootTable;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.thecelestialworkshop.celestisynth.Celestisynth;
import org.thecelestialworkshop.celestisynth.common.capabilities.CSEntityCapabilityProvider;
import org.thecelestialworkshop.celestisynth.common.entity.mob.natural.Traverser;
import org.thecelestialworkshop.celestisynth.common.registry.CSEntityTypes;
import org.thecelestialworkshop.celestisynth.common.registry.CSItems;
import org.thecelestialworkshop.celestisynth.common.registry.CSRarityTypes;

import java.util.List;

/** Checks that the NeoForge 1.21.1 port loads: items, the rarity extension, data, the entity-state attachment, mobs (#1453). */
@GameTestHolder(Celestisynth.MODID)
@PrefixGameTestTemplate(false)
public final class PortGameTest {
    private PortGameTest() {
    }

    /** The eight weapons are registered with the celestial rarity (the enum extension). */
    @GameTest(template = "empty")
    public static void weaponsAreCelestial(GameTestHelper h) {
        List<ItemStack> weapons = List.of(CSItems.SOLARIS, CSItems.CRESCENTIA, CSItems.BREEZEBREAKER, CSItems.POLTERGEIST,
                CSItems.AQUAFLORA, CSItems.RAINFALL_SERENITY, CSItems.FROSTBOUND, CSItems.KERES).stream().map(i -> new ItemStack(i.get())).toList();
        for (ItemStack stack : weapons) {
            h.assertTrue(stack.getRarity() == CSRarityTypes.CELESTIAL, stack.getItem() + " is not celestial");
        }
        h.succeed();
    }

    /** The converted 1.21 data loads: a recipe and the Traverser's loot table. */
    @GameTest(template = "empty")
    public static void dataLoads(GameTestHelper h) {
        h.assertTrue(h.getLevel().getRecipeManager().byKey(Celestisynth.prefix("celestial_core")).isPresent(), "celestial_core recipe missing");
        LootTable table = h.getLevel().getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, Celestisynth.prefix("entities/traverser")));
        h.assertTrue(table != LootTable.EMPTY, "traverser loot table missing");
        h.succeed();
    }

    /** Frostbound state lives in the attachment: absent until set, then readable. */
    @GameTest(template = "empty")
    public static void entityStateAttaches(GameTestHelper h) {
        Zombie zombie = h.spawn(EntityType.ZOMBIE, new BlockPos(1, 2, 1));
        h.assertTrue(CSEntityCapabilityProvider.existing(zombie).isEmpty(), "state attached before use");
        CSEntityCapabilityProvider.get(zombie).ifPresent(data -> data.setFrostbound(40));
        h.assertTrue(CSEntityCapabilityProvider.existing(zombie).map(d -> d.getFrostbound() == 40).orElse(false), "frostbound not stored");
        h.succeed();
    }

    /** The Traverser spawns and ticks. */
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void traverserSpawns(GameTestHelper h) {
        Traverser traverser = h.spawn(CSEntityTypes.TRAVERSER.get(), new BlockPos(1, 2, 1));
        h.runAfterDelay(20, () -> {
            h.assertTrue(traverser.isAlive(), "traverser died");
            h.succeed();
        });
    }
}
