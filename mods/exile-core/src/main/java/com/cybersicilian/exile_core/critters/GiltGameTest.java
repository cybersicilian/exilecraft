package com.cybersicilian.exile_core.critters;

import com.cybersicilian.exile_core.gametest.Arena;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.alchemy.AlchemyComponents;
import com.cybersicilian.exile_core.alchemy.AlchemyRegistry;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Bee;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Gilt (#488): brushed from a gilded critter once a day, and a Gilded draught doses every player nearby. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class GiltGameTest {
    private GiltGameTest() {}

    @GameTest(template = "empty")
    public static void aGildedBeeIsBrushedForGiltOnceADay(GameTestHelper helper) {
        Arena.whenLoaded(helper, new BlockPos(-3, 0, -3), new BlockPos(5, 6, 5), () -> {
            Bee bee = helper.spawn(EntityType.BEE, new BlockPos(1, 2, 1));
            bee.setNoAi(true);
            Player player = helper.makeMockPlayer(GameType.SURVIVAL);
            ItemStack brush = new ItemStack(Items.BRUSH);
            player.setItemInHand(InteractionHand.MAIN_HAND, brush);
            if (GiltBrushing.brush(bee, player, InteractionHand.MAIN_HAND)) {
                helper.fail("A plain bee has no gilt");
                return;
            }
            Gilding.gild(bee);
            if (!GiltBrushing.brush(bee, player, InteractionHand.MAIN_HAND)) {
                helper.fail("A gilded bee should give gilt to the brush");
                return;
            }
            if (GiltBrushing.brush(bee, player, InteractionHand.MAIN_HAND)) {
                helper.fail("Its gilt should take a day to grow back");
                return;
            }
            if (brush.getDamageValue() != GiltBrushing.BRUSH_WEAR) {
                helper.fail("Brushing should wear the brush by " + GiltBrushing.BRUSH_WEAR + ", got " + brush.getDamageValue());
                return;
            }
            helper.succeedWhen(() -> helper.assertTrue(helper.getLevel().getEntitiesOfClass(ItemEntity.class,
                    bee.getBoundingBox().inflate(2), e -> e.getItem().is(AlchemyRegistry.GILT.get())).size() == 1,
                    "one gilt should lie by the bee"));
        });
    }

    @GameTest(template = "empty")
    public static void aGildedDraughtIsSharedWithPlayersNearby(GameTestHelper helper) {
        // The stranger stands 20 blocks out, past the template: wait until every player's chunk is loaded.
        Arena.whenLoaded(helper, BlockPos.ZERO, new BlockPos(22, 3, 2), () -> sharedDraught(helper));
    }

    private static void sharedDraught(GameTestHelper helper) {
        // Plain mock players added to the level: in-world server players would need a client for Curios' sync.
        Vec3 at = helper.absoluteVec(new Vec3(1.5, 2, 1.5));
        Player drinker = joined(helper, at), friend = joined(helper, at.add(3, 0, 0)), stranger = joined(helper, at.add(20, 0, 0));
        ItemStack draught = new ItemStack(AlchemyRegistry.DRAUGHT.get());
        draught.set(AlchemyRegistry.BREW.get(), new AlchemyComponents.Brew("draught", "water",
                List.of(new AlchemyComponents.BrewEffect("owl_eye_draught", 1, 1f)), false, false,
                List.of("gilded"), 0, 0, 0L));
        draught.finishUsingItem(helper.getLevel(), drinker);
        boolean ok = drinker.hasEffect(MobEffects.NIGHT_VISION) && friend.hasEffect(MobEffects.NIGHT_VISION)
                && !stranger.hasEffect(MobEffects.NIGHT_VISION);
        int drinkerTicks = drinker.hasEffect(MobEffects.NIGHT_VISION) ? drinker.getEffect(MobEffects.NIGHT_VISION).getDuration() : -1;
        for (Player p : List.of(drinker, friend, stranger)) p.discard();
        if (!ok) helper.fail("Night vision should reach the drinker and the friend 3 blocks away, not the stranger 20 away");
        else if (drinkerTicks > 480 * 20 / 2 + 20) helper.fail("A shared dose should last half as long, got " + drinkerTicks + " ticks");
        else helper.succeed();
    }

    private static Player joined(GameTestHelper helper, Vec3 at) {
        Player p = helper.makeMockPlayer(GameType.SURVIVAL);
        p.moveTo(at);
        helper.getLevel().addFreshEntity(p);
        return p;
    }
}
