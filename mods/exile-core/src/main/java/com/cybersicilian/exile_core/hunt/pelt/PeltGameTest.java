package com.cybersicilian.exile_core.hunt.pelt;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.XpCurve;
import com.cybersicilian.exile.rules.hunt.PeltRules;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.gametest.Arena;
import com.cybersicilian.exile_core.hunt.HuntTrophies;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Pelts (#1236): a pelted kill gives a pelt naming its species; the pelt tans (a raw hide, so the barked hide recipe
 * takes it) and, salted and dried, becomes that species' rug, a trophy that exhibits but does not ward. The pelted
 * species are other mods' (Alex's Mobs and kin); without one loaded, the kill falls back to a cow's pelt by hand.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class PeltGameTest {
    private static final TagKey<Item> RAW_HIDES = TagKey.create(Registries.ITEM, Pelts.id("raw_hides"));
    private static final TagKey<Item> BARK_STRIPS = TagKey.create(Registries.ITEM, Pelts.id("bark_strips"));
    private static final ResourceLocation DRYING = ResourceLocation.fromNamespaceAndPath("twilightforest", "drying");

    private PeltGameTest() {}

    /** The first loaded pelted species, if any mod that has one is loaded. */
    private static Optional<EntityType<?>> pelted() {
        return BuiltInRegistries.ENTITY_TYPE.getTag(Pelts.PELTED).flatMap(t -> t.stream().map(h -> (EntityType<?>) h.value()).findFirst());
    }

    @GameTest(template = "empty")
    public static void aPeltedKillGivesItsPelt(GameTestHelper helper) {
        Optional<EntityType<?>> type = pelted();
        if (type.isEmpty()) {
            ItemStack pelt = Pelts.peltOf(EntityType.COW);
            helper.assertTrue(pelt.getHoverName().getString().contains(EntityType.COW.getDescription().getString()),
                    "a cow's pelt should be named for the cow, got " + pelt.getHoverName().getString());
            helper.succeed();
            return;
        }
        Arena.whenLoaded(helper, new BlockPos(-3, 0, -3), new BlockPos(5, 6, 5), () -> {
            ServerPlayer hunter = MockPlayers.join(helper, "pelt_hunter");
            try {
                // Hunting 99: every pelted kill gives its pelt, so one kill decides.
                ExileXp.of(hunter).progress().addXp(Skill.HUNTING, XpCurve.xpForLevel(PeltRules.EVERY_KILL_LEVEL));
                Entity e = type.get().create(helper.getLevel());
                if (!(e instanceof LivingEntity victim)) {
                    helper.fail(type.get() + " is pelted but is not a living mob");
                    return;
                }
                victim.moveTo(helper.absoluteVec(new net.minecraft.world.phys.Vec3(1.5, 2, 1.5)));
                helper.getLevel().addFreshEntity(victim);
                // The Hunting yield passive may add a copy of the first drop at LOWEST. Count the guaranteed
            // species pelt before that roll, then check the items that actually reached the ground too.
            var base = new BeforeYield(victim);
            NeoForge.EVENT_BUS.register(base);
            try {
                helper.assertTrue(victim.hurt(hunter.damageSources().playerAttack(hunter), 100000f)
                        && victim.isDeadOrDying(), "the pelted animal survived");
            } finally {
                NeoForge.EVENT_BUS.unregister(base);
            }
            helper.assertTrue(base.count == 1, "expected exactly one guaranteed pelt, got " + base.count);
                ResourceLocation species = BuiltInRegistries.ENTITY_TYPE.getKey(type.get());
                List<ItemEntity> pelts = helper.getLevel().getEntitiesOfClass(ItemEntity.class,
                        new AABB(helper.absolutePos(BlockPos.ZERO)).inflate(8), d -> d.getItem().is(Pelts.PELT.get()));
                int total = pelts.stream().mapToInt(d -> d.getItem().getCount()).sum();
            helper.assertTrue(total >= 1 && total <= 2, species + " dropped " + total + " pelts after the yield roll");
            for (ItemEntity d : pelts) {
                helper.assertTrue(species.equals(d.getItem().get(Pelts.SPECIES.get())), "wrong pelt for " + species);
            }
                ItemStack pelt = pelts.get(0).getItem();
                helper.assertTrue(species.equals(pelt.get(Pelts.SPECIES.get())), "the pelt should carry " + species + ", got " + pelt.getComponents());
                helper.assertTrue(pelt.getHoverName().getString().contains(type.get().getDescription().getString()),
                        "the pelt should be named for its species, got " + pelt.getHoverName().getString());
                helper.succeed();
            } finally {
                MockPlayers.leave(hunter);
            }
        });
    }

    @GameTest(template = "empty")
    public static void aPeltTansAndDriesIntoARug(GameTestHelper helper) {
        EntityType<?> type = pelted().orElse(EntityType.COW);
        ResourceLocation species = BuiltInRegistries.ENTITY_TYPE.getKey(type);
        var level = helper.getLevel();
        ItemStack pelt = Pelts.peltOf(type);

        // Tans: a raw hide, so two bark strips make it a barked hide (which the rack dries into leather).
        helper.assertTrue(pelt.is(RAW_HIDES), "a pelt should be in #exile_core:raw_hides");
        Optional<Item> bark = BuiltInRegistries.ITEM.getTag(BARK_STRIPS).flatMap(t -> t.stream().map(h -> h.value()).findFirst());
        if (bark.isPresent()) {
            CraftingInput barking = CraftingInput.of(3, 1, List.of(pelt.copy(), new ItemStack(bark.get()), new ItemStack(bark.get())));
            ItemStack barked = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, barking, level)
                    .map(r -> r.value().assemble(barking, level.registryAccess())).orElse(ItemStack.EMPTY);
            helper.assertTrue(barked.is(BuiltInRegistries.ITEM.get(Pelts.id("barked_hide"))), "a pelt and two bark strips should make a barked hide, got " + barked);
        }

        // Salted: one pelt and one salt, the species kept.
        Optional<Item> salt = BuiltInRegistries.ITEM.getTag(SaltRecipe.SALT).flatMap(t -> t.stream().map(h -> h.value()).findFirst());
        ItemStack salted;
        if (salt.isPresent()) {
            salted = new SaltRecipe(CraftingBookCategory.MISC).assemble(CraftingInput.of(2, 1, List.of(pelt.copy(), new ItemStack(salt.get()))), level.registryAccess());
            helper.assertTrue(salted.has(Pelts.SALTED.get()) && species.equals(salted.get(Pelts.SPECIES.get())), "salting should keep the species, got " + salted.getComponents());
        } else {
            salted = pelt.copy();
            salted.set(Pelts.SALTED.get(), net.minecraft.util.Unit.INSTANCE);
        }

        // Dried: with Twilight Forest, its drying recipe takes the salted pelt (not a bare one) and gives a rug.
        ItemStack rug = new ItemStack(Pelts.RUG_ITEM.get());
        if (net.neoforged.fml.ModList.get().isLoaded("twilightforest")) {
            var recipe = level.getRecipeManager().getRecipes().stream()
                    .filter(r -> DRYING.equals(BuiltInRegistries.RECIPE_TYPE.getKey(r.value().getType())))
                    .filter(r -> r.value().getIngredients().stream().anyMatch(i -> i.test(salted))).findFirst();
            helper.assertTrue(recipe.isPresent(), "no drying recipe takes a salted pelt");
            helper.assertFalse(level.getRecipeManager().getRecipes().stream()
                    .filter(r -> DRYING.equals(BuiltInRegistries.RECIPE_TYPE.getKey(r.value().getType())))
                    .anyMatch(r -> r.value().getResultItem(level.registryAccess()).is(Pelts.RUG_ITEM.get())
                            && r.value().getIngredients().stream().anyMatch(i -> i.test(pelt))), "a bare pelt should not dry into a rug");
            @SuppressWarnings("unchecked")
            var drying = (net.minecraft.world.item.crafting.Recipe<SingleRecipeInput>) recipe.get().value();
            rug = drying.assemble(new SingleRecipeInput(salted), level.registryAccess());
        }
        rug = Pelts.dried(salted, rug);
        helper.assertTrue(rug.is(Pelts.RUG_ITEM.get()) && HuntTrophies.species(rug).filter(species::equals).isPresent(),
                "the dried rug should be a trophy of " + species + ", got " + rug.getComponents());

        // Laid: the block is the species' trophy (furniture table, museum), and does not ward.
        BlockPos at = new BlockPos(1, 2, 1);
        helper.setBlock(at.below(), net.minecraft.world.level.block.Blocks.STONE);
        BlockState state = Pelts.RUG.get().defaultBlockState().setValue(PeltRugBlock.PATTERN, Pelts.patternOf(species));
        helper.setBlock(at, state);
        BlockEntity be = helper.getBlockEntity(at);
        be.applyComponentsFromItemStack(rug);
        helper.assertTrue(HuntTrophies.mountedAt(level, helper.absolutePos(at)).filter(species::equals).isPresent(),
                "a laid rug should read as a trophy of " + species);
        helper.assertFalse(HuntTrophies.wards(level.getBlockState(helper.absolutePos(at))), "a rug should not ward");
        helper.succeed();
    }

    /** A per-kill observation. Do not change the drop list or the player's skill. */
    public static final class BeforeYield {
        private final LivingEntity target;
        private int count;

        BeforeYield(LivingEntity target) {
            this.target = target;
        }

        @SubscribeEvent(priority = EventPriority.LOW)
        public void inspect(LivingDropsEvent event) {
            if (event.getEntity() != target) return;
            count += event.getDrops().stream().map(ItemEntity::getItem).filter(s -> s.is(Pelts.PELT.get()))
                    .mapToInt(ItemStack::getCount).sum();
        }
    }
}
