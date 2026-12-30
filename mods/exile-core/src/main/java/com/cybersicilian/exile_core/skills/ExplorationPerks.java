package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.NicheActs;
import java.util.Comparator;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.item.component.MapDecorations;
import net.minecraft.world.level.saveddata.maps.MapDecorationTypes;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.ItemStackedOnOtherEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Map annotations travel with the filled map. Personal and party waypoints are separate, in FieldWays.
 * A normal use charts a summit while crouching records a local survey.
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

    static final String CONTOUR_KEY = "exile_contour_y", HABITATS_KEY = "exile_habitats";
    private static final String HEIGHT_MARK = "exile:height", HABITAT_MARK = "exile:habitat";

    private ExplorationPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(ExplorationPerks::onTooltip);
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

    /** Contour: stamps elevation contour band (rounded to 8-block steps) onto a map item. */
    public static int stampContour(ItemStack map, int y) {
        int band = Math.floorDiv(y, 8) * 8;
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

    private static void onTooltip(ItemTooltipEvent event) {
        if (!event.getItemStack().is(Items.FILLED_MAP)) return;
        var tag = PerkAction.tag(event.getItemStack());
        if (tag.contains(CONTOUR_KEY)) {
            int band = tag.getInt(CONTOUR_KEY);
            event.getToolTip().add(Component.literal("▲ Y " + band + "–" + (band + 7)));
        }
        if (tag.contains(HABITATS_KEY)) event.getToolTip().add(Component.literal("◆ " + tag.getString(HABITATS_KEY)));
    }

    /** Keep only the last mark of each kind on the sheet. Do not modify blank maps or hijack map creation. */
    private static void onItemUse(PlayerInteractEvent.RightClickItem e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p)
                || !p.isSecondaryUseActive() || !NicheActs.real(p)) return;
        ItemStack held = e.getItemStack();
        if (!held.is(Items.FILLED_MAP)) return;
        ServerLevel level = p.serverLevel();
        var sheet = MapItem.getSavedData(held, level);
        if (sheet == null || !ChartPerks.covers(sheet, level, p.blockPosition())) return;
        boolean acted = false;
        if (ExileSkills.has(p, CONTOUR)) {
            int band = stampContour(held, p.getBlockY());
            MapItemSavedData.addTargetDecoration(held, p.blockPosition(), HEIGHT_MARK, MapDecorationTypes.BLUE_MARKER);
            sheet.addDecoration(MapDecorationTypes.BLUE_MARKER, level, HEIGHT_MARK, p.getBlockX(), p.getBlockZ(),
                    180, Component.literal("Y " + band + "–" + (band + 7)));
            p.displayClientMessage(Component.literal("▲ Y " + band + "–" + (band + 7)), true);
            ExileXp.awardFirst(p, Skill.EXPLORATION, 3.0, "contour:" + band);
            acted = true;
        }
        if (ExileSkills.has(p, NATURALIST)) {
            var animal = level.getEntitiesOfClass(Animal.class, p.getBoundingBox().inflate(24), a -> a.isAlive()
                    && !a.isLeashed() && !a.isPassenger() && ChartPerks.covers(sheet, level, a.blockPosition()))
                    .stream().min(Comparator.comparingDouble(a -> a.distanceToSqr(p))).orElse(null);
            if (animal != null) {
                var pos = animal.blockPosition();
                String biome = level.getBiome(pos).unwrapKey().map(k -> k.location().getPath()).orElse("wild");
                String species = animal.getType().getDescription().getString();
                String habitat = species + " · " + biome.replace('_', ' ');
                CustomData.update(DataComponents.CUSTOM_DATA, held, tag -> tag.putString(HABITATS_KEY, habitat));
                MapItemSavedData.addTargetDecoration(held, pos, HABITAT_MARK, MapDecorationTypes.RED_MARKER);
                sheet.addDecoration(MapDecorationTypes.RED_MARKER, level, HABITAT_MARK, pos.getX(), pos.getZ(),
                        180, Component.literal(habitat));
                Cue.mark(p, pos);
                ExileXp.awardFirst(p, Skill.EXPLORATION, 4.0, "habitat:" + PerkAction.kind(animal) + ":" + biome);
                acted = true;
            }
        }
        if (acted) {
            p.playNotifySound(SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, SoundSource.PLAYERS, 0.6F, 1.15F);
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
        }
    }

    /** Read existing destinations such as a treasure cross or a surveyor's sighting, even from off the sheet. */
    static boolean bearing(PerkAction c) {
        var sheet = MapItem.getSavedData(c.h, c.l);
        if (sheet == null || !sheet.dimension.equals(c.l.dimension())) return false;
        var target = c.h.getOrDefault(DataComponents.MAP_DECORATIONS, MapDecorations.EMPTY).decorations()
                .entrySet().stream().filter(e -> !e.getKey().equals(HEIGHT_MARK) && !e.getKey().equals(HABITAT_MARK))
                .map(e -> BlockPos.containing(e.getValue().x(), c.p.getY(), e.getValue().z()))
                .min(Comparator.comparingDouble(b -> b.distSqr(c.p.blockPosition())));
        var destination = target.orElseGet(() -> new BlockPos(sheet.centerX, c.p.getBlockY(), sheet.centerZ));
        NavigationPerks.lead(c.p, destination, 1200);
        int distance = (int) Math.round(Math.sqrt(destination.distSqr(c.p.blockPosition())));
        return c.say((target.isPresent() ? "✕ " : "◎ ") + distance + " m");
    }

    /** One private sound at the nearest concealed cache, only while deliberately listening. */
    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % 60 != 31 || !p.isAlive()
                || !p.isCrouching() || !NicheActs.real(p) || !ExileSkills.has(p, ECHO_RUNNER)) return;
        if (!p.getMainHandItem().is(Items.FILLED_MAP) && !p.getOffhandItem().is(Items.FILLED_MAP)) return;
        ServerLevel level = p.serverLevel();
        BlockPos at = p.blockPosition();
        for (BlockPos q : BlockSense.near(level, at, 12,
                s -> s.is(Blocks.CHEST) || s.is(Blocks.TRAPPED_CHEST) || s.is(Blocks.SPAWNER), 16)) {
            var hit = level.clip(new net.minecraft.world.level.ClipContext(p.getEyePosition(), q.getCenter(),
                    net.minecraft.world.level.ClipContext.Block.COLLIDER,
                    net.minecraft.world.level.ClipContext.Fluid.NONE, p));
            if (hit.getType() != net.minecraft.world.phys.HitResult.Type.BLOCK || hit.getBlockPos().equals(q)) continue;
            boolean danger = !level.getBlockState(q).is(Blocks.CHEST);
            Cue.show(p, hit.getBlockPos(), new ItemStack(danger ? Items.TRIPWIRE_HOOK : Items.CHEST));
            p.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.45F, danger ? 0.65F : 1.45F);
            break;
        }
    }
}
