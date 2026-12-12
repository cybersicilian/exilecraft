package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.NicheActs;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.ItemStackedOnOtherEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Exploration's perks on the bestiary, cartography, and pathfinding (#2421, #1818 Wave 6 — finishes Exploration to 100%):
 * <ul>
 *   <li><b>Field Sketch</b> &amp; <b>Field Notes</b>: asked by {@code bestiary.Bestiary} and {@code bestiary.SketchingKitItem}.</li>
 *   <li><b>Contour</b> ({@link #CONTOUR}): crouch with a map to log elevation contours onto it.</li>
 *   <li><b>Naturalist</b> ({@link #NATURALIST}): crouch with a map near wild creatures to log species habitats.</li>
 *   <li><b>Blaze Trail</b> ({@link #BLAZE_TRAIL}): sneak-use a blade, axe, or clay chalk on a log or stone to blaze a trail.</li>
 *   <li><b>Map Sense</b> ({@link #MAP_SENSE}): sneak-use a filled map in air to sense its modifiers before running it.</li>
 *   <li><b>Echo Runner</b> ({@link #ECHO_RUNNER}): carrying a map underground highlights hidden side-room chests/spawners.</li>
 *   <li><b>Atlas Keeper</b> ({@link #ATLAS_KEEPER}): secondary-click a book onto a filled map in inventory to copy it at no cost.</li>
 *   <li><b>Worldwalker</b> ({@link #WORLDWALKER}): grants +1 portal slot on the map device and anchors return waypoints on obsidian/lodestone.</li>
 * </ul>
 */
public final class ExplorationPerks {
    public static final String FIELD_SKETCH = "exploration.field_sketch", FIELD_NOTES = "exploration.field_notes",
            CONTOUR = "exploration.contour", NATURALIST = "exploration.naturalist",
            BLAZE_TRAIL = "exploration.blaze_trail", MAP_SENSE = "exploration.map_sense",
            ECHO_RUNNER = "exploration.echo_runner", ATLAS_KEEPER = "exploration.atlas_keeper",
            WORLDWALKER = "exploration.worldwalker";

    static final double SKETCH_REACH_FACTOR = 2;
    /** The study stage at which Field Notes shows weaknesses. */
    public static final int NOTES_STAGE = 2;

    static final String CONTOUR_KEY = "exile_contour_y", HABITATS_KEY = "exile_habitats",
            MAP_SENSE_KEY = "exile_map_sensed", BLAZES_KEY = "exile_blazed_trails";
    private static final Map<Long, Long> WORLDWALKER_ANCHORS = new HashMap<>();

    private ExplorationPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(ExplorationPerks::onBlockUse);
        NeoForge.EVENT_BUS.addListener(ExplorationPerks::onItemUse);
        NeoForge.EVENT_BUS.addListener(ExplorationPerks::onStacked);
        NeoForge.EVENT_BUS.addListener(ExplorationPerks::onTick);
    }

    /** The sketching kit's reach for {@code p}, given the configured {@code reach}. */
    public static double sketchReach(ServerPlayer p, double reach) {
        return NicheActs.real(p) && ExileSkills.has(p, FIELD_SKETCH) ? reach * SKETCH_REACH_FACTOR : reach;
    }

    /** Whether {@code p}'s page at study stage {@code stage} shows the creature's weaknesses through Field Notes. */
    public static boolean notesWeakness(ServerPlayer p, int stage) {
        return stage >= NOTES_STAGE && ExileSkills.has(p, FIELD_NOTES);
    }

    /** Worldwalker: extra portals opened on a map device for {@code p}'s group (+1 with Worldwalker). */
    public static int extraPortals(ServerPlayer p) {
        return NicheActs.real(p) && ExileSkills.has(p, WORLDWALKER) ? 1 : 0;
    }

    /** Contour: stamps elevation contour band (rounded to 8-block steps) onto a map item. */
    public static int stampContour(ItemStack map, int y) {
        int band = (y / 8) * 8;
        CustomData.update(DataComponents.CUSTOM_DATA, map, tag -> tag.putInt(CONTOUR_KEY, band));
        return band;
    }

    /** Atlas Keeper: secondary-click a book onto a filled map in inventory to copy it at no cost. */
    private static void onStacked(ItemStackedOnOtherEvent e) {
        if (!(e.getPlayer() instanceof ServerPlayer p) || e.getClickAction() != ClickAction.SECONDARY
                || !NicheActs.real(p) || !e.getSlot().allowModification(p) || !ExileSkills.has(p, ATLAS_KEEPER)) return;
        ItemStack map = e.getStackedOnItem();
        ItemStack atlas = e.getCarriedItem();
        if (!map.is(Items.FILLED_MAP) || !(atlas.is(Items.BOOK) || atlas.is(Items.WRITABLE_BOOK) || atlas.is(Items.WRITTEN_BOOK))) return;
        e.setCanceled(true);
        ItemStack copy = map.copyWithCount(1);
        if (!p.getInventory().add(copy)) p.drop(copy, false);
        p.level().playSound(null, p.blockPosition(), SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, SoundSource.PLAYERS, 0.8F, 1.15F);
        ExileXp.awardFirst(p, Skill.EXPLORATION, 4.0, "atlas_copy:" + (p.level().getDayTime() / 24000L));
    }

    /** Contour, Naturalist, and Map Sense on crouch-using a map in air. */
    private static void onItemUse(PlayerInteractEvent.RightClickItem e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p)
                || !p.isSecondaryUseActive() || !NicheActs.real(p)) return;
        ItemStack held = e.getItemStack();
        if (!held.is(Items.MAP) && !held.is(Items.FILLED_MAP)) return;
        ServerLevel level = p.serverLevel();
        boolean acted = false;

        if (ExileSkills.has(p, CONTOUR)) {
            int band = stampContour(held, p.blockPosition().getY());
            level.playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS,
                    0.5F, 0.8F + Math.clamp((band + 64) / 320.0F, 0F, 0.8F));
            ExileXp.awardFirst(p, Skill.EXPLORATION, 3.0, "contour:" + band);
            acted = true;
        }
        if (ExileSkills.has(p, NATURALIST)) {
            var nearby = level.getEntitiesOfClass(Animal.class, p.getBoundingBox().inflate(24.0), Animal::isAlive);
            if (!nearby.isEmpty()) {
                Animal first = nearby.get(0);
                String species = BuiltInRegistries.ENTITY_TYPE.getKey(first.getType()).getPath();
                String biome = level.getBiome(first.blockPosition()).unwrapKey().map(k -> k.location().getPath()).orElse("wild");
                CustomData.update(DataComponents.CUSTOM_DATA, held, tag -> tag.putString(HABITATS_KEY, species + "@" + biome));
                Cue.mark(p, first.blockPosition());
                ExileXp.awardFirst(p, Skill.EXPLORATION, 4.0, "habitat:" + species + ":" + biome);
                acted = true;
            }
        }
        if (held.is(Items.FILLED_MAP) && ExileSkills.has(p, MAP_SENSE)) {
            CustomData.update(DataComponents.CUSTOM_DATA, held, tag -> tag.putBoolean(MAP_SENSE_KEY, true));
            Cue.burst(level, p.getEyePosition(), SoundEvents.ENCHANTMENT_TABLE_USE, 0.6F, 1.3F, ParticleTypes.ENCHANT, 8);
            ExileXp.awardFirst(p, Skill.EXPLORATION, 4.0, "map_sense:" + (level.getDayTime() / 24000L));
            acted = true;
        }
        if (acted) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
        }
    }

    /** Blaze Trail (mark trees/stone) and Worldwalker (anchor portal/map device). */
    private static void onBlockUse(PlayerInteractEvent.RightClickBlock e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p)
                || !p.isSecondaryUseActive() || !NicheActs.real(p)) return;
        ServerLevel level = p.serverLevel();
        BlockPos pos = e.getPos();
        BlockState state = level.getBlockState(pos);
        ItemStack held = p.getMainHandItem();

        // 1. Blaze Trail: blade, axe, or clay chalk on a log or stone blazes a trail visible to the party
        if ((state.is(BlockTags.LOGS) || state.is(BlockTags.BASE_STONE_OVERWORLD))
                && (held.is(HuntingPerks.KNIVES) || held.is(ItemTags.AXES) || held.is(ItemTags.SWORDS) || held.is(Items.CLAY_BALL))
                && ExileSkills.has(p, BLAZE_TRAIL)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            CompoundTag blazes = p.getPersistentData().getCompound(BLAZES_KEY);
            blazes.putLong(pos.getX() + "," + pos.getY() + "," + pos.getZ(), level.getGameTime());
            p.getPersistentData().put(BLAZES_KEY, blazes);
            Cue.mark(p, pos);
            Cue.burst(level, pos.getCenter().add(0, 0.2, 0), SoundEvents.AXE_STRIP, 0.6F, 1.35F, ParticleTypes.WAX_ON, 6);
            ExileXp.awardFirst(p, Skill.EXPLORATION, 3.0, "blaze:" + (pos.getX() >> 4) + ":" + (pos.getZ() >> 4));
            return;
        }

        // 2. Worldwalker: sneak-use a map or compass on obsidian/lodestone/map device to anchor an extra portal link
        if ((held.is(Items.FILLED_MAP) || held.is(Items.COMPASS))
                && (state.is(Blocks.OBSIDIAN) || state.is(Blocks.LODESTONE)
                || BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath().contains("map_device"))
                && ExileSkills.has(p, WORLDWALKER)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            WORLDWALKER_ANCHORS.put(pos.asLong(), level.getGameTime());
            Cue.done(level, pos);
            Cue.burst(level, pos.getCenter().add(0, 0.6, 0), SoundEvents.PORTAL_TRIGGER, 0.5F, 1.4F, ParticleTypes.PORTAL, 12);
            ExileXp.awardFirst(p, Skill.EXPLORATION, 6.0, "worldwalker:" + pos.asLong());
        }
    }

    /** Echo Runner: carrying a map underground or in ruins reveals hidden side-room chests and spawners. */
    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % 80 != 31 || !p.isAlive() || !NicheActs.real(p)) return;
        if (!ExileSkills.has(p, ECHO_RUNNER)) return;
        if (!p.getMainHandItem().is(Items.FILLED_MAP) && !p.getOffhandItem().is(Items.FILLED_MAP)) return;
        ServerLevel level = p.serverLevel();
        BlockPos at = p.blockPosition();
        for (BlockPos q : BlockPos.betweenClosed(at.offset(-12, -4, -12), at.offset(12, 4, 12))) {
            BlockState s = level.getBlockState(q);
            if (s.is(Blocks.CHEST) || s.is(Blocks.TRAPPED_CHEST) || s.is(Blocks.SPAWNER)) {
                Cue.mark(p, q.immutable());
                level.playSound(null, q, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.45F, 1.45F);
                break;
            }
        }
    }
}
