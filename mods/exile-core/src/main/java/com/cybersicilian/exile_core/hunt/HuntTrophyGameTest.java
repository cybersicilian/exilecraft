package com.cybersicilian.exile_core.hunt;

import com.cybersicilian.exile_core.gametest.Arena;
import com.cybersicilian.exile.rules.hunt.HuntTally;
import com.cybersicilian.exile_core.ExileCore;
import com.mojang.authlib.GameProfile;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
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
import net.minecraft.world.item.crafting.BannerDuplicateRecipe;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.WallBannerBlock;
import net.minecraft.world.level.block.entity.BannerBlockEntity;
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

    private static ItemStack scored(GameTestHelper helper) {
        var stack = HuntBanners.banner(helper.getLevel().registryAccess(), EntityType.SPIDER);
        stack.set(HuntTrophies.TROPHY.get(), SPIDER);
        stack.set(HuntTrophies.TROPHY_SCORE.get(), 42);
        return stack;
    }

    @GameTest(template = "empty")
    public static void copyOnlyTheDesign(GameTestHelper helper) {
        var original = scored(helper);
        var blank = new ItemStack(original.getItem());
        var input = CraftingInput.of(2, 1, List.of(original, blank));
        var recipe = new BannerDuplicateRecipe(CraftingBookCategory.MISC);
        helper.assertTrue(recipe.matches(input, helper.getLevel()), "Hunt pattern cannot be copied");
        var replica = recipe.assemble(input, helper.getLevel().registryAccess());
        var kept = recipe.getRemainingItems(input).getFirst();
        helper.assertTrue(ItemStack.matches(kept, original) && HuntTrophies.score(kept) == 42,
                "The original lost its score");
        helper.assertTrue(!replica.isEmpty() && replica.get(DataComponents.BANNER_PATTERNS)
                .equals(original.get(DataComponents.BANNER_PATTERNS)) && HuntTrophies.species(replica).isEmpty()
                && HuntTrophies.score(replica) == 0 && !replica.has(DataComponents.ITEM_NAME), "Copied a hunt deed");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void bedspreadSpendsOneBanner(GameTestHelper helper) {
        if (!net.neoforged.fml.ModList.get().isLoaded("bedspreads")) {
            helper.succeed();
            return;
        }
        var level = helper.getLevel();
        var banner = scored(helper);
        var bed = new ItemStack(Items.RED_BED);
        var pile = banner.copyWithCount(3);
        var add = CraftingInput.of(2, 1, List.of(bed, pile));
        var recipes = level.getRecipeManager();
        var spread = recipes.getRecipeFor(RecipeType.CRAFTING, add, level).orElseThrow().value()
                .assemble(add, level.registryAccess());
        helper.assertTrue(pile.getCount() == 3 && BuiltInRegistries.ITEM.getKey(spread.getItem()).toString()
                .equals("bedspreads:decorated_bed"), "Expected a decorated bed without mutating the inputs");
        var nested = CraftingInput.of(2, 1, List.of(spread, banner));
        helper.assertTrue(recipes.getRecipeFor(RecipeType.CRAFTING, nested, level).isEmpty(),
                "A second banner buried the first one");
        var remove = CraftingInput.of(1, 1, List.of(spread));
        var recipe = recipes.getRecipeFor(RecipeType.CRAFTING, remove, level).orElseThrow().value();
        helper.assertTrue(ItemStack.matches(banner, recipe.assemble(remove, level.registryAccess()))
                && ItemStack.matches(bed, recipe.getRemainingItems(remove).getFirst()), "Bedspread return changed");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void twoPartDisplaysCountOnce(GameTestHelper helper) {
        var level = helper.getLevel();
        var grid = new com.cybersicilian.exile_core.world.LevelBlockGrid(level);
        var lower = helper.absolutePos(new BlockPos(1, 1, 1));
        for (String id : List.of("bedspreads:decorated_bed", "mannequins:mannequin", "mannequins:statue")) {
            var block = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(id)).orElse(null);
            if (block == null) continue;
            var state = block.defaultBlockState();
            var bedPart = net.minecraft.world.level.block.state.properties.BlockStateProperties.BED_PART;
            var half = net.minecraft.world.level.block.state.properties.BlockStateProperties.DOUBLE_BLOCK_HALF;
            boolean bed = id.startsWith("bedspreads:");
            var other = bed ? lower.relative(state.getValue(net.minecraft.world.level.block.BedBlock.FACING).getOpposite())
                    : lower.above();
            var head = bed ? state.setValue(bedPart, net.minecraft.world.level.block.state.properties.BedPart.HEAD)
                    : state.setValue(half, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER);
            var tail = bed ? state.setValue(bedPart, net.minecraft.world.level.block.state.properties.BedPart.FOOT)
                    : state.setValue(half, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER);
            level.setBlock(lower, head, 18);
            level.setBlock(other, tail, 18);
            var role = grid.furniture(lower.getX(), lower.getY(), lower.getZ());
            helper.assertTrue(role != null && role.category().equals(bed ? "bed" : "armor_stand")
                    && grid.furniture(other.getX(), other.getY(), other.getZ()) == null, "Wrong room score for " + id);
            level.setBlock(other, Blocks.AIR.defaultBlockState(), 18);
            level.setBlock(lower, Blocks.AIR.defaultBlockState(), 18);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void flagLeavesLooseItemsAlone(GameTestHelper helper) {
        var level = helper.getLevel();
        var pole = helper.absolutePos(new BlockPos(1, 1, 1));
        var at = pole.south();
        var state = Blocks.WHITE_WALL_BANNER.defaultBlockState()
                .setValue(WallBannerBlock.FACING, net.minecraft.core.Direction.SOUTH);
        var tag = net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.BLOCK,
                ResourceLocation.parse("bannerflags:wall_banners"));
        if (!state.is(tag)) {
            helper.succeed();
            return;
        }
        level.setBlockAndUpdate(pole, Blocks.OAK_FENCE.defaultBlockState());
        level.setBlockAndUpdate(at, state);
        var source = (BannerBlockEntity) level.getBlockEntity(at);
        source.applyComponentsFromItemStack(scored(helper));
        var expected = source.getItem();
        var neighbour = new ItemEntity(level, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5,
                new ItemStack(Items.DIAMOND, 3));
        level.addFreshEntity(neighbour);
        helper.assertTrue(FlyingBanners.fly(level, source) && !FlyingBanners.fly(level, source), "Flag conversion count");
        var faces = level.getEntitiesOfClass(net.minecraft.world.entity.Display.ItemDisplay.class, new AABB(pole));
        helper.assertTrue(faces.size() == 2 && faces.stream().filter(f -> f.getTags().contains("BF_Flag1")).count() == 1
                && faces.stream().allMatch(f -> ItemStack.matches(expected, f.getSlot(0).get()))
                && HuntTrophies.score(expected) == 42 && neighbour.isAlive() && neighbour.getItem().getCount() == 3,
                "Flag altered the trophy or took a nearby drop");
        faces.forEach(net.minecraft.world.entity.Entity::discard);
        neighbour.discard();
        helper.succeed();
    }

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
            ItemStack trophy = HuntTrophies.trophyFor(spider);
            helper.assertTrue(SPIDER.equals(trophy.get(HuntTrophies.TROPHY.get())), "lost spider species on " + trophy);
            // Just Mob Heads can supply a spider head. Exercise the banner artwork in either pack.
            ItemStack t = trophy;
            if (trophy.is(net.minecraft.world.item.Items.PLAYER_HEAD)) {
                helper.assertTrue(trophy.has(DataComponents.PROFILE), "the spider head has no skin");
                t = HuntBanners.banner(helper.getLevel().registryAccess(), spider.getType());
            }
            helper.assertTrue(t.getItem() instanceof BannerItem, "expected a spider banner, got " + t);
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
