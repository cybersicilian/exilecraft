package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.NicheActs;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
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
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.ItemStackedOnOtherEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * Gemcutting's Make perks (#1819):
 * <ul>
 *   <li><b>Cleave Rough</b> ({@code gemcutting.cleave_rough}): right-click a pickaxe or knife onto a rough gem in
 *       inventory to cleave 1 rough stone into 2 cut gems (once per stone).</li>
 *   <li><b>Crack Geode</b> ({@code gemcutting.crack_geode}): breaking an amethyst cluster or crystal node drops extra
 *       whole crystals instead of shattering.</li>
 *   <li><b>Bezel</b> ({@code gemcutting.bezel}): gems carried on death are held safely in their bezels and returned on
 *       respawn.</li>
 *   <li><b>Inlay</b> ({@code gemcutting.inlay}): sneak-use a gem on a piece of furniture (bookshelf, barrel, bed,
 *       chest, table) to inlay it, shedding a lasting Luck and Regeneration blessing across the room.</li>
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
            RECUT_KEY = "exile_recut_style", RESONANT_CUT_KEY = "exile_resonant_cut",
            GEM_EXHIBITS_KEY = "exile_gem_exhibits";
    private static final String[] FACETS = {"vitality", "swiftness", "focus", "luck"};
    private static final Map<UUID, List<ItemStack>> SAVED_GEMS = new HashMap<>();
    private static final Map<Long, Integer> DISPLAYED_GEMS = new HashMap<>();

    private GemcuttingPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(GemcuttingPerks::onStacked);
        NeoForge.EVENT_BUS.addListener(GemcuttingPerks::onBreakGeode);
        NeoForge.EVENT_BUS.addListener(GemcuttingPerks::onDeathDrops);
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

    /** Matched Set: true when {@code p} wears or holds 2+ items cut from the same stone/facet set. */
    public static boolean hasMatchedSet(ServerPlayer p) {
        Map<String, Integer> counts = new HashMap<>();
        for (ItemStack armor : p.getArmorSlots()) countFacet(armor, counts);
        countFacet(p.getMainHandItem(), counts);
        countFacet(p.getOffhandItem(), counts);
        return counts.values().stream().anyMatch(c -> c >= 2);
    }

    private static void countFacet(ItemStack stack, Map<String, Integer> counts) {
        if (stack.isEmpty()) return;
        var tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        String key = tag.getString(FACET_KEY);
        if (key.isEmpty()) key = tag.getString(RECUT_KEY);
        if (!key.isEmpty()) counts.merge(key, 1, Integer::sum);
    }

    /** Specimen Case: count of cut stones displayed at {@code pos}. */
    public static int displayedStoneCount(BlockPos pos) {
        return DISPLAYED_GEMS.getOrDefault(pos.asLong(), 0);
    }

    /** Cleave Rough (tool on gem) and Resonant Cut (crystal on gem -> fused pitch). */
    private static void onStacked(ItemStackedOnOtherEvent e) {
        if (!(e.getPlayer() instanceof ServerPlayer p) || e.getClickAction() != ClickAction.SECONDARY
                || !NicheActs.real(p) || !e.getSlot().allowModification(p)) return;
        ItemStack gem = e.getStackedOnItem();
        ItemStack carried = e.getCarriedItem();

        // Resonant Cut: tune a gem to a crystal's pitch so it can serve as that crystal's fused card
        if (gem.is(Tags.Items.GEMS) && isResonantCrystal(carried) && ExileSkills.has(p, RESONANT_CUT)) {
            e.setCanceled(true);
            String pitch = BuiltInRegistries.ITEM.getKey(carried.getItem()).getPath();
            CustomData.update(DataComponents.CUSTOM_DATA, gem, tag -> tag.putString(RESONANT_CUT_KEY, pitch));
            if (!p.getAbilities().instabuild) carried.shrink(1);
            e.getSlot().setChanged();
            ExileXp.awardFirst(p, Skill.named("gemcutting"), 5.0, "resonant_cut:" + pitch);
            p.level().playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 0.8F, 1.35F);
            return;
        }

        if (!ExileSkills.has(p, CLEAVE_ROUGH)) return;
        if (!gem.is(Tags.Items.GEMS) || !(carried.canPerformAction(ItemAbilities.PICKAXE_DIG) || carried.is(HuntingPerks.KNIVES))) return;
        e.setCanceled(true);
        if (isCleaved(gem) || gem.getCount() >= gem.getMaxStackSize()) {
            Cue.no(p, Why.DONE);
            return;
        }
        gem.grow(1);
        CustomData.update(DataComponents.CUSTOM_DATA, gem, tag -> tag.putBoolean(CLEAVED_KEY, true));
        if (carried.isDamageableItem() && !p.getAbilities().instabuild) {
            carried.setDamageValue(carried.getDamageValue() + 1);
            if (carried.getDamageValue() >= carried.getMaxDamage()) carried.shrink(1);
        }
        e.getSlot().setChanged();
        ExileXp.awardFirst(p, Skill.named("gemcutting"), 4.0, "cleave:" + BuiltInRegistries.ITEM.getKey(gem.getItem()));
        p.level().playSound(null, p.blockPosition(), SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 0.7F, 1.3F);
    }

    /** Crack Geode (extra whole crystals) and Fossil Hunter (brushing suspicious blocks never cracks a find). */
    private static void onBreakGeode(BlockEvent.BreakEvent e) {
        if (!(e.getPlayer() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        BlockState state = e.getState();
        ServerLevel level = p.serverLevel();

        if ((state.is(Blocks.SUSPICIOUS_SAND) || state.is(Blocks.SUSPICIOUS_GRAVEL))
                && p.getMainHandItem().is(Items.BRUSH) && ExileSkills.has(p, FOSSIL_HUNTER)) {
            Block.popResource(level, e.getPos(), new ItemStack(Items.BONE, 1));
            Block.popResource(level, e.getPos(), new ItemStack(Items.AMETHYST_SHARD, 1));
            level.playSound(null, e.getPos(), SoundEvents.BRUSH_SAND_COMPLETED, SoundSource.BLOCKS, 0.8F, 1.15F);
            ExileXp.awardFirst(p, Skill.named("gemcutting"), 5.0, "fossil:" + BuiltInRegistries.BLOCK.getKey(state.getBlock()));
            return;
        }

        if (!ExileSkills.has(p, CRACK_GEODE)) return;
        if (!state.is(Blocks.AMETHYST_CLUSTER) && !state.is(Blocks.LARGE_AMETHYST_BUD)
                && !state.is(Blocks.BUDDING_AMETHYST)) return;
        Block.popResource(level, e.getPos(), new ItemStack(Items.AMETHYST_SHARD, 2));
        level.playSound(null, e.getPos(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.8F, 1.4F);
        ExileXp.awardFirst(p, Skill.named("gemcutting"), 5.0, "geode:" + BuiltInRegistries.BLOCK.getKey(state.getBlock()));
    }

    /** Matched Set (paired bonus for matching cut stones) and Fossil Hunter (vein-sense for nearby dig sites). */
    private static void onTick(net.neoforged.neoforge.event.tick.PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !p.isAlive() || !NicheActs.real(p)) return;
        if (p.tickCount % 100 == 23 && ExileSkills.has(p, MATCHED_SET) && hasMatchedSet(p)) {
            p.addEffect(new MobEffectInstance(MobEffects.LUCK, 140, 0, true, false, true));
            p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 140, 0, true, false, true));
        }
        if (p.tickCount % 80 == 41 && p.getMainHandItem().is(Items.BRUSH) && ExileSkills.has(p, FOSSIL_HUNTER)) {
            ServerLevel level = p.serverLevel();
            BlockPos origin = p.blockPosition();
            for (BlockPos q : BlockPos.betweenClosed(origin.offset(-12, -4, -12), origin.offset(12, 4, 12))) {
                BlockState s = level.getBlockState(q);
                if (s.is(Blocks.SUSPICIOUS_SAND) || s.is(Blocks.SUSPICIOUS_GRAVEL) || s.is(Blocks.BONE_BLOCK)) {
                    Cue.mark(p, q.immutable());
                    level.playSound(null, q, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.45F, 1.5F);
                    break;
                }
            }
        }
    }

    /** Bezel: holds dropped gems safely across death and restores them on respawn. */
    private static void onDeathDrops(LivingDropsEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p) || !ExileSkills.has(p, BEZEL)) return;
        List<ItemStack> kept = new ArrayList<>();
        for (Iterator<ItemEntity> it = e.getDrops().iterator(); it.hasNext(); ) {
            ItemEntity drop = it.next();
            if (drop.getItem().is(Tags.Items.GEMS)) {
                kept.add(drop.getItem().copy());
                it.remove();
            }
        }
        if (!kept.isEmpty()) SAVED_GEMS.put(p.getUUID(), kept);
    }

    private static void onRespawn(PlayerEvent.PlayerRespawnEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        List<ItemStack> kept = SAVED_GEMS.remove(p.getUUID());
        if (kept == null) return;
        for (ItemStack gem : kept) {
            if (!p.getInventory().add(gem)) p.drop(gem, false);
        }
    }

    /** Facet Choice, Recut, Specimen Case, and Inlay block interactions. */
    private static void onInlay(PlayerInteractEvent.RightClickBlock e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p)
                || !p.isSecondaryUseActive() || !NicheActs.real(p)) return;
        ItemStack held = p.getMainHandItem();
        if (held.isEmpty()) return;
        BlockPos pos = e.getPos();
        ServerLevel level = p.serverLevel();
        BlockState state = level.getBlockState(pos);

        // 1. Facet Choice: sneak-use a gem on a lapidary wheel / grindstone / stonecutter to pick its favoured affix facet
        if (held.is(Tags.Items.GEMS) && isLapidaryStation(state) && ExileSkills.has(p, FACET_CHOICE)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            String facet = cycleFacet(held);
            Cue.burst(level, pos.getCenter().add(0, 0.4, 0), SoundEvents.GRINDSTONE_USE, 0.7F, 1.35F, ParticleTypes.END_ROD, 6);
            ExileXp.awardFirst(p, Skill.named("gemcutting"), 4.0, "facet:" + facet);
            return;
        }

        // 2. Recut: sneak-use socketed gear/tool on a lapidary wheel / grindstone to recut its gem in place
        if (!held.is(Tags.Items.GEMS) && held.isDamageableItem() && isLapidaryStation(state) && ExileSkills.has(p, RECUT)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            String prev = held.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getString(RECUT_KEY);
            int idx = 0;
            for (int i = 0; i < FACETS.length; i++) {
                if (FACETS[i].equals(prev)) { idx = (i + 1) % FACETS.length; break; }
            }
            String next = FACETS[idx];
            CustomData.update(DataComponents.CUSTOM_DATA, held, tag -> tag.putString(RECUT_KEY, next));
            Cue.burst(level, pos.getCenter().add(0, 0.4, 0), SoundEvents.AMETHYST_BLOCK_CHIME, 0.75F, 1.25F, ParticleTypes.END_ROD, 8);
            ExileXp.awardFirst(p, Skill.named("gemcutting"), 5.0, "recut:" + next);
            return;
        }

        // 3. Specimen Case: sneak-use a cut gem on a display case / specimen case to mount it for museum & room value
        if (held.is(Tags.Items.GEMS) && isDisplayCase(state) && ExileSkills.has(p, SPECIMEN_CASE)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            if (!p.getAbilities().instabuild) held.shrink(1);
            int count = DISPLAYED_GEMS.merge(pos.asLong(), 1, Integer::sum);
            var tag = p.getPersistentData().getCompound(GEM_EXHIBITS_KEY);
            tag.putInt(Long.toString(pos.asLong()), count);
            p.getPersistentData().put(GEM_EXHIBITS_KEY, tag);
            Cue.done(level, pos);
            Cue.burst(level, pos.getCenter().add(0, 0.4, 0), SoundEvents.AMETHYST_BLOCK_CHIME, 0.7F, 1.4F, ParticleTypes.END_ROD, 6);
            ExileXp.awardFirst(p, Skill.named("gemcutting"), 5.0, "gem_case:" + pos.asLong() + ":" + count);
            return;
        }

        // 4. Inlay: sneak-use a gem on furniture to inlay it and shed a room blessing on players within 8 blocks
        if (!held.is(Tags.Items.GEMS) || !ExileSkills.has(p, INLAY) || !isFurniture(state)) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        if (!p.getAbilities().instabuild) held.shrink(1);
        for (ServerPlayer ally : level.getEntitiesOfClass(ServerPlayer.class, p.getBoundingBox().inflate(8.0),
                a -> a.isAlive())) {
            ally.addEffect(new MobEffectInstance(MobEffects.LUCK, 2400, 0, true, false, true));
            ally.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 200, 0, true, false, true));
        }
        Cue.burst(level, pos.getCenter().add(0, 0.5, 0), SoundEvents.AMETHYST_BLOCK_CHIME,
                0.8F, 1.3F, ParticleTypes.END_ROD, 10);
        ExileXp.awardFirst(p, Skill.named("gemcutting"), 5.0, "inlay:" + BuiltInRegistries.ITEM.getKey(held.getItem()));
    }

    static boolean isLapidaryStation(BlockState s) {
        if (s.is(Blocks.GRINDSTONE) || s.is(Blocks.STONECUTTER)) return true;
        String path = BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath();
        return path.contains("lapidary") || path.contains("gem_cutting") || path.contains("polisher");
    }

    static boolean isDisplayCase(BlockState s) {
        if (s.getBlock() instanceof com.cybersicilian.exile_core.critters.SpecimenCaseBlock) return true;
        String path = BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath();
        return path.contains("display_case") || path.contains("specimen_case") || path.contains("pedestal");
    }

    static boolean isResonantCrystal(ItemStack stack) {
        if (stack.is(Items.AMETHYST_SHARD) || stack.is(Items.ECHO_SHARD)) return true;
        String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        return path.contains("starglass") || path.contains("shardglass") || path.contains("certus") || path.contains("reson");
    }

    static boolean isFurniture(BlockState s) {
        if (s.is(Blocks.BOOKSHELF) || s.is(Blocks.CHISELED_BOOKSHELF) || s.is(net.neoforged.neoforge.common.Tags.Blocks.BARRELS_WOODEN)
                || s.is(net.neoforged.neoforge.common.Tags.Blocks.CHESTS_WOODEN) || s.is(Blocks.LECTERN) || s.is(BlockTags.BEDS)) return true;
        String path = BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath();
        return path.contains("table") || path.contains("chair") || path.contains("desk") || path.contains("cabinet");
    }
}
