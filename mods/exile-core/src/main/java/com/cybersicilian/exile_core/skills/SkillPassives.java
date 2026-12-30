package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.data.SkillXpTable;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.BabyEntitySpawnEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent;
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;

/**
 * The flat skill bonuses that act on vanilla actions with a system's own rules (Skills and perks tab, Flat bonuses),
 * beside {@link SkillEffects}' damage. A fractional bonus is a chance (0.2 is a 20% chance), so nothing fractional is
 * ever made. Fake players (deployers, machines) earn nothing here.
 * <ul>
 *   <li>{@code farming.replant}: a ripe crop may set itself again for one of its seeds.</li>
 *   <li>{@code tailoring.dye}: a loom pattern may leave its dye ({@code mixin/LoomResultMixin}, #1266).</li>
 *   <li>{@code husbandry.breeding}: a breeding may bring twins.</li>
 *   <li>{@code archery.draw_speed}: bows and crossbows draw faster.</li>
 *   <li>{@code sentinel.block}: a shield block wears the shield less.</li>
 *   <li>{@code trade.prices}: a villager's prices drop while you trade (vanilla clears it when trading stops).</li>
 * </ul>
 * The yields (one more log, ore, crop, shard, beast's drop) are data-read passives now ({@code skills/passive/},
 * docs/progression/passives.md).
 * </ul>
 * {@link #spareOne} is the "less material" verb the crafting stations call (Cook's Table, crafting stump); an
 * Engineering station's is {@code engineering.spare_parts} (#1266).
 */
public final class SkillPassives {
    /** Which saving stat each station skill's "less material" bonus reads. */
    private static final Map<Skill, String> MATERIAL = Map.of(
            Skill.CONSTRUCTION, "construction.material",
            Skill.TAILORING, "tailoring.thread",
            Skill.COOKING, "cooking.waste",
            Skill.ENGINEERING, "engineering.spare_parts");   // #1266: the engineering bench and grand assembly table
    /** How near a villager trading with the player stands (vanilla's trade reach is 8 blocks). */
    private static final double TRADE_REACH = 8;

    /** True with the chance the player's bonus gives, e.g. 0.2 is a 20% chance. */
    public static boolean chance(ServerPlayer p, String stat) {
        return p.getRandom().nextDouble() < ExileSkills.bonus(p, stat);
    }

    /** The "less material" stat of a station's skill, or null when that skill has none. */
    @Nullable
    public static String materialStat(Skill skill) { return MATERIAL.get(skill); }

    /**
     * The "less material" verb: with the bonus as a chance, one of {@code used} (the items a craft took) goes back
     * to the crafter unused. Only when the craft took two or more items, and never a container (a milk bucket) whose
     * remainder already came back.
     */
    public static void spareOne(ServerPlayer crafter, List<ItemStack> used, String stat) {
        List<ItemStack> spareable = used.stream().filter(s -> !s.isEmpty() && !s.hasCraftingRemainingItem()).toList();
        if (spareable.isEmpty() || used.stream().mapToInt(ItemStack::getCount).sum() < 2 || !chance(crafter, stat)) return;
        ItemStack s = spareable.get(crafter.getRandom().nextInt(spareable.size()));
        crafter.getInventory().placeItemBackInInventory(s.copyWithCount(1));
    }

