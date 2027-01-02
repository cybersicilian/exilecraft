package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.gear.BrokenGear;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.ListTag;
import com.cybersicilian.exile_core.bestiary.GemStacks;
import java.util.UUID;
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
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.ItemStackedOnOtherEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Gemcutting's Make perks (#1819):
 * <ul>
 *   <li><b>Cleave Rough</b> ({@code gemcutting.cleave_rough}): right-click a pickaxe or knife onto a rough gem in
 *       inventory to cleave 1 rough stone into 2 smaller rough gems (once per stone).</li>
 *   <li><b>Crack Geode</b> ({@code gemcutting.crack_geode}): a hammer opens a nodule or crystal node for
 *       whole crystals instead of shattering.</li>
 *   <li><b>Bezel</b> ({@code gemcutting.bezel}): gems in dropped gear are held safely in their bezels and returned on
 *       respawn.</li>
 *   <li><b>Inlay</b> ({@code gemcutting.inlay}): sneak-use a gem on a piece of furniture (bookshelf, barrel, bed,
 *       chest, table) to inlay it, sharing the stone’s facet with occupants of that room.</li>
 * </ul>
 */
public final class GemcuttingPerks {
    public static final String CLEAVE_ROUGH = "gemcutting.cleave_rough",
            CRACK_GEODE = "gemcutting.crack_geode",
            BEZEL = "gemcutting.bezel",
            INLAY = "gemcutting.inlay",
            FACET_CHOICE = "gemcutting.facet_choice",
            RECUT = "gemcutting.recut",
            MATCHED_SET = "gemcutting.matched_set",
            RESONANT_CUT = "gemcutting.resonant_cut",
            FOSSIL_HUNTER = "gemcutting.fossil_hunter",
            SPECIMEN_CASE = "gemcutting.specimen_case";
    static final String CLEAVED_KEY = "exile_cleaved", FACET_KEY = "exile_facet_choice",
            RESONANT_CUT_KEY = "exile_resonant_cut";
    private static final String[] FACETS = {"vitality", "swiftness", "focus", "luck"};
    private static volatile GemSockets sockets;
    private static final String SAVED_GEMS = "bezel_gems";
    public static void sockets(GemSockets adapter) { sockets = adapter; }
    public static String facetDescription(ItemStack stack) { return GemFacets.description(stack); }

    static boolean atWheel(BlockState state) { return sockets != null && sockets.atWheel(state); }

    static boolean cut(ItemStack gem) { return sockets != null && sockets.cutStone(gem); }

    static boolean inspect(PerkAction c) {
        String purity = GemStacks.purity(c.h).orElse("");
        if (purity.isEmpty() || cut(c.h)) return false;
        return c.say(PerkAction.label(c.h) + " · " + purity + (isCleaved(c.h) ? " · split" : "")
                + facetDescription(c.h));
    }

    static boolean testFit(PerkAction c) {
        if (!cut(c.h)) return false;
        c.p.displayClientMessage(sockets.preview(c.p, c.o, c.h), true);
        return true;
    }

    private GemcuttingPerks() {}

