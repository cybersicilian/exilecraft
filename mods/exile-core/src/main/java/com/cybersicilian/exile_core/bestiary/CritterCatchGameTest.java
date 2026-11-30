package com.cybersicilian.exile_core.bestiary;

import com.cybersicilian.exile_core.gametest.Arena;
import com.cybersicilian.exile.rules.bestiary.BestiaryEntry;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.data.ExileXp;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cod;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * #414: a cod scooped into a water bucket is one study of its page and pays the first stage's Exploration XP; a
 * creature that dies while watched is no catch. The interact event skips fake players (deployers), so these call the
 * rule it calls, then let vanilla's bucket do the catching.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class CritterCatchGameTest {
    private static final ResourceLocation COD = ResourceLocation.withDefaultNamespace("cod");
    private static final ResourceLocation ZOMBIE = ResourceLocation.withDefaultNamespace("zombie");

    private CritterCatchGameTest() {}

    private static ServerPlayer player(GameTestHelper helper) {
        return FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.randomUUID(), "catch-test"));
    }

    @GameTest(template = "empty")
    public static void aBucketedCodIsAStudy(GameTestHelper helper) {
        Arena.whenLoaded(helper, new BlockPos(-3, 0, -3), new BlockPos(5, 6, 5), () -> {
            ServerPlayer p = player(helper);
            Cod cod = helper.spawn(EntityType.COD, new BlockPos(1, 2, 1));
            cod.setNoAi(true);
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WATER_BUCKET));
            CritterCatch.watch(p, cod);
            cod.interact(p, InteractionHand.MAIN_HAND);
            helper.runAfterDelay(2, () -> {
                if (!p.getMainHandItem().is(Items.COD_BUCKET)) helper.fail("The water bucket should have caught the cod");
                else if (Bestiary.studies(p).count(COD) != 1 || Bestiary.stage(p, COD) != 1)
                    helper.fail("A caught cod should be one study and page stage 1, got " + Bestiary.studies(p).count(COD));
                else if (!ExileXp.of(p).progress().seen(BestiaryEntry.firstKey(COD.toString(), 1)))
                    helper.fail("The first catch should pay stage 1's Exploration first");
                else helper.succeed();
            });
        });
    }

    @GameTest(template = "empty")
    public static void aCreatureThatDiesIsNoCatch(GameTestHelper helper) {
        Arena.whenLoaded(helper, new BlockPos(-3, 0, -3), new BlockPos(5, 6, 5), () -> {
            ServerPlayer p = player(helper);
            Zombie zombie = helper.spawn(EntityType.ZOMBIE, new BlockPos(1, 2, 1));
            zombie.setNoAi(true);
            CritterCatch.watch(p, zombie);
            zombie.kill();
            helper.runAfterDelay(2, () -> {
                if (Bestiary.studies(p).count(ZOMBIE) != 0) helper.fail("A watched creature that died counted as a catch");
                else helper.succeed();
            });
        });
    }
}
