package com.cybersicilian.exile_commons.law;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.crime.Charter;
import com.cybersicilian.exile.rules.crime.Crime;
import com.cybersicilian.exile.rules.crime.CrimeKind;
import com.cybersicilian.exile.rules.crime.ForgeryRules;
import com.cybersicilian.exile.rules.crime.Heat;
import com.cybersicilian.exile.rules.crime.Standing;
import com.cybersicilian.exile.rules.crime.WatchRules;
import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.crafting.RoleMaterials;
import com.cybersicilian.exile_core.skills.HandCosts;
import com.cybersicilian.exile_core.skills.BuilderPlans;
import com.cybersicilian.exile_core.skills.DocumentWork;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.skills.ExileSkills;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Forgery (#1501, docs/progression/skills-niche-6.md § Forgery): a forged paper, made at a writing desk and shown to a
 * guard. Sneak-use blank parchment or paper on a lectern or one of the study's desks ({@code #exile_core:workshop/arcana/desk}) with ink
 * in the other hand. The sheet and ink become a forged paper made out to the town where the
 * forger's heat is hottest, or a toll writ if no town wants them. Making it trains Forgery
 * ({@code exile_commons:forge_paper}, a level for the heat's severity). The paper carries what it copies: the town,
 * the hand that made it (the forger's level and chance bonus then) and whether it is a Masterwork.
 *
 * <p>Shown at that town's guard stop (the watch's {@code Challenge}), the guard takes it at
 * {@link ForgeryRules#chance}: taken, the watch looks away for a day, and a paper from a hand of Forged Pardon (70)
 * against light heat clears the heat as a pardon does. Seen through, the paper is kept and the try is
 * {@link CrimeKind#FRAUD} on top. Never coins (#1359); only ever against a town's law, never a player's.
 *
 * <p>The other papers are the same sheet with more on it ({@link ForgeryRules.Marks}): press a honeycomb onto the paper at a desk.
 * Seal Copy automates this step from the pack. Aged Ink ages the paper (both make it likelier to be taken), and with Pin It
 * on Them it is a confession in a stranger's name, which clears heat however grave. A hand of Letters Patent (99)
 * makes a title's writ: taken, it clears any heat and the town's watch looks away for a season. When no town wants
 * the forger, the same materials make a toll writ ({@link #writ}), shown at a toll post in place of beads
 * ({@link #showWrit}). A deed and a letter of introduction are not forged: the pack has no letter, and an outpost
 * deed's worth is the town's standing, which no paper carries (DESIGN-CALLS, "Forgery's other papers").
 *
 * <p>Cost: nothing ticks. A desk click is one lookup of the player's standings.
 */
public final class Forgery {
    /** The Forgery act ({@code act_xp/law.json}). */
    public static final ResourceLocation FORGE = ExileCommons.id("forge_paper");
    public static final String MASTERWORK = "forgery.masterwork", PASSES = "forgery.chance_forgery_passes";
    public static final String AGED_INK = "forgery.aged_ink", TRADE_WRIT = "forgery.trade_writ",
            PIN_IT_ON_THEM = "forgery.pin_it_on_them";
    /** The study's writing desks; a lectern always counts. */
    public static final TagKey<Block> DESKS = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath("exile_core", "workshop/arcana/desk"));
    /** On a forged paper's custom data: what it copies. */
    static final String KEY = "exile_forged", TOWN = "town", NAME = "name", HAND = "hand", BONUS = "bonus", MASTER = "masterwork",
            SEALED = "sealed", AGED = "aged", CONFESSION = "confession", WRIT = "writ";

    private Forgery() {}

    static void init(IEventBus modBus) {
        NeoForge.EVENT_BUS.addListener(Forgery::onUse);
        modBus.addListener((RegisterGameTestsEvent e) -> e.register(ForgeryGameTest.class));
    }

    /** The forged paper: its tooltip names the town it is made out to. */
    public static final class PaperItem extends Item {
        public PaperItem(Properties properties) {
            super(properties);
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
            CompoundTag tag = data(stack);
            if (tag.contains(NAME)) lines.add(Component.translatable("item.exile_commons.forged_paper.for", tag.getString(NAME)));
            if (tag.getBoolean(WRIT)) lines.add(Component.translatable("item.exile_commons.forged_paper.writ"));
            if (tag.getInt(HAND) >= ForgeryRules.LETTERS_PATENT && !tag.getBoolean(WRIT)) {
                lines.add(Component.translatable("item.exile_commons.forged_paper.patent"));
            } else if (tag.getBoolean(CONFESSION)) {
                lines.add(Component.translatable("item.exile_commons.forged_paper.confession"));
            }
            if (tag.getBoolean(AGED)) lines.add(Component.translatable("item.exile_commons.forged_paper.aged"));
            if (tag.getBoolean(SEALED)) lines.add(Component.translatable("item.exile_commons.forged_paper.sealed"));
        }
    }

    private static void onUse(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p) || e.getHand() != InteractionHand.MAIN_HAND) return;
        if (!p.isShiftKeyDown() || !desk(e.getLevel().getBlockState(e.getPos()))
                || !BuilderPlans.mayEdit(p, e.getPos())) return;
        if (!seal(p)) {
            if (!materials(p)) return;
            forge(p, e.getPos());
        }
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
    }

    /** A hand-pressed seal works before Seal Copy can do it while writing. */
    static boolean seal(ServerPlayer p) {
        ItemStack sheet = p.getMainHandItem(), wax = p.getOffhandItem();
        if (!sheet.is(CommonsRegistries.FORGED_PAPER.get()) || sheet.getCount() != 1 || !wax.is(Items.HONEYCOMB)
                || !HandCosts.stock(sheet) || !HandCosts.stock(wax) || data(sheet).isEmpty() || marks(sheet).sealed()) return false;
        CustomData.update(DataComponents.CUSTOM_DATA, sheet, tag -> tag.getCompound(KEY).putBoolean(SEALED, true));
        wax.consume(1, p);
        return true;
    }

    private static boolean materials(ServerPlayer p) {
        return p.getOffhandItem().isEmpty() ? DocumentWork.traced(p.getMainHandItem())
                : HandCosts.stock(p.getMainHandItem()) && RoleMaterials.blankSheet(p.getMainHandItem())
                && HandCosts.stock(p.getOffhandItem()) && ink(p.getOffhandItem());
    }

    private static void spend(ServerPlayer p) {
        p.getMainHandItem().shrink(1);
        if (!p.getOffhandItem().isEmpty()) p.getOffhandItem().shrink(1);
    }

    static boolean desk(BlockState state) {
        return state.is(Blocks.LECTERN) || state.is(DESKS);
    }

    static boolean ink(ItemStack stack) {
        return stack.is(Items.INK_SAC) || stack.is(Items.GLOW_INK_SAC);
    }

    /**
     * {@code p} forges at {@code desk}: a traced signature or a blank sheet and an ink sac become a forged
     * paper for the town where their heat is hottest or a toll writ if no town is after them.
     */
    static Optional<ItemStack> forge(ServerPlayer p, BlockPos desk) {
        ServerLevel level = p.serverLevel();
        UUID who = Characters.id(p);
        SettlementData towns = SettlementData.get(level.getServer());
        for (Standing st : Law.standings(level, who)) {
            Optional<SettlementData.Town> town = towns.town(st.town());
            if (st.heat() <= 0 || town.isEmpty()) continue;
            if (!materials(p)) break;
            spend(p);
            int hand = level(p);
            ItemStack paper = paper(st.town(), town.get().settlement.name, hand, ExileSkills.bonus(p, PASSES),
                    marks(p, hand, ExileSkills.has(p, PIN_IT_ON_THEM)));
            if (!p.getInventory().add(paper.copy())) p.drop(paper.copy(), false);
            NicheActs.credit(p, FORGE, null, ForgeryRules.trainLevel(WatchRules.severity(st.heat())));
            level.playSound(null, desk, SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1F, 0.8F);
            Cue.show(p, desk.above(), paper);
            return Optional.of(paper);
        }
        if (materials(p)) {
            p.getMainHandItem().consume(1, p);
            if (!p.getOffhandItem().isEmpty()) HandCosts.reagent(p, p.getOffhandItem(), TRADE_WRIT);
            int hand = level(p);
            ItemStack paper = writ(hand, ExileSkills.bonus(p, PASSES), marks(p, hand, false));
            if (!p.getInventory().add(paper.copy())) p.drop(paper.copy(), false);
            NicheActs.credit(p, FORGE, null, 1);
            level.playSound(null, desk, SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1F, 0.8F);
            Cue.show(p, desk.above(), paper);
            return Optional.of(paper);
        }
        Cue.no(p, desk, Why.MISSING);
        return Optional.empty();
    }

    /**
     * What goes on a paper {@code p} forges at Forgery {@code hand}: a seal from Seal Copy when there is a honeycomb in
     * the pack to press it with (one is spent), aged ink, a confession when asked, and whether it is a Masterwork.
     */
    static ForgeryRules.Marks marks(ServerPlayer p, int hand, boolean confession) {
        boolean sealed = false;
        if (hand >= ForgeryRules.SEAL_COPY) {
            Inventory inv = p.getInventory();
            for (int i = 0; i < inv.getContainerSize() && !sealed; i++) {
                if (inv.getItem(i).is(Items.HONEYCOMB) && HandCosts.stock(inv.getItem(i))) {
                    inv.getItem(i).shrink(1);
                    sealed = true;
                }
            }
        }
        return new ForgeryRules.Marks(sealed, ExileSkills.has(p, AGED_INK), confession, ExileSkills.has(p, MASTERWORK));
    }

    /** A forged paper made out to {@code town} by a hand of Forgery {@code hand}. */
    public static ItemStack paper(UUID town, String name, int hand, double bonus, boolean masterwork) {
        return paper(town, name, hand, bonus, new ForgeryRules.Marks(false, false, false, masterwork));
    }

    /** As {@link #paper(UUID, String, int, double, boolean)}, with what else is on it. */
    public static ItemStack paper(UUID town, String name, int hand, double bonus, ForgeryRules.Marks marks) {
        CompoundTag what = written(hand, bonus, marks);
        what.putUUID(TOWN, town);
        what.putString(NAME, name);
        return stack(what);
    }

    /** A forged toll writ: made out to no town, shown at any toll post in place of beads. */
    public static ItemStack writ(int hand, double bonus, ForgeryRules.Marks marks) {
        CompoundTag what = written(hand, bonus, marks);
        what.putBoolean(WRIT, true);
        return stack(what);
    }

    private static CompoundTag written(int hand, double bonus, ForgeryRules.Marks marks) {
        CompoundTag what = new CompoundTag();
        what.putInt(HAND, hand);
        what.putDouble(BONUS, bonus);
        what.putBoolean(MASTER, marks.masterwork());
        what.putBoolean(SEALED, marks.sealed());
        what.putBoolean(AGED, marks.aged());
        what.putBoolean(CONFESSION, marks.confession());
        return what;
    }

    private static ItemStack stack(CompoundTag what) {
        ItemStack out = new ItemStack(CommonsRegistries.FORGED_PAPER.get());
        CustomData.update(DataComponents.CUSTOM_DATA, out, tag -> tag.put(KEY, what));
        return out;
    }

    /** What is on {@code paper} besides its hand. */
    public static ForgeryRules.Marks marks(ItemStack paper) {
        CompoundTag tag = data(paper);
        return new ForgeryRules.Marks(tag.getBoolean(SEALED), tag.getBoolean(AGED), tag.getBoolean(CONFESSION),
                tag.getBoolean(MASTER));
    }

    /** What {@code paper} does once a guard takes it, against heat of {@code severity}. */
    public static ForgeryRules.Use use(ItemStack paper, int severity) {
        return ForgeryRules.worksAs(hand(paper), severity, marks(paper));
    }

    /** The forged toll writ {@code p} carries: the stack itself, so it can be taken. */
    public static Optional<ItemStack> writHeld(ServerPlayer p) {
        Inventory inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (s.is(CommonsRegistries.FORGED_PAPER.get()) && data(s).getBoolean(WRIT)) return Optional.of(s);
        }
        return Optional.empty();
    }

    /**
     * {@code p} shows a forged toll writ at a post kept by {@code town}, owing {@code toll}: empty when they carry
     * none; true when the keeper takes it (the writ is spent, and nothing is owed); false when it is seen through (the
     * writ is kept, the toll is still owed, and it is {@link CrimeKind#FRAUD} against the town, weighed by the toll).
     * {@code roll} is the keeper's look, 0 to 1.
     */
    public static Optional<Boolean> showWrit(ServerPlayer p, UUID town, long toll, double roll) {
        Optional<ItemStack> writ = writHeld(p);
        if (writ.isEmpty()) return Optional.empty();
        CompoundTag tag = data(writ.get());
        double chance = ForgeryRules.writChance(tag.getInt(HAND), tag.getDouble(BONUS), marks(writ.get()));
        writ.get().shrink(1);
        if (roll < chance) return Optional.of(true);
        ServerLevel level = p.serverLevel();
        Crime crime = Crime.of(CrimeKind.FRAUD, Characters.id(p), town, ForgeryRules.writFraud(toll));
        Law.addHeat(level, town, Characters.id(p), Heat.of(crime, Law.charter(level, town)), Optional.of(crime));
        return Optional.of(false);
    }

    /** The forged paper {@code p} carries that is made out to {@code town}: the stack itself, so it can be taken. */
    public static Optional<ItemStack> heldFor(ServerPlayer p, UUID town) {
        Inventory inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (!s.is(CommonsRegistries.FORGED_PAPER.get())) continue;
            CompoundTag tag = data(s);
            if (tag.hasUUID(TOWN) && tag.getUUID(TOWN).equals(town)) return Optional.of(s);
        }
        return Optional.empty();
    }

    /** The Forgery level of the hand that made {@code paper}. */
    public static int hand(ItemStack paper) {
        return data(paper).getInt(HAND);
    }

    /** The chance a guard takes {@code paper} against heat of {@code severity}. */
    public static double chance(ItemStack paper, int severity) {
        CompoundTag tag = data(paper);
        return ForgeryRules.chance(tag.getInt(HAND), tag.getDouble(BONUS), severity, marks(paper));
    }

    /** A guard of {@code town} saw through {@code p}'s paper: fraud, weighed by the heat it tried to hide. */
    public static void caught(ServerPlayer p, UUID town, int severity) {
        ServerLevel level = p.serverLevel();
        Charter charter = Law.charter(level, town);
        Crime crime = Crime.of(CrimeKind.FRAUD, Characters.id(p), town, ForgeryRules.fraudWorth(severity));
        Law.addHeat(level, town, Characters.id(p), Heat.of(crime, charter), Optional.of(crime));
    }

    public static int level(ServerPlayer p) {
        return Skill.byId("forgery").map(s -> ExileSkills.level(p, s)).orElse(0);
    }

    private static CompoundTag data(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getCompound(KEY);
    }
}