    public static void init() {
        com.cybersicilian.exile_core.spellcraft.deck.DeckRuntime.source(new GemCard());
        NeoForge.EVENT_BUS.addListener(GemcuttingPerks::onStacked);
        Rockhounding.init();
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST, GemcuttingPerks::onDeathDrops);
        NeoForge.EVENT_BUS.addListener(GemcuttingPerks::onRespawn);
        NeoForge.EVENT_BUS.addListener(GemcuttingPerks::onInlay);
        NeoForge.EVENT_BUS.addListener(GemcuttingPerks::onTick);
    }

    /** Whether {@code stack} was already cleaved from a rough stone. */
    public static boolean isCleaved(ItemStack stack) {
        return !stack.isEmpty() && stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(CLEAVED_KEY);
    }

    /** Facet Choice: cycles the favoured cut facet on a gem and returns the newly chosen facet id. */
    public static String cycleFacet(ItemStack gem) {
        String prev = gem.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getString(FACET_KEY);
        int idx = 0;
        for (int i = 0; i < FACETS.length; i++) {
            if (FACETS[i].equals(prev)) { idx = (i + 1) % FACETS.length; break; }
        }
        String next = FACETS[idx];
        CustomData.update(DataComponents.CUSTOM_DATA, gem, tag -> tag.putString(FACET_KEY, next));
        return next;
    }

    /** Returns the tuned crystal pitch for a Resonant Cut gem, or empty string if untuned. */
    public static String resonantPitch(ItemStack gem) {
        return gem.isEmpty() ? "" : gem.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getString(RESONANT_CUT_KEY);
    }

    /** Cleave Rough (tool on gem) and Resonant Cut (crystal on gem -> fused pitch). */
    private static void onStacked(ItemStackedOnOtherEvent e) {
        if (!(e.getPlayer() instanceof ServerPlayer p) || e.getClickAction() != ClickAction.SECONDARY
                || !NicheActs.real(p) || !e.getSlot().allowModification(p)) return;
        ItemStack gem = e.getStackedOnItem();
        ItemStack carried = e.getCarriedItem();
        if (!HandCosts.stock(gem) || !HandCosts.stock(carried)) return;

        // An actual gold setting is a separate inventory operation. A preview never spends either item.
        if (gem.getCount() == 1 && cut(gem) && carried.is(Items.GOLD_NUGGET)
                && !carried.has(DataComponents.CUSTOM_DATA)) {
            var ring = PerkAction.named(Items.GOLD_NUGGET, PerkAction.label(gem) + " setting");
            PerkAction.mark(ring, "setting", BuiltInRegistries.ITEM.getKey(gem.getItem()).toString());
            CustomData.update(DataComponents.CUSTOM_DATA, ring, t -> t.put("stone", gem.save(p.registryAccess())));
            if (!e.getSlot().mayPlace(ring)) return;
            e.setCanceled(true);
            carried.consume(1, p);
            e.getSlot().set(ring);
            return;
        }

        // Resonant Cut: tune a gem to a crystal's pitch so it can serve as that crystal's fused card
        if (gem.getCount() == 1 && cut(gem) && CrystalGrowth.chip(carried)
                && !PerkAction.tag(carried).contains(CrystalGrowth.CORE)) {
            e.setCanceled(true);
            String pitch = CrystalGrowth.school(carried).id();
            if (pitch.equals(resonantPitch(gem))) {
                Cue.no(p, Why.DONE);
                return;
            }
            p.displayClientMessage(Component.literal("Resonant Cut · " + pitch), true);
            CustomData.update(DataComponents.CUSTOM_DATA, gem, tag -> tag.putString(RESONANT_CUT_KEY, pitch));
            HandCosts.reagent(p, carried, RESONANT_CUT);
            e.getSlot().setChanged();
            ExileXp.awardFirst(p, Skill.named("gemcutting"), 5.0, "resonant_cut:" + pitch);
            p.level().playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 0.8F, 1.35F);
            return;
        }

        if (sockets == null || GemStacks.gem(gem).isEmpty() || cut(gem) || BrokenGear.isBroken(carried)
                || !(carried.canPerformAction(ItemAbilities.PICKAXE_DIG) || carried.is(HuntingPerks.KNIVES))) return;
        ItemStack half = sockets.smaller(gem);
        if (half.isEmpty() || !e.getSlot().mayPlace(half)) return;
        e.setCanceled(true);
        if (isCleaved(gem)) {
            Cue.no(p, Why.DONE);
            return;
        }
        UUID parent = UUID.randomUUID();
        CustomData.update(DataComponents.CUSTOM_DATA, half, tag -> {
            tag.putBoolean(CLEAVED_KEY, true);
            tag.putUUID(GemFacets.ORIGIN, parent);
        });
        var original = BuiltInRegistries.ITEM.getKey(gem.getItem());
        gem.shrink(1);
        if (gem.isEmpty()) e.getSlot().set(half.copy());
        else PerkAction.give(p, half.copy());
        PerkAction.give(p, half.copy());
        HandCosts.wear(p, carried, CLEAVE_ROUGH);
        e.getSlot().setChanged();
        ExileXp.awardFirst(p, Skill.named("gemcutting"), 4.0, "cleave:" + original);
        p.level().playSound(null, p.blockPosition(), SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 0.7F, 1.3F);
    }

    private static void onTick(net.neoforged.neoforge.event.tick.PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !p.isAlive() || !NicheActs.real(p)) return;
        if (p.tickCount % 20 == 7 && sockets != null) GemFacets.apply(p, sockets.worn(p));
        if (p.tickCount % 40 == 17) GemAdornments.aura(p);
    }

    /** Bezel: holds dropped gems safely across death and restores them on respawn. */
    private static void onDeathDrops(LivingDropsEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p) || !ExileSkills.has(p, BEZEL)) return;
        if (sockets == null) return;
        var data = PerkAction.state(p);
        ListTag kept = data.getList(SAVED_GEMS, net.minecraft.nbt.Tag.TAG_COMPOUND);
        for (var item : e.getDrops()) {
            var gear = item.getItem().copy();
            var stones = sockets.withdraw(gear);
            if (stones.isEmpty()) continue;
            for (var stone : stones) kept.add(stone.save(p.registryAccess()));
            item.setItem(gear);
        }
        if (!kept.isEmpty()) data.put(SAVED_GEMS, kept);
    }

    private static void onRespawn(PlayerEvent.PlayerRespawnEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        var data = PerkAction.state(p);
        var kept = data.getList(SAVED_GEMS, net.minecraft.nbt.Tag.TAG_COMPOUND);
        if (kept.isEmpty()) return;
        data.remove(SAVED_GEMS);
        for (int i=0; i<kept.size(); i++) {
            var gem = ItemStack.parseOptional(p.registryAccess(), kept.getCompound(i));
            if (!gem.isEmpty()) PerkAction.give(p, gem);
        }
    }

    /** Facet Choice, Recut, Specimen Case, and Inlay block interactions. */
    private static void onInlay(PlayerInteractEvent.RightClickBlock e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p)
                || !p.isSecondaryUseActive() || !NicheActs.real(p)) return;
        ItemStack held = p.getMainHandItem();
        if (!HandCosts.stock(held)) return;
        BlockPos pos = e.getPos();
        ServerLevel level = p.serverLevel();
        BlockState state = level.getBlockState(pos);

        // Work a loose stone at the wheel. Facet Choice lets a cutter substitute ordinary grinding tools.
        if (!BuilderPlans.mayEdit(p, pos)) return;
        if (GemStacks.gem(held).isPresent() && (atWheel(state)
                || isLapidaryStation(state) && ExileSkills.has(p, FACET_CHOICE))) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            String facet = cycleFacet(held);
            p.displayClientMessage(Component.literal(facet + facetDescription(held)), true);
            Cue.burst(level, pos.getCenter().add(0, 0.4, 0), SoundEvents.GRINDSTONE_USE, 0.7F, 1.35F, ParticleTypes.END_ROD, 6);
            ExileXp.awardFirst(p, Skill.named("gemcutting"), 4.0, "facet:" + facet);
            return;
        }

        // 2. Recut: sneak-use socketed gear/tool on a lapidary wheel / grindstone to recut its gem in place
        if (sockets != null && isLapidaryStation(state) && ExileSkills.has(p, RECUT)) {
            String next = sockets.recut(held);
            if (next.isEmpty()) return;
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            p.displayClientMessage(Component.literal("Recut · " + next), true);
            Cue.burst(level, pos.getCenter().add(0, 0.4, 0), SoundEvents.AMETHYST_BLOCK_CHIME, 0.75F, 1.25F, ParticleTypes.END_ROD, 8);
            ExileXp.awardFirst(p, Skill.named("gemcutting"), 5.0, "recut:" + next);
            return;
        }

        boolean display = isDisplayCase(state);
        boolean pebble = StreamStones.pebble(held);
        if (pebble) {
            if (display || !isFurniture(state) || !ExileSkills.has(p,"gemcutting.tumble")) return;
        } else if (!cut(held) || !(display ? ExileSkills.has(p, SPECIMEN_CASE)
                : isFurniture(state) && ExileSkills.has(p, INLAY))) return;
        String id = pebble ? "pebble" : GemStacks.gem(held).orElse("");
        if (!GemAdornments.place(p, pos, held, display)) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        Cue.burst(level, pos.getCenter().add(0, 0.5, 0), SoundEvents.AMETHYST_BLOCK_CHIME,
                0.8F, 1.3F, ParticleTypes.END_ROD, 6);
        ExileXp.awardFirst(p, Skill.named("gemcutting"), 5.0, (display ? "gem_case:" : "inlay:") + id);
    }

    static boolean isLapidaryStation(BlockState s) {
        if (HandStations.grinder(s) || s.is(Blocks.STONECUTTER)
                || com.cybersicilian.exile_core.world.TableSides.STONE.hosts(s)) return true;
        String path = BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath();
        return path.contains("lapidary") || path.contains("gem_cutting") || path.contains("polisher");
    }

    static boolean isDisplayCase(BlockState s) {
        if (s.getBlock() instanceof com.cybersicilian.exile_core.critters.SpecimenCaseBlock) return true;
        String path = BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath();
        return path.contains("display_case") || path.contains("specimen_case") || path.contains("pedestal");
    }

    static boolean isFurniture(BlockState s) {
        if (s.is(Blocks.BOOKSHELF) || s.is(Blocks.CHISELED_BOOKSHELF) || s.is(net.neoforged.neoforge.common.Tags.Blocks.BARRELS_WOODEN)
                || s.is(net.neoforged.neoforge.common.Tags.Blocks.CHESTS_WOODEN) || s.is(Blocks.LECTERN) || s.is(BlockTags.BEDS)) return true;
        String path = BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath();
        return path.contains("table") || path.contains("chair") || path.contains("desk") || path.contains("cabinet");
    }
}
