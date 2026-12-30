package com.cybersicilian.exile_core.food;

import com.cybersicilian.exile.rules.Cuisine;
import com.cybersicilian.exile.rules.Food;
import com.cybersicilian.exile.rules.Spoilage;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.data.FoodTable;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.skills.ExileSkills;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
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

    private static final Map<ServerLevel,Map<BlockPos,TableSpread>> SPREADS = new WeakHashMap<>();

    private EatingPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST,EatingPerks::onStartEat);
        NeoForge.EVENT_BUS.addListener(EatingPerks::onStopEat);
        NeoForge.EVENT_BUS.addListener(EatingPerks::onHeld);
        NeoForge.EVENT_BUS.addListener(EatingPerks::bowl);
        EatingContest.init();
        NeoForge.EVENT_BUS.addListener(EatingPerks::onUseTable);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST,EatingPerks::breakTable);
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

    /** One place setting per character. Both eating and packing spend the same serving. */
    private static void onUseTable(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getHand()!=InteractionHand.MAIN_HAND
                || !NicheActs.real(p) || p.isSpectator()) return;
        BlockPos pos=e.getPos();
        ServerLevel level=p.serverLevel();
        var block=level.getBlockState(pos);
        if (!isTable(block)) return;
        var held=p.getMainHandItem();
        boolean laying=p.isShiftKeyDown() && ExileSkills.has(p,SPREAD) && !held.isEmpty();
        if (!laying && (p.isShiftKeyDown() || !held.isEmpty() && !held.is(Items.BOWL))) return;
        var spread=at(level,pos);
        if (laying) {
            if (spread!=null && FoodStacks.food(held)!=null) {
                Cue.no(p,pos);
                e.setCancellationResult(InteractionResult.FAIL);
                e.setCanceled(true);
                return;
            }
            if (!p.mayBuild() || !level.mayInteract(p,pos)
                    || com.cybersicilian.exile_core.lockpick.Locks.keepsOut(level,pos,p)) return;
            var food=FoodStacks.food(held);
            if (!TableSpread.shareable(held,food,level) || extractEffects(held,food,0).isEmpty()) return;
            var tables=SPREADS.computeIfAbsent(level,k -> new java.util.HashMap<>());
            tables.values().removeIf(meal -> meal.expired(level.getGameTime()));
            tables.put(pos.immutable(),new TableSpread(p,held,block.getBlock(),level.getGameTime()+SPREAD_LIFE_TICKS));
            if (!p.hasInfiniteMaterials()) {
                var meal=held.getFoodProperties(p);
                ItemStack dish=meal==null ? held.getCraftingRemainingItem() : meal.usingConvertsTo().orElseGet(held::getCraftingRemainingItem);
                held.shrink(1);
                if (!dish.isEmpty()) p.getInventory().placeItemBackInInventory(dish.copy());
            }
            Cue.burst(level,pos.getCenter().add(0,.6,0),SoundEvents.WOOD_PLACE,.8F,1.1F,ParticleTypes.WAX_ON,6);
        } else {
            if (spread==null || !spread.take(p,held)) return;
            if (spread.expired(level.getGameTime())) SPREADS.get(level).remove(pos);
            Cue.burst(level,pos.getCenter().add(0,.6,0),SoundEvents.GENERIC_EAT,.7F,1F,ParticleTypes.HAPPY_VILLAGER,4);
        }
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
    }

    private static void breakTable(net.neoforged.neoforge.event.level.BlockEvent.BreakEvent e) {
        if (e.isCanceled() || !(e.getLevel() instanceof ServerLevel level)) return;
        var tables=SPREADS.get(level);
        if (tables!=null) tables.remove(e.getPos());
    }

    private static TableSpread at(ServerLevel level,BlockPos pos) {
        var tables=SPREADS.get(level);
        if (tables==null || !level.hasChunkAt(pos)) return null;
        var meal=tables.get(pos);
        if (meal==null) return null;
        if (!meal.expired(level.getGameTime()) && level.getBlockState(pos).is(meal.table())) return meal;
        tables.remove(pos);
        return null;
    }

    public static boolean hasSpread(ServerLevel level,BlockPos pos) { return at(level,pos)!=null; }

    private static boolean isTable(BlockState state) {
        if (state.is(ExileFood.COOKS_TABLE.get()) || state.is(BlockTags.SLABS) || state.is(BlockTags.PLANKS)) return true;
        String path = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        return path.contains("table") || path.contains("counter") || path.contains("bench");
    }

    static List<Cuisine.TableEffect> extractEffects(ItemStack stack, Food food, long now) {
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