    /**
     * True when {@code out} crafts back on its own into one of the items {@code consumed}: a storage block into its
     * ingots, an ingot into nuggets. Sparing an ingredient of such a recipe would make items from nothing.
     */
    public static boolean craftsBack(Level level, ItemStack out, List<ItemStack> consumed) {
        CraftingInput one = CraftingInput.of(1, 1, List.of(out.copyWithCount(1)));
        return level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, one, level)
                .map(h -> h.value().assemble(one, level.registryAccess()))
                .filter(back -> consumed.stream().anyMatch(c -> c.is(back.getItem())))
                .isPresent();
    }

    /**
     * {@code farming.replant}: a ripe crop a player harvests may set itself again, paid with one seed from its own drops
     * (no seed among them, no replanting). The block is already gone when its drops are decided.
     */
    @SubscribeEvent
    public void onHarvest(BlockDropsEvent e) {
        if (!(e.getBreaker() instanceof ServerPlayer p) || p instanceof FakePlayer || !(e.getState().getBlock() instanceof CropBlock crop)
                || !SkillXpTable.fullyGrown(e.getState()) || !e.getLevel().getBlockState(e.getPos()).isAir()) return;
        BlockState sprout = crop.defaultBlockState();
        if (!sprout.canSurvive(e.getLevel(), e.getPos()) || !chance(p, "farming.replant")) return;
        for (ItemEntity drop : e.getDrops()) {
            if (!drop.getItem().is(crop.asItem())) continue;
            drop.getItem().shrink(1);
            if (drop.getItem().isEmpty()) e.getDrops().remove(drop);
            e.getLevel().setBlockAndUpdate(e.getPos(), sprout);
            return;
        }
    }

    /** Last, so a breeding another rule refuses (a crowded pen) brings no twin. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onBreed(BabyEntitySpawnEvent e) {
        if (!(e.getCausedByPlayer() instanceof ServerPlayer p) || p instanceof FakePlayer || e.getChild() == null
                || !(e.getParentA() instanceof Animal a) || !(e.getParentB() instanceof AgeableMob b)
                || !(a.level() instanceof ServerLevel level) || !chance(p, "husbandry.breeding")) return;
        AgeableMob twin = a.getBreedOffspring(level, b);
        if (twin == null) return;
        twin.setBaby(true);
        twin.moveTo(a.getX(), a.getY(), a.getZ(), 0.0F, 0.0F);
        level.addFreshEntityWithPassengers(twin);
    }

    /** Server side, which decides the draw: each tick of drawing may count twice. */
    @SubscribeEvent
    public void onDraw(LivingEntityUseItemEvent.Tick e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !(e.getItem().getItem() instanceof ProjectileWeaponItem)
                || e.getDuration() <= 1) return;
        if (chance(p, "archery.draw_speed")) e.setDuration(e.getDuration() - 1);
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public void onShieldBlock(LivingShieldBlockEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !e.getBlocked()) return;
        double spared = Mth.clamp(ExileSkills.bonus(p, "sentinel.block"), 0.0, 1.0);
        if (spared > 0) e.setShieldDamage((float) (e.shieldDamage() * (1.0 - spared)));
    }

    /**
     * The trade window has just opened and the villager has set its special prices for this player (reputation,
     * Hero of the Village); Trade takes up to 20% more off each offer's first cost. Villagers only: they reset special
     * prices when trading stops, a wandering trader never does.
     */
    @SubscribeEvent
    public void onTradeOpen(PlayerContainerEvent.Open e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !(e.getContainer() instanceof MerchantMenu)) return;
        double off = ExileSkills.bonus(p, "trade.prices") + TradePerks.haggleBonus(p);
        if (off <= 0 && !PerkAction.active(p, "discount")) return;
        for (Villager v : p.serverLevel().getEntitiesOfClass(Villager.class, p.getBoundingBox().inflate(TRADE_REACH),
                v -> v.getTradingPlayer() == p)) {
            boolean called = TradePerks.calledBack(p, v.getUUID());
            for (MerchantOffer o : v.getOffers()) {
                o.addToSpecialPriceDiff(-Mth.floor(o.getBaseCostA().getCount() * off));
                if (called && !o.isOutOfStock() && o.getCostA().getCount() > 1
                        && !com.cybersicilian.exile_core.shop.ShopPrice.buysFromPlayer(o)) {
                    o.addToSpecialPriceDiff(-Math.max(1, o.getCostA().getCount() / 10));
                    TradePerks.honoured(p);
                    called = false;
                }
            }
        }
    }
}
