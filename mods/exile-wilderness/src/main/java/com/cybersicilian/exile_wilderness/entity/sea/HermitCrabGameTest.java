package com.cybersicilian.exile_wilderness.entity.sea;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.entity.WildEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileWilderness.MODID)
@PrefixGameTestTemplate(false)
public final class HermitCrabGameTest {
    private HermitCrabGameTest() {}

    @GameTest(template = "empty")
    public static void shellTradeLeavesGiftsAndSurvivesReload(GameTestHelper h) {
        var type = WildEntities.SEA_CREATURES.get(SeaCreature.Kind.HERMIT_CRAB).get();
        SeaCreature crab = h.spawn(type, new BlockPos(1, 2, 1));
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
        h.assertTrue(SeaVerbs.used(crab, player, InteractionHand.MAIN_HAND) == InteractionResult.PASS, "other items are not accepted");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.NAUTILUS_SHELL, 2));
        SeaVerbs.used(crab, player, InteractionHand.MAIN_HAND);
        h.assertTrue(player.getMainHandItem().getCount() == 1 && crab.flag(SeaCreature.LOADED), "one shell is accepted and worn");
        var gifts = h.getLevel().getEntitiesOfClass(ItemEntity.class, crab.getBoundingBox().inflate(3));
        h.assertTrue(!gifts.isEmpty(), "the crab leaves gathered items");
        h.assertTrue(gifts.stream().map(ItemEntity::getItem).noneMatch(s -> s.is(Items.PRISMARINE_SHARD)
                || s.is(Items.PRISMARINE_CRYSTALS) || s.is(Items.GOLD_NUGGET) || s.is(Items.LAPIS_LAZULI)),
                "a fresh hunter cannot trade a shell for later stock");
        SeaVerbs.used(crab, player, InteractionHand.MAIN_HAND);
        h.assertTrue(player.getMainHandItem().getCount() == 1, "a second shell is refused on the same day");
        h.assertTrue(h.getLevel().getEntitiesOfClass(ItemEntity.class, crab.getBoundingBox().inflate(3)).size() == gifts.size(), "refusal creates no extra gifts");
        CompoundTag saved = crab.saveWithoutId(new CompoundTag());
        SeaCreature restored = type.create(h.getLevel());
        h.assertTrue(restored != null, "the crab can be recreated");
        restored.load(saved);
        h.assertTrue(restored.flag(SeaCreature.LOADED) && restored.memory == crab.memory, "shell and trade day survive reload");
        h.succeed();
    }
}
