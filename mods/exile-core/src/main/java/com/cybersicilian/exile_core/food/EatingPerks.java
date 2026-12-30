package com.cybersicilian.exile_core.food;

import com.cybersicilian.exile.rules.Cuisine;
import com.cybersicilian.exile.rules.Food;
import com.cybersicilian.exile.rules.Spoilage;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.data.FoodTable;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.house.RoomUses;
import com.cybersicilian.exile_core.skills.ExileSkills;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Eating's perks (#1821):
 * <ul>
 *   <li><b>Sniff</b> ({@code eating.sniff}): smell whether food has turned before you eat it (both a precise
 *       scent cue on raising spoiled/tainted food and exact shelf days in tooltips via {@code FightSync}).</li>
 *   <li><b>Leftovers</b> ({@code eating.leftovers}): stopping a dish halfway banks half its calories and puts the
 *       rest back in its bowl as a half portion.</li>
 *   <li><b>Spread</b> ({@code eating.spread}): sneak-use a dish onto a table to set out a 4-serving spread; anyone
 *       who eats from the table receives its table effects.</li>
 *   <li><b>Eating Contest</b> ({@code eating.eating_contest}): finish your dish before your opponent to win a daily meal.</li>
 * </ul>
 */
public final class EatingPerks {
    public static final String SNIFF = "eating.sniff", LEFTOVERS = "eating.leftovers",
            SPREAD = "eating.spread", EATING_CONTEST = "eating.eating_contest";
    public static final String LEFTOVER_KEY = "exile_leftover";
    static final int SPREAD_SERVINGS = 4;
    static final long SPREAD_LIFE_TICKS = 6000L;

    private record Spread(List<Cuisine.TableEffect> effects, double calories, int servings, long expiresAt) {}

    private static final Map<GlobalPos, Spread> SPREADS = new ConcurrentHashMap<>();

