package com.cybersicilian.exile_core.workshop;

import com.cybersicilian.exile.rules.CampRules;
import com.cybersicilian.exile.rules.IndoorClimate;
import com.cybersicilian.exile.rules.RoomClimate;
import com.cybersicilian.exile_core.house.RoomCards;
import com.cybersicilian.exile_core.world.RoomClimates;
import net.minecraft.world.item.Item;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Tell;
import com.cybersicilian.exile_core.work.Step;
import com.cybersicilian.exile_core.food.campfire.CampWeather;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * Twilight Forest's drying rack, read without naming its classes (#2676): what hangs on it, how far it has dried, and
 * how fast it dries now. The rate is the one {@code mixin/DryingRackWeatherMixin} adds to the rack's own tick
 * ({@link #rate}: sun, wind, smoke from a fire below, rain, the room's air, {@link CampRules#dryingRate}), so a time left
 * here is the rack's own clock. The rack's item handler (Twilight Forest registers one on every side) hangs and takes
 * a hide exactly as a hand does: one item, and nothing comes off while it dries. Its dry time is read from its saved
 * tag ({@code dry_time}, {@code total_dry_time}). A rack's look-at shows the dial, the time left and the rate
 * ({@link #tell}). Server side.
 */
public final class DryingRacks {
    /** Stored on the rack, never on the product. */
    public static final String FINISHING = "exile_leather_finish";

    /** Every drying rack, the textile room's {@value TextileRoom#RACK} kind. */
    public static final TagKey<Block> RACKS = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "workshop/" + TextileRoom.DOMAIN + "/" + TextileRoom.RACK));
    /** The look-at slip's line for the drying rate; read by everyone (no row in look_at.json). */
    public static final String RATE_LINE = "exile_core:slip_dry_rate";
    /** How far below a rack a lit fire still smokes it, in blocks. */
    public static final int FIRE_DEPTH = 3;
    /** A rack's time when its recipe can't be read: Twilight Forest's own default, five minutes. */
    static final int DEFAULT_TICKS = 6000;
    private static final ResourceLocation DRYING = ResourceLocation.fromNamespaceAndPath("twilightforest", "drying");
    private static final ResourceLocation RACK_ITEM = ResourceLocation.fromNamespaceAndPath("twilightforest", "oak_drying_rack");
    /** Recipe times read from the recipes' own codec, kept weakly per recipe (a reload makes new ones). */
    private static final Map<Recipe<?>, Integer> TIMES = Collections.synchronizedMap(new WeakHashMap<>());

    private static final TagKey<Item> TIMBER = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "dry_room_goods"));
    private static final TagKey<Item> EXCLUDED = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "uncurable_timber"));

    private DryingRacks() {}

    public static boolean curing(ItemStack stack) { return stack.is(TIMBER) && !stack.is(EXCLUDED); }

    /** A rack as it stands: what hangs, its dry time of the whole, whether it is waterlogged, and its rate now. */
    public record Rack(BlockPos at, IItemHandler slot, ItemStack hung, int dried, int total, boolean wet, double rate,
                       boolean ready, CampRules.Weather weather) {
        @Nullable public String pause() { return wet ? "wet" : rate != 0 ? null : curing(hung) ? "dry_room" : "dry_air"; }

        public boolean empty() { return hung.isEmpty(); }

        /** Ticks to go at the rate now, the rack's own clock. */
        public int ticksLeft() {
            if (hung.isEmpty() || total <= 0) return 0;
            return (int) Math.ceil(Math.max(0, total - dried) / Math.max(CampRules.MIN_RATE, rate));
        }

        public double share() { return total <= 0 ? 0 : Math.min(1, dried / (double) total); }
    }

    /**
     * How fast the rack at {@code pos} dries now, as a multiple of the recipe's time (1.0: as written). The weather
     * mixin adds exactly this to the rack's tick, so the board's figure and the rack's clock are one rule.
     */
    public static double rate(Level level, BlockPos pos, ItemStack stack) {
        return conditions(level, pos, stack, false).rate();
    }

    private record Conditions(CampRules.Weather weather, double rate) {}

    /** The actual rack and its dial must agree, including immediately after the player opens the roof. */
    private static Conditions conditions(Level level, BlockPos pos, ItemStack stack, boolean ready) {
        if (curing(stack) && level instanceof ServerLevel server) {
            var room = RoomCards.enclosedAt(server, pos);
            var air = RoomClimate.read(room == null ? RoomClimate.Effects.NONE : room.climate(),
                    RoomClimates.outdoor(level, pos), RoomClimates.sunNow(level, pos));
            var weather = CampWeather.at(level, pos, FIRE_DEPTH, air);
            return new Conditions(weather, IndoorClimate.cureRate(weather, room != null));
        }
        var weather = CampWeather.at(level, pos, FIRE_DEPTH);
        return new Conditions(weather, CampRules.dryingRate(weather, stack.is(Items.LEATHER) && !ready));
    }

    /** The rate as the board and the slip write it: "×1.5". */
    public static String rateFigure(double rate) {
        return "×" + String.format(Locale.ROOT, "%.1f", rate);
    }

    /** The rack at {@code pos}, or null when none stands there (or Twilight Forest is absent). */
    @Nullable
    public static Rack read(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!state.is(RACKS)) return null;
        IItemHandler slot = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, null);
        BlockEntity be = level.getBlockEntity(pos);
        if (slot == null || be == null || slot.getSlots() < 1) return null;
        CompoundTag tag = be.saveWithoutMetadata(level.registryAccess());
        boolean wet = state.hasProperty(BlockStateProperties.WATERLOGGED) && state.getValue(BlockStateProperties.WATERLOGGED);
        ItemStack hung = slot.getStackInSlot(0);
        boolean ready = hung.is(Items.LEATHER) && !tag.getBoolean(FINISHING);
        Conditions air = conditions(level, pos, hung, ready);
        return new Rack(pos.immutable(), slot, hung, tag.getInt("dry_time"), tag.getInt("total_dry_time"), wet,
                air.rate(), ready, air.weather());
    }

    /** Whether what hangs on {@code r} is dry: a finished hide or a product with no further recipe. */
    public static boolean done(ServerLevel level, Rack r) {
        return r.ready() || (!r.empty() && recipeFor(level, r.hung()).isEmpty());
    }

    /** Every drying recipe (none without Twilight Forest). */
    public static List<RecipeHolder<?>> recipes(Level level) {
        RecipeType<?> type = BuiltInRegistries.RECIPE_TYPE.get(DRYING);
        if (type == null) return List.of();
        return level.getRecipeManager().getRecipes().stream().filter(r -> r.value().getType() == type).toList();
    }

    /** The drying recipe that takes {@code stack}, if one does. */
    public static Optional<RecipeHolder<?>> recipeFor(Level level, ItemStack stack) {
        if (stack.isEmpty()) return Optional.empty();
        return recipes(level).stream().filter(r -> !r.value().getIngredients().isEmpty() && r.value().getIngredients().get(0).test(stack)).findFirst();
    }

    /** A drying recipe's time as written ({@code filter_time} in its own codec), before the rate. */
    public static int ticks(Level level, Recipe<?> recipe) {
        return TIMES.computeIfAbsent(recipe, r -> Recipe.CODEC.encodeStart(level.registryAccess().createSerializationContext(NbtOps.INSTANCE), r)
                .result().filter(t -> t instanceof CompoundTag c && c.contains("filter_time"))
                .map(t -> ((CompoundTag) t).getInt("filter_time")).orElse(DEFAULT_TICKS));
    }

    /** A rack as an icon (Twilight Forest's oak rack; a fence without it). */
    public static ItemStack icon() {
        ItemStack s = new ItemStack(BuiltInRegistries.ITEM.get(RACK_ITEM));
        return s.isEmpty() ? new ItemStack(Items.OAK_FENCE) : s;
    }

    /**
     * The rack's look-at: the dial fills as it dries and holds what hangs; the sneak-look slip gives the time left
     * at the rate now and the rate itself ("×1.5"). Nothing hung, nothing told.
     */
    @Nullable
    public static Tell tell(ServerLevel level, BlockPos pos) {
        Rack r = read(level, pos);
        if (r == null || r.empty()) return null;
        boolean dry = done(level, r);
        Step next = dry ? new Step.Take(r.hung()) : r.pause() != null
                ? new Step.Blocked(List.of(pos)) : new Step.Wait(r.ticksLeft());
        Tell.Reading reading = Tell.Reading.of(Tell.Dial.of(Cue.Gauge.PROGRESS, dry ? 1 : r.share(), r.hung()), next);
        if (dry) return reading;
        Tell.Figure air = CampWeather.airFigure(r.weather());
        if (r.pause() != null) {
            return reading.with(new Tell.Figure(RATE_LINE, new ItemStack(r.wet() ? Items.BUCKET : com.cybersicilian.exile_core.food.campfire.CampfireRegistry.SALT_PAN_ITEM.get()),
                    net.minecraft.network.chat.Component.translatable("exile_core.hub.why." + r.pause())), air);
        }
        return reading.with(Tell.Figure.of(Tell.Figure.TIME, Items.CLOCK, Tell.Figure.time(r.ticksLeft())),
                Tell.Figure.of(RATE_LINE, Items.SUNFLOWER, rateFigure(r.rate())), air);
    }
}
