package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.sky.LocalSky;
import com.cybersicilian.exile_core.wiring.DuskLamps;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.StainedGlassBlock;
import net.minecraft.world.level.block.StainedGlassPaneBlock;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Half;
import com.cybersicilian.exile_core.crafting.CraftingStumpBlock;
import com.cybersicilian.exile_core.crafting.StationKind;
import com.cybersicilian.exile_core.gear.BrokenGear;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.ItemStackedOnOtherEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Construction's remaining 13 Make perks (#1819 Wave 6 — finishes Construction to 100% live):
 * Built-ins, Mouldings, Master Builder, Good Draw, Arches, Murder Holes, Breach Mender,
 * Bastion, Cullet, One-Way Pane, Stained Glass, Lamplighter, and Grand Hall.
 */
public final class ConstructionCraftPerks {
    public static final String BUILT_INS = "construction.built_ins",
            MOULDINGS = "construction.mouldings",
            MASTER_BUILDER = "construction.master_builder",
            GOOD_DRAW = "construction.good_draw",
            ARCHES = "construction.arches",
            MURDER_HOLES = "construction.murder_holes",
            BREACH_MENDER = "construction.breach_mender",
            BASTION = "construction.bastion",
            CULLET = "construction.cullet",
            ONE_WAY_PANE = "construction.one_way_pane",
            STAINED_GLASS = "construction.stained_glass",
            LAMPLIGHTER = "construction.lamplighter",
            GRAND_HALL = "construction.grand_hall";

    static final String MASTERWORK_KEY = "exile_masterwork_piece",
            ONE_WAY_KEY = "exile_one_way_pane";
    // Old redstone lamps lack a block entity. Never share their coordinates across levels.
    private static final Map<ServerLevel, Set<Long>> LEGACY_LAMPS = new WeakHashMap<>();

    private ConstructionCraftPerks() {}

    public static void init() {
        BuiltWork.init();
        NeoForge.EVENT_BUS.addListener(ConstructionCraftPerks::onBlockUse);
        NeoForge.EVENT_BUS.addListener(ConstructionCraftPerks::onStacked);
        NeoForge.EVENT_BUS.addListener(ConstructionCraftPerks::onDrops);
        NeoForge.EVENT_BUS.addListener(ConstructionCraftPerks::onTick);
    }

    /** Master Builder: builds a bespoke masterwork furniture piece from carpentry parts. */
    static ItemStack masterwork(ItemStack piece) {
        CustomData.update(DataComponents.CUSTOM_DATA, piece, tag -> tag.putBoolean(MASTERWORK_KEY, true));
        return piece;
    }

    public static boolean isMasterwork(ItemStack stack) {
        return !stack.isEmpty() && stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(MASTERWORK_KEY);
    }

    /** One-Way Pane: silvers a glass pane so you see out while nobody sees in. */
    public static ItemStack makeOneWayPane(int count) {
        ItemStack pane = new ItemStack(FieldGear.SILVERED.get(), Math.max(1, count));
        pane.set(DataComponents.ITEM_NAME, Component.translatable("exile_core.item_name.one_way_pane"));
        CustomData.update(DataComponents.CUSTOM_DATA, pane, tag -> tag.putBoolean(ONE_WAY_KEY, true));
        return pane;
    }

    public static boolean isOneWayPane(ItemStack stack) {
        return stack.is(FieldGear.SILVERED.get()) || !stack.isEmpty()
                && stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(ONE_WAY_KEY);
    }

    /** Grand Hall: true when a built hall's interior volume qualifies as a communal Grand Hall. */
    public static boolean isGrandHall(int interiorVolume) {
        return interiorVolume >= 200;
    }

    /** Stained Glass: resolves matching stained glass or pane item for a dye colour. */
    public static Item stainedGlassFor(DyeColor color, boolean pane) {
        String name = color.getName() + (pane ? "_stained_glass_pane" : "_stained_glass");
        return BuiltInRegistries.ITEM.getOptional(ResourceLocation.withDefaultNamespace(name))
                .orElse(pane ? Items.GLASS_PANE : Items.GLASS);
    }

