package com.cybersicilian.exile_core.critters;

import com.cybersicilian.exile_core.gametest.Arena;
import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Bee;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A gilded critter carries its name and mark, never despawns, and keeps both through a save, as a jar stores it; and
 * {@code /exile gild} gilds the nearest gildable critter, skipping anything outside the tag.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class GildingGameTest {
    private GildingGameTest() {}

    @GameTest(template = "empty")
    public static void gildedCritterKeepsItsGold(GameTestHelper helper) {
        Arena.whenLoaded(helper, new BlockPos(-3, 0, -3), new BlockPos(5, 6, 5), () -> {
            if (!EntityType.BEE.is(Gilding.GILDABLE) || EntityType.ZOMBIE.is(Gilding.GILDABLE)) {
                helper.fail("#exile_core:gildable should hold the bee and not the zombie");
                return;
            }
            Bee bee = helper.spawn(EntityType.BEE, new BlockPos(1, 2, 1));
            bee.setNoAi(true);
            Gilding.gild(bee);
            if (!Gilding.isGilded(bee) || !bee.isPersistenceRequired() || !bee.hasCustomName()
                    || !(bee.getCustomName().getContents() instanceof TranslatableContents t && t.getKey().equals("exile_core.gilded"))) {
                helper.fail("A gilded bee should be marked, persistent and named Gilded, got " + bee.getCustomName());
                return;
            }
            CompoundTag saved = new CompoundTag();
            bee.save(saved); // what a Supplementaries jar keeps of its critter
            Bee copy = EntityType.BEE.create(helper.getLevel());
            if (copy == null) {
                helper.fail("Could not create a bee");
                return;
            }
            copy.load(saved);
            if (!Gilding.isGilded(copy) || !copy.hasCustomName()) helper.fail("A saved and reloaded gilded bee lost its gold");
            else helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void gildCommandGildsTheNearestCritter(GameTestHelper helper) {
        Arena.whenLoaded(helper, new BlockPos(-3, 0, -3), new BlockPos(5, 6, 5), () -> {
            Zombie zombie = helper.spawn(EntityType.ZOMBIE, new BlockPos(1, 2, 2));
            zombie.setNoAi(true);
            Bee bee = helper.spawn(EntityType.BEE, new BlockPos(2, 2, 3));
            bee.setNoAi(true);
            Vec3 at = Vec3.atCenterOf(helper.absolutePos(new BlockPos(1, 2, 1)));
            var source = helper.getLevel().getServer().createCommandSourceStack()
                    .withLevel(helper.getLevel()).withPosition(at).withPermission(2).withSuppressedOutput();
            helper.getLevel().getServer().getCommands().performPrefixedCommand(source, "exile gild");
            if (Gilding.isGilded(zombie)) helper.fail("/exile gild gilded a zombie, which is not #exile_core:gildable");
            else if (!Gilding.isGilded(bee) || !bee.isPersistenceRequired()) helper.fail("/exile gild should gild the nearby bee");
            else helper.succeed();
        });
    }
}
