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
 * guard. Sneak-use paper on a lectern or one of the study's desks ({@code #exile_core:workshop/arcana/desk}) with ink
 * in the other hand: the paper and the ink are spent and a forged paper comes of it, made out to the town where the
 * forger's heat is hottest (no heat anywhere, nothing to forge). Making it trains Forgery
 * ({@code exile_commons:forge_paper}, a level for the heat's severity). The paper carries what it copies: the town,
 * the hand that made it (the forger's level and chance bonus then) and whether it is a Masterwork.
 *
 * <p>Shown at that town's guard stop (the watch's {@code Challenge}), the guard takes it at
 * {@link ForgeryRules#chance}: taken, the watch looks away for a day, and a paper from a hand of Forged Pardon (70)
 * against light heat clears the heat as a pardon does. Seen through, the paper is kept and the try is
 * {@link CrimeKind#FRAUD} on top. Never coins (#1359); only ever against a town's law, never a player's.
 *
 * <p>Cost: nothing ticks. A desk click is one lookup of the player's standings.
 */
public final class Forgery {
    /** The Forgery act ({@code act_xp/law.json}). */
    public static final ResourceLocation FORGE = ExileCommons.id("forge_paper");
    public static final String MASTERWORK = "forgery.masterwork", PASSES = "forgery.chance_forgery_passes";
    /** The study's writing desks; a lectern always counts. */
    public static final TagKey<Block> DESKS = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath("exile_core", "workshop/arcana/desk"));
    /** On a forged paper's custom data: what it copies. */
    static final String KEY = "exile_forged", TOWN = "town", NAME = "name", HAND = "hand", BONUS = "bonus", MASTER = "masterwork";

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
        }
    }

    private static void onUse(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p) || e.getHand() != InteractionHand.MAIN_HAND) return;
        if (!p.isShiftKeyDown() || !p.getMainHandItem().is(Items.PAPER) || !ink(p.getOffhandItem())) return;
        if (!desk(e.getLevel().getBlockState(e.getPos()))) return;
        forge(p, e.getPos());
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
    }

    static boolean desk(BlockState state) {
        return state.is(Blocks.LECTERN) || state.is(DESKS);
    }

    static boolean ink(ItemStack stack) {
        return stack.is(Items.INK_SAC) || stack.is(Items.GLOW_INK_SAC);
    }

    /**
     * {@code p} forges at {@code desk}: a sheet of paper from the main hand and ink from the other become a forged
     * paper for the town where their heat is hottest. Empty, with a no at the desk, when no town wants them.
     */
    static Optional<ItemStack> forge(ServerPlayer p, BlockPos desk) {
        ServerLevel level = p.serverLevel();
        UUID who = Characters.id(p);
        SettlementData towns = SettlementData.get(level.getServer());
        for (Standing st : Law.standings(level, who)) {
            Optional<SettlementData.Town> town = towns.town(st.town());
            if (st.heat() <= 0 || town.isEmpty()) continue;
            if (!p.getMainHandItem().is(Items.PAPER) || !ink(p.getOffhandItem())) break;
            p.getMainHandItem().shrink(1);
            p.getOffhandItem().shrink(1);
            int hand = level(p);
            ItemStack paper = paper(st.town(), town.get().settlement.name, hand, ExileSkills.bonus(p, PASSES),
                    ExileSkills.has(p, MASTERWORK));
            if (!p.getInventory().add(paper.copy())) p.drop(paper.copy(), false);
            NicheActs.credit(p, FORGE, null, ForgeryRules.trainLevel(WatchRules.severity(st.heat())));
            level.playSound(null, desk, SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1F, 0.8F);
            Cue.show(p, desk.above(), paper);
            return Optional.of(paper);
        }
        Cue.no(p, desk, Why.MISSING);   // no town's law to fool, or the paper or ink is gone
        return Optional.empty();
    }

    /** A forged paper made out to {@code town} by a hand of Forgery {@code hand}. */
    public static ItemStack paper(UUID town, String name, int hand, double bonus, boolean masterwork) {
        ItemStack out = new ItemStack(CommonsRegistries.FORGED_PAPER.get());
        CompoundTag what = new CompoundTag();
        what.putUUID(TOWN, town);
        what.putString(NAME, name);
        what.putInt(HAND, hand);
        what.putDouble(BONUS, bonus);
        what.putBoolean(MASTER, masterwork);
        CustomData.update(DataComponents.CUSTOM_DATA, out, tag -> tag.put(KEY, what));
        return out;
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
        return ForgeryRules.chance(tag.getInt(HAND), tag.getDouble(BONUS), severity, tag.getBoolean(MASTER));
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