    private EatingPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST,EatingPerks::onStartEat);
        NeoForge.EVENT_BUS.addListener(EatingPerks::onStopEat);
        NeoForge.EVENT_BUS.addListener(EatingPerks::onHeld);
        NeoForge.EVENT_BUS.addListener(EatingPerks::bowl);
        EatingContest.init();
        NeoForge.EVENT_BUS.addListener(EatingPerks::onUseTable);
    }

    /** Whether {@code stack} is a saved half-portion from {@link #LEFTOVERS}. */
    public static boolean isLeftover(ItemStack stack) {
        return !stack.isEmpty() && stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(LEFTOVER_KEY);
    }

    /** Sniff: raising spoiled, rotten, or toxin-tainted food gives an immediate olfactory warning burst. */
    private static void onStartEat(LivingEntityUseItemEvent.Start e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        if (ExileSkills.has(p,LEFTOVERS)) p.getPersistentData().putInt("exile_meal_duration",e.getDuration());
        if (ExileSkills.has(p,SNIFF)) sniff(p,e.getItem());
    }

    private static void onHeld(net.neoforged.neoforge.event.entity.living.LivingEquipmentChangeEvent e) {
        if (e.getSlot().getType()!=net.minecraft.world.entity.EquipmentSlot.Type.HAND || e.getTo().isEmpty()
                || !(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p) || !ExileSkills.has(p,SNIFF)) return;
        sniff(p,e.getTo());
    }

    private static void sniff(ServerPlayer p, ItemStack stack) {
        Food food = FoodStacks.food(stack);
        if (food == null) return;
        FoodStamp stamp = stack.get(ExileFood.STAMP.get());
        Spoilage.Stage stage = stamp == null ? Spoilage.Stage.FRESH : stamp.stage(FoodStacks.today(p.level()));
        boolean turned = stage == Spoilage.Stage.SPOILING || stage == Spoilage.Stage.ROTTEN || stack.has(ExileFood.TOXINS.get());
        if (turned) {
            long now = p.level().getGameTime();
            if (now < p.getPersistentData().getLong("exile_next_sniff")) return;
            p.getPersistentData().putLong("exile_next_sniff",now+20);
            Cue.burst(p.serverLevel(), p.position().add(0, 1.5, 0), SoundEvents.SNIFFER_SNIFFING, 0.8F, 0.7F,
                    ParticleTypes.SNEEZE, 5);
        }
    }

    private static void bowl(LivingEntityUseItemEvent.Finish e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p) || p.hasInfiniteMaterials()
                || !e.getResultStack().is(Items.BOWL) || e.getResultStack().has(DataComponents.FOOD)
                || !ExileSkills.has(p,"eating.clean_plate") || FoodStacks.food(e.getItem())==null) return;
        var used = e.getResultStack().copy();
        CustomData.update(DataComponents.CUSTOM_DATA,used,t -> t.putString("exile_crumbs","meal"));
        used.set(DataComponents.ITEM_NAME,net.minecraft.network.chat.Component.literal("Used Bowl"));
        e.setResultStack(used);
    }

    /** Leftovers: stopping a dish partway through saves a half portion in its bowl and banks half the calories. */
    private static void onStopEat(LivingEntityUseItemEvent.Stop e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p) || !ExileSkills.has(p, LEFTOVERS)) return;
        ItemStack stack = e.getItem();
        Food food = FoodStacks.food(stack);
        if (food == null || !food.tier().isDish() || isLeftover(stack)) return;
        int duration = p.getPersistentData().getInt("exile_meal_duration");
        if (!Portions.halfway(duration,e.getDuration())) return;
        ItemStack half = Portions.save(p,stack);
        if (half.isEmpty()) return;
        ExileXp.of(p).calories().eat(food.firstHalfCalories());
        com.cybersicilian.exile_core.skills.RestPerks.ate(p);
        if (stack.isEmpty()) {
            p.setItemInHand(p.getUsedItemHand(), half);
        } else {
            p.getInventory().placeItemBackInInventory(half);
        }
        p.level().playSound(null, p.blockPosition(), SoundEvents.GENERIC_EAT, SoundSource.PLAYERS, 0.6F, 1.2F);
    }

    /** Spread: sneak-use a dish on a table to lay it out; right-click with empty hand to take a serving. */
    private static void onUseTable(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getHand() != InteractionHand.MAIN_HAND || !NicheActs.real(p)) return;
        BlockPos pos = e.getPos();
        ServerLevel level = p.serverLevel();
        GlobalPos key = GlobalPos.of(level.dimension(), pos.immutable());
        long now = level.getGameTime();

        if (p.isShiftKeyDown() && ExileSkills.has(p, SPREAD)) {
            BlockState state = level.getBlockState(pos);
            ItemStack held = p.getMainHandItem();
            if (!isTable(state) || held.isEmpty()) return;
            Food food = FoodStacks.food(held);
            if (food == null || !food.tier().isDish()) return;
            List<Cuisine.TableEffect> effects = extractEffects(held, food, now);
            if (effects.isEmpty()) return;
            SPREADS.put(key, new Spread(List.copyOf(effects), food.calories() * 0.5, SPREAD_SERVINGS, now + SPREAD_LIFE_TICKS));
            if (!p.getAbilities().instabuild) held.shrink(1);
            Cue.burst(level, pos.getCenter().add(0, 0.6, 0), SoundEvents.WOOD_PLACE, 0.8F, 1.1F, ParticleTypes.WAX_ON, 6);
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            return;
        }

        if (!p.isShiftKeyDown() && p.getMainHandItem().isEmpty()) {
            Spread spread = SPREADS.get(key);
            if (spread == null) return;
            if (now > spread.expiresAt() || spread.servings() <= 0) {
                SPREADS.remove(key);
                return;
            }
            ExileXp.of(p).calories().eat(spread.calories());
            com.cybersicilian.exile_core.skills.RestPerks.ate(p);
            FoodState state = p.getData(ExileFood.STATE);
            for (Cuisine.TableEffect effect : spread.effects()) {
                state.addTableEffect(RoomUses.dine(p, effect, now));
            }
            int left = spread.servings() - 1;
            if (left <= 0) SPREADS.remove(key);
            else SPREADS.put(key, new Spread(spread.effects(), spread.calories(), left, spread.expiresAt()));
            Cue.burst(level, pos.getCenter().add(0, 0.6, 0), SoundEvents.GENERIC_EAT, 0.7F, 1.0F,
                    ParticleTypes.HAPPY_VILLAGER, 4);
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
        }
    }

    /** Whether a spread is currently laid at {@code pos}. */
    public static boolean hasSpread(ServerLevel level, BlockPos pos) {
        Spread s = SPREADS.get(GlobalPos.of(level.dimension(), pos));
        return s != null && s.servings() > 0 && level.getGameTime() <= s.expiresAt();
    }

    private static boolean isTable(BlockState state) {
        if (state.is(ExileFood.COOKS_TABLE.get()) || state.is(BlockTags.SLABS) || state.is(BlockTags.PLANKS)) return true;
        String path = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        return path.contains("table") || path.contains("counter") || path.contains("bench");
    }

    private static List<Cuisine.TableEffect> extractEffects(ItemStack stack, Food food, long now) {
        List<Cuisine.TableEffect> out = new ArrayList<>(2);
        SignatureDish sig = stack.get(ExileFood.SIGNATURE.get());
        if (sig != null) {
            out.addAll(Cuisine.signatureEffects(sig.effects(), sig.minutes(), food.tier(), now));
            return out;
        }
        FoodTable.Entry row = FoodTable.INSTANCE.entry(stack.getItem());
        FoodStamp stamp = stack.get(ExileFood.STAMP.get());
        if (row != null && row.tableEffect() != null) {
            int cookLevel = stamp == null ? 0 : stamp.cookLevel();
            Cuisine.tableEffect(row.tableEffect(), food.tier(), cookLevel, now, ExileFood.CFG).ifPresent(out::add);
        }
        return out;
    }
}