    /** Mouldings: resolves matching stairs/moulding block for a wooden plank block. */
    public static Block mouldingFor(BlockState plankState) {
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(plankState.getBlock());
        String path = id.getPath();
        if (!path.endsWith("_planks")) return Blocks.AIR;
        String wood = path.substring(0, path.length() - "_planks".length());
        return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.fromNamespaceAndPath(id.getNamespace(), wood + "_stairs"))
                .orElse(Blocks.AIR);
    }

    /** Built-ins, Mouldings, Master Builder, Arches, Murder Holes, and Lamplighter block interactions. */
    private static void onBlockUse(PlayerInteractEvent.RightClickBlock e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p)
                || !p.isSecondaryUseActive() || !NicheActs.real(p)) return;
        ServerLevel level = p.serverLevel();
        BlockPos pos = e.getPos();
        if (!BuilderPlans.mayEdit(p,pos))return;
        BlockState state = level.getBlockState(pos);
        ItemStack held = p.getMainHandItem();

        // 1. Built-ins: sneak-use a chest/barrel into a bookshelf/plank wall to build a recessed built-in cupboard
        if ((held.is(net.neoforged.neoforge.common.Tags.Items.CHESTS_WOODEN) || held.is(net.neoforged.neoforge.common.Tags.Items.BARRELS_WOODEN))
                && (state.is(Blocks.BOOKSHELF) || state.is(BlockTags.PLANKS)) && ExileSkills.has(p, BUILT_INS)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            // the cupboard is the store that went in (the pack's own chest or barrel, #3437)
            BlockState cupboard = held.getItem() instanceof net.minecraft.world.item.BlockItem bi
                    && bi.getBlock() instanceof com.cybersicilian.exile_core.storage.StorageBoxBlock
                    ? bi.getBlock().defaultBlockState()
                    : com.cybersicilian.exile_core.storage.StorageRegistry.BARRELS.get("oak").get().defaultBlockState();
            if(held.has(DataComponents.BLOCK_ENTITY_DATA) || held.has(DataComponents.CONTAINER)
                    || held.has(DataComponents.CONTAINER_LOOT) || level.getBlockEntity(pos)!=null)return;
            if(!level.setBlockAndUpdate(pos,cupboard))return;
            var store=level.getBlockEntity(pos);
            if(store!=null)store.applyComponentsFromItemStack(held);
            BuiltWork.cupboard(level,pos);
            if (!p.getAbilities().instabuild) held.shrink(1);
            level.playSound(null, pos, SoundEvents.BARREL_CLOSE, SoundSource.BLOCKS, 0.8F, 1.1F);
            ExileXp.awardFirst(p, Skill.CONSTRUCTION, 4.0, "built_ins");
            return;
        }

        // 2. Mouldings: sneak-use an axe on placed wooden planks to carve decorative moulding stairs in place
        if (state.is(BlockTags.PLANKS) && held.is(ItemTags.AXES) && ExileSkills.has(p, MOULDINGS)) {
            Block moulding = mouldingFor(state);
            if (moulding == Blocks.AIR || BrokenGear.isBroken(held) || level.getBlockEntity(pos) != null) return;
            var profile = moulding.defaultBlockState();
            if (!profile.hasProperty(BlockStateProperties.HORIZONTAL_FACING) || !profile.hasProperty(BlockStateProperties.HALF)) return;
            var half = e.getHitVec().getLocation().y - pos.getY() > .5 ? Half.TOP : Half.BOTTOM;
            profile = profile.setValue(BlockStateProperties.HORIZONTAL_FACING, p.getDirection())
                    .setValue(BlockStateProperties.HALF, half);
            if (!level.setBlockAndUpdate(pos, profile)) return;
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            held.hurtAndBreak(1, p, net.minecraft.world.entity.EquipmentSlot.MAINHAND);
            level.playSound(null, pos, SoundEvents.WOOD_BREAK, SoundSource.BLOCKS, 0.7F, 1.3F);
            ExileXp.awardFirst(p, Skill.CONSTRUCTION, 3.0, "mouldings:" + BuiltInRegistries.BLOCK.getKey(moulding));
            return;
        }

        // The boards choose the wood and the off-hand part chooses the piece.
        if (held.is(ItemTags.PLANKS) && (state.is(Blocks.CRAFTING_TABLE)
                || (e.getFace().getAxis().isHorizontal() && CraftingStumpBlock.kind(state) == StationKind.WORKBENCH)
                || BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath().contains("carpentry"))) {
            var part = p.getOffhandItem();
            boolean master = ExileSkills.has(p, MASTER_BUILDER);
            int boards = master ? 3 : 4;
            if (held.getCount() < boards || !HandCosts.stock(held) || !HandCosts.stock(part)) return;
            var piece = BuilderPlans.furniture(held, part, master);
            if (piece.isEmpty()) return;
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            held.consume(boards, p);
            part.consume(1, p);
            PerkAction.give(p, piece);
            Cue.done(level, pos);
            ExileXp.awardFirst(p, Skill.CONSTRUCTION, 6.0, "master_builder");
            return;
        }

        if (BuilderPlans.stone(state) && ExileSkills.has(p, ARCHES) && BuilderPlans.span(p,pos,e.getFace(),held)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            level.playSound(null,pos,SoundEvents.STONE_PLACE,SoundSource.BLOCKS,.9f,1);
            ExileXp.awardFirst(p,Skill.CONSTRUCTION,4,"arches");
            return;
        }

        // A closed shutter is solid masonry. An open one leaves crouching eye height clear.
        if (held.is(ItemTags.PICKAXES) && !BrokenGear.isBroken(held) && ExileSkills.has(p, MURDER_HOLES)
                && BuiltWork.shutter(level, pos, state)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            held.hurtAndBreak(1, p, net.minecraft.world.entity.EquipmentSlot.MAINHAND);
            level.playSound(null, pos, SoundEvents.STONE_BREAK, SoundSource.BLOCKS, 0.8F, 1.1F);
            ExileXp.awardFirst(p, Skill.CONSTRUCTION, 4.0, "murder_holes");
            return;
        }

        // 6. A clock sets local dusk control without bypassing the lamp's own FE draw.
        if (held.is(Items.CLOCK) && DuskLamps.supports(state) && ExileSkills.has(p, LAMPLIGHTER)
                && p.mayBuild() && level.mayInteract(p, pos)) {
            BlockEntity lamp = level.getBlockEntity(pos);
            if (lamp == null) return;
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            boolean enabled = DuskLamps.toggle(lamp);
            Cue.glance(p, pos, Cue.Gauge.TIME, enabled ? 1 : 0, held.copyWithCount(1));
            if (enabled) ExileXp.awardFirst(p, Skill.CONSTRUCTION, 4.0, "lamplighter");
            return;
        }
        // Preserve the previous interaction for found redstone lamps.
        if ((held.is(Items.CLOCK) || held.is(Items.REDSTONE)) && state.is(Blocks.REDSTONE_LAMP)
                && ExileSkills.has(p, LAMPLIGHTER)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            Set<Long> legacy = LEGACY_LAMPS.computeIfAbsent(level, ignored -> new HashSet<>());
            if (legacy.size() >= 256 || !legacy.add(pos.asLong())) return;
            if (!p.getAbilities().instabuild && held.is(Items.REDSTONE)) held.shrink(1);
            boolean dusk = LocalSky.isNightAt(level, pos);
            level.setBlockAndUpdate(pos, state.setValue(RedstoneLampBlock.LIT, dusk));
            Cue.done(level, pos);
            ExileXp.awardFirst(p, Skill.CONSTRUCTION, 4.0, "lamplighter");
        }
    }

    /** One-Way Pane (silver/iron nugget onto glass pane) and Stained Glass (dye onto glass/pane). */
    private static void onStacked(ItemStackedOnOtherEvent e) {
        if (!(e.getPlayer() instanceof ServerPlayer p) || e.getClickAction() != ClickAction.SECONDARY
                || !NicheActs.real(p) || !e.getSlot().allowModification(p)) return;
        ItemStack base = e.getStackedOnItem();
        ItemStack carried = e.getCarriedItem();
        if (!HandCosts.stock(base) || !HandCosts.stock(carried) || base.has(DataComponents.BLOCK_ENTITY_DATA)) return;

        // 1. One-Way Pane: silver/iron nugget onto glass pane -> silvered one-way pane
        if (base.is(Items.GLASS_PANE) && (carried.is(Tags.Items.NUGGETS_IRON)
                || BuiltInRegistries.ITEM.getKey(carried.getItem()).getPath().matches("silver_(nugget|ingot|dust|foil)"))) {
            e.setCanceled(true);
            int n = HandCosts.batch(p, base, ONE_WAY_PANE, 4);
            base.shrink(n);
            if (!p.getAbilities().instabuild) carried.shrink(1);
            ItemStack out = makeOneWayPane(n);
            if (!p.getInventory().add(out)) p.drop(out, false);
            e.getSlot().setChanged();
            p.level().playSound(null, p.blockPosition(), SoundEvents.GLASS_PLACE, SoundSource.PLAYERS, 0.7F, 1.3F);
            ExileXp.awardFirst(p, Skill.CONSTRUCTION, 4.0, "one_way_pane");
            return;
        }

        // 2. Stained Glass: dye onto glass or glass pane -> direct stained glass
        boolean pane = base.is(Items.GLASS_PANE) || Block.byItem(base.getItem()) instanceof StainedGlassPaneBlock;
        if ((pane || base.is(Items.GLASS) || Block.byItem(base.getItem()) instanceof StainedGlassBlock)
                && carried.getItem() instanceof DyeItem dye) {
            Item colour = stainedGlassFor(dye.getDyeColor(), pane);
            if (base.is(colour)) return;
            e.setCanceled(true);
            int n = HandCosts.batch(p, base, STAINED_GLASS, 8);
            base.shrink(n);
            if (!p.getAbilities().instabuild) carried.shrink(1);
            ItemStack tinted = new ItemStack(colour, n);
            if (!p.getInventory().add(tinted)) p.drop(tinted, false);
            e.getSlot().setChanged();
            p.level().playSound(null, p.blockPosition(), SoundEvents.DYE_USE, SoundSource.PLAYERS, 0.7F, 1.15F);
            ExileXp.awardFirst(p, Skill.CONSTRUCTION, 3.0, "stained_glass:" + dye.getDyeColor().getName());
        }
    }

    /** Cullet: breaking glass returns salvage glass cullet instead of losing it completely. */
    private static void onDrops(BlockDropsEvent e) {
        if (!(e.getBreaker() instanceof ServerPlayer p) || !NicheActs.real(p) || !ExileSkills.has(p, CULLET)) return;
        BlockState s = e.getState();
        boolean pane = s.is(Blocks.GLASS_PANE) || s.getBlock() instanceof StainedGlassPaneBlock;
        if (!pane && !s.is(Blocks.GLASS) && !(s.getBlock() instanceof StainedGlassBlock)) return;
        if (e.getDrops().isEmpty() && !p.getAbilities().instabuild) {
            BlockPos pos = e.getPos();
            Item salvage = pane ? Items.GLASS_PANE : Items.GLASS;
            e.getDrops().add(new ItemEntity(e.getLevel(), pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, new ItemStack(salvage)));
            ExileXp.awardFirst(p, Skill.CONSTRUCTION, 2.0, "cullet");
        }
    }

    /** Toggle legacy dusk lamps while their owner is nearby. */
    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % 100 != 61 || !p.isAlive() || !NicheActs.real(p)) return;
        ServerLevel level = p.serverLevel();
        BlockPos origin = p.blockPosition();

        // Lamplighter: toggle wired dusk lamps near player
        Set<Long> legacy = LEGACY_LAMPS.get(level);
        if (legacy != null && ExileSkills.has(p, LAMPLIGHTER)) {
            for (var lamps = legacy.iterator(); lamps.hasNext();) {
                BlockPos lp = BlockPos.of(lamps.next());
                if (lp.distSqr(origin) > 1024 || !level.isLoaded(lp)) continue;
                BlockState ls = level.getBlockState(lp);
                if (!ls.is(Blocks.REDSTONE_LAMP)) {
                    lamps.remove();
                    continue;
                }
                boolean night = LocalSky.isNightAt(level, lp);
                if (ls.getValue(RedstoneLampBlock.LIT) != night) {
                    level.setBlockAndUpdate(lp, ls.setValue(RedstoneLampBlock.LIT, night));
                }
            }
        }

    }
}
