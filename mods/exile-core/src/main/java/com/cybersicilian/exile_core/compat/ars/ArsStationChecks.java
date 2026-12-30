package com.cybersicilian.exile_core.compat.ars;

import com.cybersicilian.exile_core.compat.resonance.ResonancePool;
import com.hollingsworth.arsnouveau.api.registry.RitualRegistry;
import com.hollingsworth.arsnouveau.api.source.AbstractSourceMachine;
import com.hollingsworth.arsnouveau.common.block.ScribesBlock;
import com.hollingsworth.arsnouveau.common.block.ThreePartBlock;
import com.hollingsworth.arsnouveau.common.block.tile.ArcanePedestalTile;
import com.hollingsworth.arsnouveau.common.block.tile.EnchantingApparatusTile;
import com.hollingsworth.arsnouveau.common.block.tile.RitualBrazierTile;
import com.hollingsworth.arsnouveau.common.block.tile.ScribesTile;
import com.hollingsworth.arsnouveau.common.crafting.recipes.EnchantingApparatusRecipe;
import com.hollingsworth.arsnouveau.common.crafting.recipes.GlyphRecipe;
import com.hollingsworth.arsnouveau.setup.registry.RecipeRegistry;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.Block;

/** Ars Nouveau bodies of {@code StationXpGameTest} (#1030); only loaded when Ars is. */
public final class ArsStationChecks {
    private static final BlockPos AT = new BlockPos(2, 2, 2), JAR = new BlockPos(3, 2, 3);
    private static final List<BlockPos> RING = List.of(new BlockPos(0, 2, 2), new BlockPos(4, 2, 2), new BlockPos(2, 2, 0),
            new BlockPos(2, 2, 4), new BlockPos(0, 2, 0), new BlockPos(4, 2, 0), new BlockPos(0, 2, 4), new BlockPos(4, 2, 4));

    private ArsStationChecks() {}

    private static Block block(String path) { return BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("ars_nouveau", path)); }

    private static ItemStack first(Ingredient in) { return in.getItems()[0].copy(); }

    /** A plain apparatus recipe (no enchantment or reactive variant) that fits the ring. */
    private static EnchantingApparatusRecipe plainRecipe(GameTestHelper helper) {
        return helper.getLevel().getRecipeManager().getAllRecipesFor(RecipeRegistry.APPARATUS_TYPE.get()).stream()
                .map(RecipeHolder::value)
                .filter(r -> r.getClass() == EnchantingApparatusRecipe.class && !r.pedestalItems().isEmpty() && r.pedestalItems().size() <= RING.size())
                .findFirst().orElseThrow(() -> new GameTestAssertException("No plain apparatus recipe"));
    }

    /** The apparatus, its recipe's items on a ring of pedestals, and a full Source jar. */
    public static void placeApparatus(GameTestHelper helper) {
        helper.setBlock(AT, block("enchanting_apparatus"));
        helper.setBlock(JAR, block("source_jar"));
        if (helper.getBlockEntity(JAR) instanceof AbstractSourceMachine jar) jar.setSource(jar.getMaxSource());
        List<Ingredient> items = plainRecipe(helper).pedestalItems();
        for (int i = 0; i < items.size(); i++) {
            helper.setBlock(RING.get(i), block("arcane_pedestal"));
            if (helper.getBlockEntity(RING.get(i)) instanceof ArcanePedestalTile pedestal) pedestal.setStack(first(items.get(i)));
        }
    }

    public static void craft(GameTestHelper helper, ServerPlayer p) {
        if (!(helper.getBlockEntity(AT) instanceof EnchantingApparatusTile apparatus)) throw new GameTestAssertException("No apparatus");
        ItemStack reagent = first(plainRecipe(helper).reagent());
        if (!apparatus.attemptCraft(reagent, p)) throw new GameTestAssertException("The apparatus refused " + reagent);
    }

    static ScribesTile scribesTable(GameTestHelper helper) {
        if (helper.getBlockEntity(AT) instanceof ScribesTile table) return table;
        throw new GameTestAssertException("No scribe's table");
    }

    public static void placeScribes(GameTestHelper helper) {
        helper.setBlock(AT, block("scribes_table").defaultBlockState().setValue(ScribesBlock.PART, ThreePartBlock.HEAD));
    }

    /**
     * A survival player sets the first glyph, at the pack's cost of no experience (exile-progression sets every glyph's
     * {@code exp} to 0: the pack has no vanilla XP), so the table takes its experience and the set goes through.
     */
    public static void scribe(GameTestHelper helper, ServerPlayer p) {
        ScribesTile table = scribesTable(helper);
        RecipeHolder<GlyphRecipe> glyph = helper.getLevel().getRecipeManager().getAllRecipesFor(RecipeRegistry.GLYPH_TYPE.get()).getFirst();
        GlyphRecipe free = new GlyphRecipe(glyph.value().output, glyph.value().inputs, 0);
        // The glyph's price is paid in Resonance (#2499), whose bar is Iron's mana; the magic run has no Iron's, so the
        // scribe holds the price in a purse of the test's own for the set, and the pool is put back (#2922).
        ResonancePool.Body before = ResonancePool.installed();
        ResonancePool.install(new Purse(p.getUUID(), before, GlyphPrices.price(free)));
        try {
            table.setRecipe(new RecipeHolder<>(glyph.id(), free), p);
        } finally {
            ResonancePool.install(before);
        }
    }

    /** One player's Resonance held here (the rest go to the pool it stands in for). */
    private static final class Purse implements ResonancePool.Body {
        private final UUID who;
        private final ResonancePool.Body others;
        private float r;

        Purse(UUID who, ResonancePool.Body others, float r) {
            this.who = who;
            this.others = others;
            this.r = r;
        }

        @Override public float amount(Player player) { return mine(player) ? r : others.amount(player); }

        @Override public float capacity(Player player) { return mine(player) ? Math.max(r, 1f) : others.capacity(player); }

        @Override public void set(Player player, float amount) {
            if (mine(player)) r = amount; else others.set(player, amount);
        }

        private boolean mine(Player player) { return player.getUUID().equals(who); }
    }

    public static void placeBrazier(GameTestHelper helper) { helper.setBlock(AT, block("ritual_brazier")); }

    /** The sunrise ritual, lit by the player. */
    public static void ritual(GameTestHelper helper, ServerPlayer p) {
        if (!(helper.getBlockEntity(AT) instanceof RitualBrazierTile brazier)) throw new GameTestAssertException("No ritual brazier");
        ResourceLocation id = RitualRegistry.getRitualMap().keySet().stream().filter(k -> k.getPath().contains("sunrise"))
                .findFirst().orElseThrow(() -> new GameTestAssertException("No sunrise ritual"));
        brazier.setRitual(id);
        brazier.startRitual(p);
    }
}
