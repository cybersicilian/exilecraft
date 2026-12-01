package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.data.SkillXpTable;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.OwnableEntity;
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
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.BabyEntitySpawnEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent;
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;

/**
 * The flat skill bonuses that act on vanilla actions (Skills and perks tab, Flat bonuses), beside {@link SkillEffects}'
 * speeds and damage. A fractional bonus is a chance of one more (0.2 is a 20% chance of an extra log), so nothing
 * fractional is ever made. Fake players (deployers, machines) earn nothing here.
 * <ul>
 *   <li>{@code farming.yield}: a ripe crop, or a farm animal a player kills (no pet), may drop one more of its first
 *   drop (#744).</li>
 *   <li>{@code logging.logs}: a log may drop one more.</li>
 *   <li>{@code mining.hand_ore}: an ore broken with a pickaxe may drop one more (never under silk touch).</li>
 *   <li>{@code arcana.crystal_yield}: a crystal cluster (amethyst, {@code #c:clusters}) may drop one more shard, never
 *   under silk touch (#1266).</li>
 *   <li>{@code tailoring.dye}: a loom pattern may leave its dye ({@code mixin/LoomResultMixin}, #1266).</li>
 *   <li>{@code exploration.finds}: a chest's loot opened first may hold one more of a find ({@link ChestFinds}).</li>
 *   <li>{@code farming.breeding}: a breeding may bring twins.</li>
 *   <li>{@code archery.draw_speed}: bows and crossbows draw faster.</li>
 *   <li>{@code defense.block}: a shield block wears the shield less.</li>
 *   <li>{@code trade.prices}: a villager's prices drop while you trade (vanilla clears it when trading stops).</li>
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

    @SubscribeEvent
    public void onDrops(BlockDropsEvent e) {
        if (!(e.getBreaker() instanceof ServerPlayer p) || p instanceof FakePlayer || e.getDrops().isEmpty()) return;
        String stat = dropStat(e.getState(), e.getTool(), e.getDrops());
        if (stat == null || !chance(p, stat)) return;
        ItemEntity first = e.getDrops().get(0);
        ItemEntity extra = new ItemEntity(e.getLevel(), first.getX(), first.getY(), first.getZ(), first.getItem().copyWithCount(1));
        extra.setDefaultPickUpDelay();
        e.getDrops().add(extra);
    }

    /** The animal half of {@code farming.yield}: last, so the drops are final. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onAnimalDrops(LivingDropsEvent e) {
        if (e.isCanceled() || !(e.getSource().getEntity() instanceof ServerPlayer p) || p instanceof FakePlayer) return;
        if (!(e.getEntity() instanceof Animal a) || a instanceof OwnableEntity pet && pet.getOwnerUUID() != null) return;
        if (e.getDrops().isEmpty() || !chance(p, "farming.yield")) return;
        ItemEntity first = e.getDrops().iterator().next();
        ItemEntity extra = new ItemEntity(a.level(), first.getX(), first.getY(), first.getZ(), first.getItem().copyWithCount(1));
        extra.setDefaultPickUpDelay();
        e.getDrops().add(extra);
    }

    /** Which yield bonus a broken block earns, or null. */
    @Nullable
    static String dropStat(BlockState state, ItemStack tool, List<ItemEntity> drops) {
        if (state.is(BlockTags.LOGS)) return "logging.logs";
        if (state.is(BlockTags.CROPS)) return SkillXpTable.fullyGrown(state) ? "farming.yield" : null;
        if (state.is(Tags.Blocks.CLUSTERS)) return dropsItself(state, drops) ? null : "arcana.crystal_yield";
        if (!state.is(Tags.Blocks.ORES) || !(tool.is(ItemTags.PICKAXES) || tool.canPerformAction(ItemAbilities.PICKAXE_DIG))) return null;
        return dropsItself(state, drops) ? null : "mining.hand_ore";
    }

    /** Silk touch: the block dropped itself, so there is no yield to add to. */
    private static boolean dropsItself(BlockState state, List<ItemEntity> drops) {
        return drops.stream().anyMatch(d -> d.getItem().is(state.getBlock().asItem()));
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
        double off = ExileSkills.bonus(p, "trade.prices");
        if (off <= 0) return;
        for (Villager v : p.serverLevel().getEntitiesOfClass(Villager.class, p.getBoundingBox().inflate(TRADE_REACH),
                v -> v.getTradingPlayer() == p)) {
            for (MerchantOffer o : v.getOffers()) o.addToSpecialPriceDiff(-Mth.floor(o.getBaseCostA().getCount() * off));
        }
    }
}
