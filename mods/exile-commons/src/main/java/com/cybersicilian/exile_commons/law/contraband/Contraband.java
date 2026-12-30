package com.cybersicilian.exile_commons.law.contraband;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.crime.Charter;
import com.cybersicilian.exile.rules.crime.ContrabandRules;
import com.cybersicilian.exile.rules.crime.ContrabandRules.Grade;
import com.cybersicilian.exile.rules.crime.Crime;
import com.cybersicilian.exile.rules.crime.CrimeKind;
import com.cybersicilian.exile.rules.crime.Heat;
import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.law.Law;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownStock;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.shop.ShopValues;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.skills.HelmPerks;
import com.cybersicilian.exile_core.sky.LocalSky;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.horse.AbstractChestedHorse;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.phys.AABB;

/**
 * Banned goods and the searches for them (#2645, #2629 Phase 2; docs/crime/contraband.md). Which goods are banned is
 * data: the item tags {@code exile_commons:contraband/grave} and {@code contraband/vice}; any brew carrying a harmful
 * effect counts as grave too (the poisons). Who bans which grade is the holding's charter
 * ({@link ContrabandRules#bans}). A search ({@link #search}) looks through the player's pack and the chested pack animals
 * they ride or lead; what it finds goes to the town's storage and adds Smuggling heat there. Goods it misses train
 * Smuggling ({@code exile_commons:smuggle}). Searches happen at a guard's wanted stop and at toll posts, never at random
 * (Ian's default, 2026-12-07).
 * <ul>
 *   <li><b>Nothing to See</b> (Smuggling 5): each banned stack is missed at {@link ContrabandRules#MISSED}.</li>
 *   <li><b>Mule</b> (Smuggling 40): pack animals aren't searched.</li>
 *   <li><b>Hidden Compartment</b> (Smuggling 45, an unlock): the pack's last slot is never searched.</li>
 *   <li><b>Rum Run</b> (Smuggling 25): at night aboard a boat, a town's guards don't stop or shadow you
 *       ({@link #rumRun}, read by {@code GuardWatch}).</li>
 * </ul>
 */
public final class Contraband {
    public static final String NOTHING_TO_SEE = "smuggling.nothing_to_see", RUM_RUN = "smuggling.rum_run",
            MULE = "smuggling.mule";
    public static final TagKey<Item> GRAVE = tag("contraband/grave"), VICE = tag("contraband/vice");
    public static final ResourceLocation SMUGGLE = ExileCommons.id("smuggle");
    /** The pack's last slot: Hidden Compartment's. */
    static final int COMPARTMENT = 35;
    /** Chest slots of a pack animal are read through {@code getSlot(500 + i)}; no animal carries more than this. */
    static final int CHEST_FROM = 500, CHEST_MOST = 64;
    /** Goods shown at once over the searcher's head. */
    static final int SHOWN = 4;

    /** What one search came to: what it took, and the worth of banned goods it missed. */
    public record Result(List<ItemStack> found, long missedCopper) {
        public boolean caught() { return !found.isEmpty(); }
    }

    private Contraband() {}

    /** How banned a good is by nature, if at all. */
    public static Optional<Grade> grade(ItemStack stack) {
        if (stack.isEmpty()) return Optional.empty();
        if (stack.is(GRAVE) || poison(stack)) return Optional.of(Grade.GRAVE);
        if (stack.is(VICE)) return Optional.of(Grade.VICE);
        return Optional.empty();
    }

    /** Whether a holding of {@code charter} bans this good. */
    public static boolean banned(Charter charter, ItemStack stack) {
        return grade(stack).filter(g -> ContrabandRules.bans(charter, g)).isPresent();
    }

    /** A brew that carries a harmful effect: a poison, whatever it is called. */
    static boolean poison(ItemStack stack) {
        PotionContents brew = stack.get(DataComponents.POTION_CONTENTS);
        if (brew == null) return false;
        for (var fx : brew.getAllEffects()) {
            if (fx.getEffect().value().getCategory() == MobEffectCategory.HARMFUL) return true;
        }
        return false;
    }

    /** Rum Run: at night aboard a boat, the guards of a town don't stop or shadow this player. */
    public static boolean rumRun(ServerPlayer p) {
        return LocalSky.isNightAt(p.level(), p.blockPosition()) && HelmPerks.aboard(p) && ExileSkills.has(p, RUM_RUN);
    }

