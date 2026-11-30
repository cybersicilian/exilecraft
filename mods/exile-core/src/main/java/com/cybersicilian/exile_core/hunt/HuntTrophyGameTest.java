package com.cybersicilian.exile_core.hunt;

import com.cybersicilian.exile_core.gametest.Arena;
import com.cybersicilian.exile.rules.hunt.HuntTally;
import com.cybersicilian.exile_core.ExileCore;
import com.mojang.authlib.GameProfile;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Spider;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.BannerItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Hunt trophies (#299): the 50th kill drops the species' trophy to its killer; bosses earn none. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class HuntTrophyGameTest {
    private static final ResourceLocation ZOMBIE = ResourceLocation.withDefaultNamespace("zombie");
    private static final ResourceLocation SPIDER = ResourceLocation.withDefaultNamespace("spider");

    private static final GameProfile HUNTER =
            new GameProfile(java.util.UUID.fromString("4a7e0000-0000-4000-8000-000000000299"), "hunt_trophy_test");

    private HuntTrophyGameTest() {}

    @GameTest(template = "empty")
    public static void fiftiethKillDropsTheTrophy(GameTestHelper helper) {
        Arena.whenLoaded(helper, new BlockPos(-3, 0, -3), new BlockPos(5, 6, 5), () -> {
            // A FakePlayer, as in BowDrillGameTest: the mock player's connection rejects NeoForge's payloads. The kill
            // event skips fake players (Create's deployers), so this calls the kill rule the event calls.
            ServerPlayer player = FakePlayerFactory.get(helper.getLevel(), HUNTER);
            player.setData(HuntTrophies.KILLS, new HuntTally());
            for (int i = 1; i <= 50; i++) {
                Zombie z = helper.spawn(EntityType.ZOMBIE, new BlockPos(1, 2, 1));
                z.setNoAi(true);
                ItemEntity drop = HuntTrophies.recordKill(player, z);
                z.discard();
                if (i < 50 && drop != null) {
                    helper.fail("Kill " + i + " dropped a trophy; only the 50th should");
                    return;
                }
                if (i == 50) {
                    if (drop == null) {
                        helper.fail("The 50th zombie kill dropped no trophy");
                        return;
                    }
                    ItemStack t = drop.getItem();
                    if (!t.is(Items.ZOMBIE_HEAD) || !ZOMBIE.equals(t.get(HuntTrophies.TROPHY.get()))) {
                        helper.fail("The zombie trophy should be a zombie head marked minecraft:zombie, got " + t + " " + t.getComponents());
                        return;
                    }
                    if (!player.getUUID().equals(drop.getTarget())) {
                        helper.fail("The trophy should be the killer's to pick up");
                        return;
                    }
                }
            }
            if (player.getData(HuntTrophies.KILLS).count(ZOMBIE.toString()) != 50) {
                helper.fail("Expected 50 zombie kills on the tally, got " + player.getData(HuntTrophies.KILLS).counts());
                return;
            }
            List<ItemEntity> heads = helper.getLevel().getEntitiesOfClass(ItemEntity.class,
                    new AABB(helper.absolutePos(BlockPos.ZERO)).inflate(8), e -> e.getItem().is(Items.ZOMBIE_HEAD));
            if (heads.size() != 1) {
                helper.fail("Expected one zombie head on the ground, found " + heads.size());
                return;
            }
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void aSpeciesWithoutAHeadGetsItsBanner(GameTestHelper helper) {
        Arena.whenLoaded(helper, new BlockPos(-3, 0, -3), new BlockPos(5, 6, 5), () -> {
            Spider spider = helper.spawn(EntityType.SPIDER, new BlockPos(1, 2, 1));
            spider.setNoAi(true);
            ItemStack t = HuntTrophies.trophyFor(spider);
            // Without Just Mob Heads (as here) a spider has no head; with it, the spider's head is its trophy.
            if (!(t.getItem() instanceof BannerItem) || !SPIDER.equals(t.get(HuntTrophies.TROPHY.get()))) {
                helper.fail("Expected a hunt banner marked minecraft:spider, got " + t);
                return;
            }
            BannerPatternLayers layers = t.getOrDefault(DataComponents.BANNER_PATTERNS, BannerPatternLayers.EMPTY);
            if (layers.layers().size() != 1 || !layers.layers().get(0).pattern().is(HuntTrophies.PATTERN)) {
                helper.fail("The hunt banner should carry one hunt trophy charge, got " + layers);
                return;
            }
            if (layers.layers().get(0).color() == ((BannerItem) t.getItem()).getColor()) {
                helper.fail("The charge should not be the field's colour");
                return;
            }
            if (HuntTrophies.earnsTrophies(EntityType.WITHER) || HuntTrophies.earnsTrophies(EntityType.ENDER_DRAGON)
                    || HuntTrophies.earnsTrophies(EntityType.PLAYER) || !HuntTrophies.earnsTrophies(EntityType.SPIDER)) {
                helper.fail("Bosses and players earn no trophies; spiders do");
                return;
            }
            helper.succeed();
        });
    }
}
