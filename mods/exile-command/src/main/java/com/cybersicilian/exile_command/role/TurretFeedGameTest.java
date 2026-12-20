package com.cybersicilian.exile_command.role;

import com.cybersicilian.exile.rules.Turrets;
import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_command.compat.CoreTurrets;
import com.cybersicilian.exile_command.net.DefenceView;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_core.defense.DefenseRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Turret cards (#1924): a card set from the post is kept on the turret, and a hauler keeps a fed turret's crate in
 * rounds from the town's stores (a new turret is fed) while one whose card says not to is left alone. The hauler is a farmer (farmers haul) with no home,
 * so the stores it uses are the ones round the town's centre.
 */
@GameTestHolder(ExileCommand.MODID)
@PrefixGameTestTemplate(false)
public final class TurretFeedGameTest {
    private static final BlockPos CENTER = new BlockPos(6, 1, 6), STORES = new BlockPos(6, 1, 4), TURRET = new BlockPos(9, 1, 9),
            CRATE = new BlockPos(9, 1, 10);

    private TurretFeedGameTest() {
    }

    @SuppressWarnings("unchecked")
    private static EntityType<TownspersonEntity> townsperson() {
        return (EntityType<TownspersonEntity>) BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("exile_commons:townsperson"));
    }

    /** A stone field, a town, a barrel of 40 arrows in the stores, an arrow turret with an empty barrel beside it, a hauler. */
    private static BarrelBlockEntity[] town(GameTestHelper h, String name) {
        for (int x = 0; x < 12; x++) for (int z = 0; z < 12; z++) h.setBlock(x, 0, z, Blocks.STONE);
        SettlementData.get(h.getLevel().getServer()).found(h.getLevel(), h.absolutePos(CENTER), name);
        h.setBlock(STORES, Blocks.BARREL);
        BarrelBlockEntity stores = (BarrelBlockEntity) h.getBlockEntity(STORES);
        stores.setItem(0, new ItemStack(Items.ARROW, 40));
        h.setBlock(TURRET, DefenseRegistry.ARROW_TURRET.get().defaultBlockState());
        h.setBlock(CRATE, Blocks.BARREL);
        h.spawn(townsperson(), new BlockPos(3, 1, 3)).setOutfit("farmer");
        return new BarrelBlockEntity[] {stores, (BarrelBlockEntity) h.getBlockEntity(CRATE)};
    }

    private static int arrows(BarrelBlockEntity b) {
        int n = 0;
        for (int i = 0; i < b.getContainerSize(); i++) if (b.getItem(i).is(Items.ARROW)) n += b.getItem(i).getCount();
        return n;
    }

    // Adjacent towns in a single batch share the hauler's search radius and pool both arrow stocks.
    @GameTest(template = "field", batch = "turret_fed", timeoutTicks = 600)
    public static void aHaulerFeedsAFedTurretsCrateFromTheStores(GameTestHelper h) {
        BarrelBlockEntity[] b = town(h, "Quarrel");
        BlockPos turret = h.absolutePos(TURRET);
        h.assertTrue(CoreTurrets.configure(h.getLevel(), turret, Turrets.Priority.FLIERS, false, true), "the arrow turret takes a card");
        DefenceView.Gun gun = CoreTurrets.gun(h.getLevel(), turret);
        h.assertTrue(gun.card() && gun.fed() && gun.priority() == Turrets.Priority.FLIERS && gun.dry(),
                "the card is kept on the turret, and it shows dry: " + gun);
        h.succeedWhen(() -> {
            h.assertTrue(arrows(b[1]) == 40, "the turret's crate should hold the stores' 40 arrows, has " + arrows(b[1]));
            h.assertTrue(arrows(b[0]) == 0, "the stores should be out of arrows, have " + arrows(b[0]));
            h.assertTrue(CoreTurrets.gun(h.getLevel(), turret).rounds() == 40, "the card counts the 40 rounds");
        });
    }

    @GameTest(template = "field", batch = "turret_unfed", timeoutTicks = 200)
    public static void anUnfedTurretsCrateIsLeftAlone(GameTestHelper h) {
        BarrelBlockEntity[] b = town(h, "Fletch");
        h.assertTrue(CoreTurrets.gun(h.getLevel(), h.absolutePos(TURRET)).fed(), "a new turret is fed");
        CoreTurrets.configure(h.getLevel(), h.absolutePos(TURRET), Turrets.Priority.RAIDERS, false, false);
        h.runAfterDelay(180, () -> {
            h.assertTrue(arrows(b[1]) == 0, "nobody stocks a turret whose card isn't fed, has " + arrows(b[1]));
            h.assertTrue(arrows(b[0]) == 40, "the stores keep their arrows");
            h.succeed();
        });
    }
}