    /**
     * Searches {@code p} for goods {@code town} bans: takes what it finds into the town's storage, adds Smuggling heat
     * there, and shows the goods by {@code searcher} (or at {@code at} when no one stands there). What it misses
     * trains Smuggling.
     */
    public static Result search(ServerPlayer p, SettlementData.Town town, BlockPos at, @Nullable Entity searcher) {
        if(searcher!=null && com.cybersicilian.exile_core.skills.FeatTown.admitted(p,searcher))return new Result(List.of(),0);
        ServerLevel level = p.serverLevel();
        Charter charter = Law.charter(level, town.settlement.id);
        if (!charter.counts(CrimeKind.SMUGGLING) || Smuggling.roadOwned(p, town.settlement.id)) return new Result(List.of(), 0);   // Smuggler's Road (#2720)
        if (searcher != null && com.cybersicilian.exile_commons.law.CrimePerks.wavedThrough(p, town, searcher)) {   // Bribery 70: a paid guard waves the group through
            Cue.say(searcher, Component.translatable("exile_commons.contraband.waved"));
            return new Result(List.of(), 0);
        }
        boolean quick = ExileSkills.has(p, NOTHING_TO_SEE);
        List<ItemStack> found = new ArrayList<>();
        long missed = 0;
        Inventory inv = p.getInventory();
        boolean compartment = level(p) >= ContrabandRules.HIDDEN_COMPARTMENT;
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (!banned(charter, s)) continue;
            if ((compartment && i == COMPARTMENT) || (quick && p.getRandom().nextDouble() < ContrabandRules.MISSED)) {
                missed += ShopValues.appraise(p, s);
                continue;
            }
            found.add(s.copy());
            inv.setItem(i, ItemStack.EMPTY);
        }
        for (AbstractChestedHorse pack : packAnimals(p)) {
            for (int i = 0; i < CHEST_MOST; i++) {
                SlotAccess slot = pack.getSlot(CHEST_FROM + i);
                if (slot == SlotAccess.NULL) break;
                ItemStack s = slot.get();
                if (!banned(charter, s)) continue;
                if (ExileSkills.has(p, MULE) || (quick && p.getRandom().nextDouble() < ContrabandRules.MISSED)) {
                    missed += ShopValues.appraise(p, s);
                    continue;
                }
                found.add(s.copy());
                slot.set(ItemStack.EMPTY);
            }
        }
        if (!found.isEmpty()) caught(level, p, town, charter, found, at, searcher);
        else if (searcher != null) Cue.say(searcher, Component.translatable("exile_commons.contraband.clean"));
        if (missed > 0) NicheActs.credit(p, SMUGGLE, null, ContrabandRules.trainLevel(missed));
        return new Result(List.copyOf(found), missed);
    }

    /** The goods go to the town's storage (what it can't hold is lost), the heat to the player, the goods on show. */
    private static void caught(ServerLevel level, ServerPlayer p, SettlementData.Town town, Charter charter,
                               List<ItemStack> found, BlockPos at, @Nullable Entity searcher) {
        long worth = 0;
        for (ItemStack s : found) {
            worth += ShopValues.appraise(p, s);
            TownStock.put(level, town, s.copy(), false);
        }
        Crime crime = Crime.of(CrimeKind.SMUGGLING, Characters.id(p), town.settlement.id, worth);
        Law.addHeat(level, town.settlement.id, Characters.id(p), Heat.of(crime, charter), Optional.of(crime));
        BlockPos shown = searcher != null ? BlockPos.containing(searcher.getEyePosition()).above() : at.above();
        Cue.show(p, shown, found.subList(0, Math.min(found.size(), SHOWN)).toArray(ItemStack[]::new));
        if (searcher != null) Cue.say(searcher, Component.translatable("exile_commons.contraband.found"));
        level.playSound(null, shown, SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.NEUTRAL, 0.8F, 0.8F);
    }

    /** The chested pack animals {@code p} rides or leads near them. */
    static List<AbstractChestedHorse> packAnimals(ServerPlayer p) {
        List<AbstractChestedHorse> out = new ArrayList<>();
        if (p.getVehicle() instanceof AbstractChestedHorse ridden && ridden.hasChest()) out.add(ridden);
        AABB near = p.getBoundingBox().inflate(ContrabandRules.PACK_REACH);
        for (AbstractChestedHorse led : p.level().getEntitiesOfClass(AbstractChestedHorse.class, near,
                h -> h.hasChest() && h.getLeashHolder() == p && !out.contains(h))) {
            out.add(led);
        }
        return out;
    }

    public static int level(ServerPlayer p) {
        return Skill.byId("smuggling").map(s -> ExileSkills.level(p, s)).orElse(0);
    }

    private static TagKey<Item> tag(String path) {
        return TagKey.create(Registries.ITEM, ExileCommons.id(path));
    }
}
