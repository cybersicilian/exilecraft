package com.cybersicilian.exile_core.food;

import com.cybersicilian.exile_core.ExileCore;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import java.util.HashSet;
import java.util.Set;
import java.util.function.BiFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.neoforged.neoforge.registries.RegisterEvent;

/**
 * Forage in season, the harvest half (#2390, docs/food-systems.md): a static wild patch (Farmer's Delight's and Farm &
 * Charm's {@code wild_*} and the like, which never grow, so Core's {@code Seasons.onWildGrow} has nothing to hold)
 * broken out of its local season gives its seed or plant, not its food. The patch's seasons are Serene Seasons' block
 * tags ({@code sereneseasons:<season>_crops}); the season where it stands comes from {@link #installSeasons}, set by
 * {@code compat.sereneseasons.Seasons} when Serene Seasons is loaded. Without it, or in season, the drops pass untouched.
 * <p>
 * Food against seed: an item is <b>food</b> when the pack's food table knows it ({@link FoodStacks#food}, which reads
 * the food component too) or it is in {@code c:foods}; it is <b>planting
 * stock</b> when it is in {@code c:seeds} or places a block (a {@link BlockItem}: seeds, carrots, onions, the patch
 * itself under shears). Out of season, food that is not planting stock goes; food that is also planting stock (a wild
 * carrot) is cut to one, enough to plant; everything else (seeds, straw, the patch) stays.
 */
@EventBusSubscriber(modid = ExileCore.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class WildHarvest extends LootModifier {
    static final MapCodec<WildHarvest> CODEC = RecordCodecBuilder.mapCodec(i -> codecStart(i).apply(i, WildHarvest::new));

    private static final TagKey<Block> SPRING = crops("spring"), SUMMER = crops("summer"), AUTUMN = crops("autumn"),
            WINTER = crops("winter"), YEAR_ROUND = crops("year_round");

    /** The season tag where a block stands; null until Serene Seasons' compat installs it. */
    private static BiFunction<Level, BlockPos, TagKey<Block>> seasonTag;

    WildHarvest(LootItemCondition[] conditions) { super(conditions); }

    /** Called by {@code compat.sereneseasons.Seasons.init()}: the local season's crop tag at a place. */
    public static void installSeasons(BiFunction<Level, BlockPos, TagKey<Block>> tagAt) { seasonTag = tagAt; }

    /**
     * Whether a plant may be sown where it stands now: true without Serene Seasons, for a plant in no season tag or a
     * year-round one, and in its own season; false out of season (a town's field lies fallow then, #2445).
     */
    public static boolean inSeason(Level level, BlockPos pos, BlockState state) {
        BiFunction<Level, BlockPos, TagKey<Block>> tagAt = seasonTag;
        if (tagAt == null || state.is(YEAR_ROUND) || !(state.is(SPRING) || state.is(SUMMER) || state.is(AUTUMN) || state.is(WINTER))) return true;
        return state.is(tagAt.apply(level, pos));
    }

    @SubscribeEvent
    static void register(RegisterEvent e) {
        e.register(NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS,
                ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "wild_in_season"), () -> CODEC);
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext context) {
        BlockState state = context.getParamOrNull(LootContextParams.BLOCK_STATE);
        Vec3 origin = context.getParamOrNull(LootContextParams.ORIGIN);
        BiFunction<Level, BlockPos, TagKey<Block>> tagAt = seasonTag;
        if (state == null || origin == null || tagAt == null || !seasonalPatch(state)) return loot;
        if (state.is(tagAt.apply(context.getLevel(), BlockPos.containing(origin)))) return loot;
        ObjectArrayList<ItemStack> kept = new ObjectArrayList<>(loot.size());
        Set<Item> stock = new HashSet<>();
        for (ItemStack stack : loot) {
            if (!food(stack)) kept.add(stack);
            else if (plantable(stack) && stock.add(stack.getItem())) kept.add(stack.copyWithCount(1));
        }
        return kept;
    }

    /** A seasonal plant that never grows: in a season tag, not year-round, and without random ticks (crops and bushes tick). */
    public static boolean seasonalPatch(BlockState state) {
        // An age crop such as a pineapple stops ticking when ripe. Its younger form still grows.
        // Only static forage needs a second season check at harvest.
        return !state.isRandomlyTicking() && !state.getBlock().defaultBlockState().isRandomlyTicking()
                && !state.is(YEAR_ROUND) && (state.is(SPRING) || state.is(SUMMER) || state.is(AUTUMN) || state.is(WINTER));
    }

    /** Food by the pack's food table (the same test grow-clean stamping uses), or in {@code c:foods}. */
    static boolean food(ItemStack stack) {
        return FoodStacks.food(stack) != null || stack.is(Tags.Items.FOODS);
    }

    static boolean plantable(ItemStack stack) {
        return stack.is(Tags.Items.SEEDS) || stack.getItem() instanceof BlockItem;
    }

    private static TagKey<Block> crops(String season) {
        return TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("sereneseasons", season + "_crops"));
    }

    @Override
    public MapCodec<? extends IGlobalLootModifier> codec() { return CODEC; }
}
