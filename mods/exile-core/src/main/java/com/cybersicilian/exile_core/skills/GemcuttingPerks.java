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
            INLAY = "gemcutting.inlay";
    static final String CLEAVED_KEY = "exile_cleaved";
    private static final Map<UUID, List<ItemStack>> SAVED_GEMS = new HashMap<>();

    private GemcuttingPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(GemcuttingPerks::onStacked);
        NeoForge.EVENT_BUS.addListener(GemcuttingPerks::onBreakGeode);
        NeoForge.EVENT_BUS.addListener(GemcuttingPerks::onDeathDrops);
        NeoForge.EVENT_BUS.addListener(GemcuttingPerks::onRespawn);
        NeoForge.EVENT_BUS.addListener(GemcuttingPerks::onInlay);
    }

    /** Whether {@code stack} was already cleaved from a rough stone. */
    public static boolean isCleaved(ItemStack stack) {
        return !stack.isEmpty() && stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(CLEAVED_KEY);
    }

    /** Cleave Rough: right-click pickaxe or knife onto a rough gem in inventory to split 1 into 2. */
    private static void onStacked(ItemStackedOnOtherEvent e) {
        if (!(e.getPlayer() instanceof ServerPlayer p) || e.getClickAction() != ClickAction.SECONDARY
                || !NicheActs.real(p) || !e.getSlot().allowModification(p) || !ExileSkills.has(p, CLEAVE_ROUGH)) return;
        ItemStack gem = e.getStackedOnItem();
        ItemStack tool = e.getCarriedItem();
        if (!gem.is(Tags.Items.GEMS) || !(tool.canPerformAction(ItemAbilities.PICKAXE_DIG) || tool.is(HuntingPerks.KNIVES))) return;
        e.setCanceled(true);
        if (isCleaved(gem) || gem.getCount() >= gem.getMaxStackSize()) {
            Cue.no(p, Why.DONE);
            return;
        }
        gem.grow(1);
        CustomData.update(DataComponents.CUSTOM_DATA, gem, tag -> tag.putBoolean(CLEAVED_KEY, true));
        if (tool.isDamageableItem() && !p.getAbilities().instabuild) {
            tool.setDamageValue(tool.getDamageValue() + 1);
            if (tool.getDamageValue() >= tool.getMaxDamage()) tool.shrink(1);
        }
        e.getSlot().setChanged();
        ExileXp.awardFirst(p, Skill.named("gemcutting"), 4.0, "cleave:" + BuiltInRegistries.ITEM.getKey(gem.getItem()));
        p.level().playSound(null, p.blockPosition(), SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 0.7F, 1.3F);
    }

    /** Crack Geode: breaking an amethyst cluster or geode crystal yields extra whole crystals. */
    private static void onBreakGeode(BlockEvent.BreakEvent e) {
        if (!(e.getPlayer() instanceof ServerPlayer p) || !NicheActs.real(p) || !ExileSkills.has(p, CRACK_GEODE)) return;
        BlockState state = e.getState();
        if (!state.is(Blocks.AMETHYST_CLUSTER) && !state.is(Blocks.LARGE_AMETHYST_BUD)
                && !state.is(Blocks.BUDDING_AMETHYST)) return;
        ServerLevel level = p.serverLevel();
        Block.popResource(level, e.getPos(), new ItemStack(Items.AMETHYST_SHARD, 2));
        level.playSound(null, e.getPos(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.8F, 1.4F);
        ExileXp.awardFirst(p, Skill.named("gemcutting"), 5.0, "geode:" + BuiltInRegistries.BLOCK.getKey(state.getBlock()));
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

    /** Inlay: sneak-use a gem on furniture to inlay it and shed a room blessing on players within 8 blocks. */
    private static void onInlay(PlayerInteractEvent.RightClickBlock e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p)
                || !p.isSecondaryUseActive() || !NicheActs.real(p) || !ExileSkills.has(p, INLAY)) return;
        ItemStack gem = p.getMainHandItem();
        if (!gem.is(Tags.Items.GEMS)) return;
        BlockPos pos = e.getPos();
        BlockState state = p.level().getBlockState(pos);
        if (!isFurniture(state)) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        if (!p.getAbilities().instabuild) gem.shrink(1);
        ServerLevel level = p.serverLevel();
        for (ServerPlayer ally : level.getEntitiesOfClass(ServerPlayer.class, p.getBoundingBox().inflate(8.0),
                a -> a.isAlive())) {
            ally.addEffect(new MobEffectInstance(MobEffects.LUCK, 2400, 0, true, false, true));
            ally.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 200, 0, true, false, true));
        }
        Cue.burst(level, pos.getCenter().add(0, 0.5, 0), SoundEvents.AMETHYST_BLOCK_CHIME,
                0.8F, 1.3F, ParticleTypes.END_ROD, 10);
        ExileXp.awardFirst(p, Skill.named("gemcutting"), 5.0, "inlay:" + BuiltInRegistries.ITEM.getKey(gem.getItem()));
    }

    static boolean isFurniture(BlockState s) {
        if (s.is(Blocks.BOOKSHELF) || s.is(Blocks.CHISELED_BOOKSHELF) || s.is(Blocks.BARREL)
                || s.is(Blocks.CHEST) || s.is(Blocks.LECTERN) || s.is(BlockTags.BEDS)) return true;
        String path = BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath();
        return path.contains("table") || path.contains("chair") || path.contains("desk") || path.contains("cabinet");
    }
}
