package com.cybersicilian.exile_core.alchemy;

import com.cybersicilian.exile.rules.alchemy.AlchemyBrew;
import com.cybersicilian.exile.rules.alchemy.AlchemyCauldron;
import com.cybersicilian.exile.rules.alchemy.AlchemyMemory;
import com.cybersicilian.exile.rules.alchemy.AlchemyRecipeCard;
import com.cybersicilian.exile.rules.alchemy.AlchemySkill;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.crafting.RoleMaterials;
import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * #1220: a brew is remembered when bottled and repeats from memory at a fresh pot of its base, with no card; a
 * bookmark repeats with an empty hand on its own base only; a remembered recipe writes out to a card for paper; the
 * memory survives a save (the attachment is copied on death).
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class RememberedBrewsGameTest {
    private RememberedBrewsGameTest() {}

    private static final BlockPos POT = new BlockPos(1, 2, 1);

    /** A real water-map recipe: one plain ingredient added {@code n} times, stirred out and heated. */
    record Found(AlchemyRecipeCard card, Item item, int n, List<AlchemyBrew.Effect> effects) {}

    static Found find() {
        AlchemyTables.MapEntry water = AlchemyTables.map("water");
        if (water == null) throw new IllegalStateException("no water map");
        for (AlchemyTables.Ingredient ing : AlchemyTables.ingredients()) {
            String first = ing.items().isEmpty() ? "#" : ing.items().get(0);
            if (first.startsWith("#")) continue;
            Item item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(first));
            if (item == Items.AIR) continue;
            for (int n = 1; n <= 3; n++) {
                AlchemyCauldron c = new AlchemyCauldron(water.map(), AlchemyEffects.CFG, AlchemySkill.Brewer.of(1));
                for (int i = 0; i < n; i++) c.add(ing.rules(), 1);
                for (int i = 0; i < 200 && c.stir() == AlchemyCauldron.StirOutcome.MOVED; i++) { }
                for (int i = 0; i < AlchemyEffects.CFG.heatPumps(); i++) c.heat();
                var brew = c.result();
                if (brew.isPresent() && !brew.get().sludge()) {
                    return new Found(AlchemyRecipeCard.of(c).orElseThrow(), item, n, brew.get().effects());
                }
            }
        }
        throw new IllegalStateException("no single-ingredient brew on the water map");
    }

    private static ServerPlayer brewer(GameTestHelper h, String name) {
        ServerPlayer p = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.nameUUIDFromBytes(name.getBytes()), name));
        p.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        p.getInventory().clearContent();
        // the hand is the last hotbar slot: makings added to the pack land in the first free slot, not in the hand
        // that use() empties
        p.getInventory().selected = 8;
        RememberedBrews.of(p).clear();
        BlockPos at = h.absolutePos(POT.east());
        p.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
        return p;
    }

    /** A lit campfire with a cauldron of {@code map} on it. */
    private static AlchemistCauldronBlockEntity pot(GameTestHelper h, ServerPlayer p, String map) {
        h.setBlock(POT.below(), Blocks.CAMPFIRE);
        h.setBlock(POT, AlchemyRegistry.CAULDRON.get());
        AlchemistCauldronBlockEntity be = (AlchemistCauldronBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(POT));
        if (be == null) throw new IllegalStateException("no cauldron entity");
        be.reset();
        be.fill(AlchemyTables.map(map), p);
        return be;
    }

    private static List<String> effects(AlchemistCauldronBlockEntity be) {
        return be.cauldron().result().map(b -> b.effects().stream().map(AlchemyBrew.Effect::id).toList()).orElse(List.of());
    }

    @GameTest(template = "empty")
    public static void aBottledBrewRepeatsFromMemoryWithoutACard(GameTestHelper h) {
        Found f = find();
        ServerPlayer p = brewer(h, "exile_memo_repeat");
        AlchemistCauldronBlockEntity be = pot(h, p, "water");
        AlchemyTables.Ingredient ing = AlchemyTables.ingredientFor(new ItemStack(f.item()));
        for (int i = 0; i < f.n(); i++) be.addIngredient(p, ing, 1);
        for (int i = 0; i < 200 && be.stir(p) == null; i++) { }
        for (int i = 0; i < AlchemyEffects.CFG.heatPumps(); i++) be.heat(p);
        List<String> made = effects(be);
        h.assertFalse(made.isEmpty(), "the steered brew brewed");
        h.assertFalse(be.bottle(p).isEmpty(), "the first vial bottles");
        String key = AlchemyMemory.key("water", made);
        h.assertTrue(RememberedBrews.of(p).get(key).isPresent(), "bottling remembered " + key);

        be.reset();
        be.fill(AlchemyTables.map("water"), p);
        p.getInventory().add(new ItemStack(f.item(), f.n()));
        h.assertTrue(RememberedBrews.act(p, RememberedBrews.Act.REPEAT, key), "the Ledger repeats it at the pot");
        h.assertTrue(effects(be).equals(made), "the same brew again: " + effects(be) + " vs " + made);
        h.assertTrue(p.getInventory().countItem(f.item()) == 0, "its makings came from the pack");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void aBookmarkRepeatsWithAnEmptyHandOnItsBaseOnly(GameTestHelper h) {
        Found f = find();
        ServerPlayer p = brewer(h, "exile_memo_bookmark");
        AlchemyMemory m = RememberedBrews.of(p);
        m.remember(f.card(), 1);
        String key = AlchemyMemory.key("water", f.card().effectIds());
        h.assertTrue(RememberedBrews.act(p, RememberedBrews.Act.BOOKMARK, key), "the ribbon goes in");
        h.assertTrue(m.bookmarks("water").size() == 1 && m.bookmarks("oil").isEmpty(), "the bookmark is the water base's only");

        AlchemistCauldronBlockEntity oil = pot(h, p, "oil");
        p.getInventory().add(new ItemStack(f.item(), f.n()));
        use(h, p);
        h.assertTrue(oil.fresh(), "a water bookmark does nothing on an oil pot");

        AlchemistCauldronBlockEntity water = pot(h, p, "water");
        use(h, p);
        h.assertTrue(effects(water).equals(f.card().effectIds()), "one empty-hand use brews the bookmark: " + effects(water));
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void aRememberedRecipeWritesToACardForPaper(GameTestHelper h) {
        Found f = find();
        ServerPlayer p = brewer(h, "exile_memo_card");
        RememberedBrews.of(p).remember(f.card(), 1);
        String key = AlchemyMemory.key("water", f.card().effectIds());
        h.assertFalse(RememberedBrews.act(p, RememberedBrews.Act.CARD, key), "no paper, no card");
        p.getInventory().add(new ItemStack(Items.PAPER));
        h.assertTrue(RememberedBrews.act(p, RememberedBrews.Act.CARD, key), "a card is written");
        h.assertTrue(p.getInventory().countItem(Items.PAPER) == 0, "the paper is used");
        var note = new ItemStack(Items.PAPER);
        note.set(DataComponents.CUSTOM_NAME, Component.literal("Return address"));
        p.getInventory().add(note);
        h.assertFalse(RememberedBrews.act(p, RememberedBrews.Act.CARD, key), "a written sheet is not blank");
        p.getInventory().add(new ItemStack(RoleMaterials.PARCHMENT.get(), 2));
        h.assertTrue(RememberedBrews.act(p, RememberedBrews.Act.CARD, key), "write on parchment");
        h.assertTrue(p.getInventory().countItem(RoleMaterials.PARCHMENT.get()) == 1
                && p.getInventory().countItem(Items.PAPER) == 1, "use exactly one blank sheet and keep the note");
        ItemStack card = p.getInventory().items.stream().filter(s -> s.is(AlchemyRegistry.RECIPE_CARD.get())).findFirst().orElse(ItemStack.EMPTY);
        h.assertTrue(!card.isEmpty() && RecipeCardItem.read(card.get(AlchemyRegistry.CARD.get())).equals(f.card()),
                "the card holds the remembered recipe");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void memorySurvivesASave(GameTestHelper h) {
        Found f = find();
        ServerPlayer p = brewer(h, "exile_memo_save");
        RememberedBrews.of(p).remember(f.card(), 0.75);
        RememberedBrews.of(p).bookmark(AlchemyMemory.key("water", f.card().effectIds()), true);
        var provider = h.getLevel().registryAccess();
        AlchemyData copy = new AlchemyData();
        copy.deserializeNBT(provider, AlchemyEffects.data(p).serializeNBT(provider));
        h.assertTrue(copy.memory().all().equals(RememberedBrews.of(p).all()), "the remembered brews and their ribbons are saved");
        h.succeed();
    }

    private static void use(GameTestHelper h, ServerPlayer p) {
        BlockPos at = h.absolutePos(POT);
        p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        h.getLevel().getBlockState(at).useWithoutItem(h.getLevel(), p, new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false));
    }
}
