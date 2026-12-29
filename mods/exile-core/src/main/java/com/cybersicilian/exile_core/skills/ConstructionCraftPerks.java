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
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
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
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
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
import net.neoforged.neoforge.event.level.BlockEvent;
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
            ONE_WAY_KEY = "exile_one_way_pane",
            BUILT_IN_KEY = "exile_built_ins";
    // Old redstone lamps lack a block entity. Never share their coordinates across levels.
    private static final Map<ServerLevel, Set<Long>> LEGACY_LAMPS = new WeakHashMap<>();

    private ConstructionCraftPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(ConstructionCraftPerks::onBlockUse);
        NeoForge.EVENT_BUS.addListener(ConstructionCraftPerks::onStacked);
        NeoForge.EVENT_BUS.addListener(ConstructionCraftPerks::onPlace);
        NeoForge.EVENT_BUS.addListener(ConstructionCraftPerks::onDrops);
        NeoForge.EVENT_BUS.addListener(ConstructionCraftPerks::onTick);
    }

    /** Master Builder: builds a bespoke masterwork furniture piece from carpentry parts. */
    public static ItemStack makeMasterwork() {
        ItemStack piece = new ItemStack(Items.BOOKSHELF);
        piece.set(DataComponents.ITEM_NAME, Component.translatable("exile_core.item_name.masterwork_furniture"));
        CustomData.update(DataComponents.CUSTOM_DATA, piece, tag -> tag.putBoolean(MASTERWORK_KEY, true));
        return piece;
    }

    public static boolean isMasterwork(ItemStack stack) {
        return !stack.isEmpty() && stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(MASTERWORK_KEY);
    }

    /** One-Way Pane: silvers a glass pane so you see out while nobody sees in. */
    public static ItemStack makeOneWayPane(int count) {
        ItemStack pane = new ItemStack(Items.TINTED_GLASS, Math.max(1, count));
        pane.set(DataComponents.ITEM_NAME, Component.translatable("exile_core.item_name.one_way_pane"));
        CustomData.update(DataComponents.CUSTOM_DATA, pane, tag -> tag.putBoolean(ONE_WAY_KEY, true));
        return pane;
    }

    public static boolean isOneWayPane(ItemStack stack) {
        return !stack.isEmpty() && stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(ONE_WAY_KEY);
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
        String wood = path.endsWith("_planks") ? path.substring(0, path.length() - "_planks".length()) : "oak";
        return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.fromNamespaceAndPath(id.getNamespace(), wood + "_stairs"))
                .orElse(Blocks.OAK_STAIRS);
    }

    /** Built-ins, Mouldings, Master Builder, Arches, Murder Holes, and Lamplighter block interactions. */
    private static void onBlockUse(PlayerInteractEvent.RightClickBlock e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p)
                || !p.isSecondaryUseActive() || !NicheActs.real(p)) return;
        ServerLevel level = p.serverLevel();
        BlockPos pos = e.getPos();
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
            if (!p.getAbilities().instabuild) held.shrink(1);
            level.setBlockAndUpdate(pos, cupboard);
            p.getPersistentData().putBoolean(BUILT_IN_KEY, true);
            level.playSound(null, pos, SoundEvents.BARREL_CLOSE, SoundSource.BLOCKS, 0.8F, 1.1F);
            ExileXp.awardFirst(p, Skill.CONSTRUCTION, 4.0, "built_ins");
            return;
        }

        // 2. Mouldings: sneak-use an axe on placed wooden planks to carve decorative moulding stairs in place
        if (state.is(BlockTags.PLANKS) && held.is(ItemTags.AXES) && ExileSkills.has(p, MOULDINGS)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            Block moulding = mouldingFor(state);
            level.setBlockAndUpdate(pos, moulding.defaultBlockState());
            level.playSound(null, pos, SoundEvents.WOOD_BREAK, SoundSource.BLOCKS, 0.7F, 1.3F);
            ExileXp.awardFirst(p, Skill.CONSTRUCTION, 3.0, "mouldings:" + BuiltInRegistries.BLOCK.getKey(moulding));
            return;
        }

        // 3. Master Builder: sneak-use planks on a crafting table / carpentry bench to assemble a Masterwork Piece
        if (held.is(ItemTags.PLANKS) && (state.is(Blocks.CRAFTING_TABLE)
                || BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath().contains("carpentry"))
                && ExileSkills.has(p, MASTER_BUILDER)) {
            if (held.getCount() >= 4) {
                e.setCanceled(true);
                e.setCancellationResult(InteractionResult.SUCCESS);
                if (!p.getAbilities().instabuild) held.shrink(4);
                ItemStack piece = makeMasterwork();
                if (!p.getInventory().add(piece)) p.drop(piece, false);
                Cue.done(level, pos);
                ExileXp.awardFirst(p, Skill.CONSTRUCTION, 6.0, "master_builder");
                return;
            }
        }

        // 4. Arches: sneak-use stone/stone bricks on the side of an elevated stone block to span a 3-block arch
        if (held.is(ItemTags.STONE_CRAFTING_MATERIALS) && held.getCount() >= 3
                && (state.is(BlockTags.STONE_BRICKS) || state.is(Blocks.STONE) || state.is(Blocks.COBBLESTONE))
                && ExileSkills.has(p, ARCHES)) {
            Direction face = e.getFace();
            if (face != null && face.getAxis().isHorizontal()) {
                int spanned = 0;
                for (int i = 1; i <= 3; i++) {
                    BlockPos span = pos.relative(face, i);
                    if (level.getBlockState(span).isAir()) {
                        level.setBlockAndUpdate(span, Blocks.STONE_BRICKS.defaultBlockState());
                        spanned++;
                    }
                }
                if (spanned > 0) {
                    e.setCanceled(true);
                    e.setCancellationResult(InteractionResult.SUCCESS);
                    if (!p.getAbilities().instabuild) held.shrink(spanned);
                    level.playSound(null, pos, SoundEvents.STONE_PLACE, SoundSource.BLOCKS, 0.9F, 1.0F);
                    ExileXp.awardFirst(p, Skill.CONSTRUCTION, 4.0, "arches");
                    return;
                }
            }
        }

        // 5. Murder Holes: sneak-use a pickaxe on a stone brick wall block to carve a defensive firing slit
        if (held.is(ItemTags.PICKAXES) && (state.is(BlockTags.STONE_BRICKS) || state.is(Blocks.COBBLESTONE))
                && ExileSkills.has(p, MURDER_HOLES)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            level.setBlockAndUpdate(pos, Blocks.IRON_BARS.defaultBlockState());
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
        if (base.isEmpty() || carried.isEmpty()) return;

        // 1. One-Way Pane: silver/iron nugget onto glass pane -> silvered one-way pane
        if (base.is(Items.GLASS_PANE) && (carried.is(Tags.Items.NUGGETS_IRON)
                || BuiltInRegistries.ITEM.getKey(carried.getItem()).getPath().contains("silver"))
                && ExileSkills.has(p, ONE_WAY_PANE)) {
            e.setCanceled(true);
            int n = Math.min(4, base.getCount());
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
        if ((base.is(Items.GLASS) || base.is(Items.GLASS_PANE)) && carried.getItem() instanceof DyeItem dye
                && ExileSkills.has(p, STAINED_GLASS)) {
            e.setCanceled(true);
            int n = Math.min(8, base.getCount());
            boolean isPane = base.is(Items.GLASS_PANE);
            base.shrink(n);
            if (!p.getAbilities().instabuild) carried.shrink(1);
            ItemStack tinted = new ItemStack(stainedGlassFor(dye.getDyeColor(), isPane), n);
            if (!p.getInventory().add(tinted)) p.drop(tinted, false);
            e.getSlot().setChanged();
            p.level().playSound(null, p.blockPosition(), SoundEvents.DYE_USE, SoundSource.PLAYERS, 0.7F, 1.15F);
            ExileXp.awardFirst(p, Skill.CONSTRUCTION, 3.0, "stained_glass:" + dye.getDyeColor().getName());
        }
    }

    /** Breach Mender: repairing a masonry wall refunds the placed wall block. */
    private static void onPlace(BlockEvent.EntityPlaceEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p) || p.getAbilities().instabuild) return;
        BlockState placed = e.getPlacedBlock();
        if (!placed.is(BlockTags.STONE_BRICKS) && !placed.is(BlockTags.WALLS)) return;
        if (!ExileSkills.has(p, BREACH_MENDER)) return;
        ServerLevel level = p.serverLevel();
        int neighbours = 0;
        for (Direction d : Direction.values()) {
            BlockState n = level.getBlockState(e.getPos().relative(d));
            if (n.is(BlockTags.STONE_BRICKS) || n.is(BlockTags.WALLS)) neighbours++;
        }
        if (neighbours >= 2) {
            ItemStack refund = new ItemStack(placed.getBlock().asItem());
            if (!refund.isEmpty() && !p.getInventory().add(refund)) p.drop(refund, false);
            ExileXp.awardFirst(p, Skill.CONSTRUCTION, 3.0, "breach_mender");
        }
    }

    /** Cullet: breaking glass returns salvage glass cullet instead of losing it completely. */
    private static void onDrops(BlockDropsEvent e) {
        if (!(e.getBreaker() instanceof ServerPlayer p) || !NicheActs.real(p) || !ExileSkills.has(p, CULLET)) return;
        BlockState s = e.getState();
        String path = BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath();
        if (!s.is(Blocks.GLASS) && !s.is(Blocks.GLASS_PANE) && !path.contains("glass")) return;
        if (e.getDrops().isEmpty()) {
            BlockPos pos = e.getPos();
            Item salvage = path.contains("pane") ? Items.GLASS_PANE : Items.GLASS;
            e.getDrops().add(new ItemEntity(e.getLevel(), pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, new ItemStack(salvage)));
            ExileXp.awardFirst(p, Skill.CONSTRUCTION, 2.0, "cullet");
        }
    }

    /** Good Draw (clear fireplace smoke), Bastion (mend cracked walls), Lamplighter (dusk lamps), Grand Hall (resident boon). */
    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % 100 != 61 || !p.isAlive() || !NicheActs.real(p)) return;
        ServerLevel level = p.serverLevel();
        BlockPos origin = p.blockPosition();

        // Good Draw: clear smoke/blindness near a lit fireplace/campfire
        if (ExileSkills.has(p, GOOD_DRAW)) {
            for (BlockPos q : BlockPos.betweenClosed(origin.offset(-6, -2, -6), origin.offset(6, 2, 6))) {
                BlockState s = level.getBlockState(q);
                if (s.is(Blocks.CAMPFIRE) || s.is(Blocks.SOUL_CAMPFIRE)) {
                    if (p.hasEffect(MobEffects.BLINDNESS)) p.removeEffect(MobEffects.BLINDNESS);
                    p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 120, 0, true, false, false));
                    break;
                }
            }
        }

        // Bastion: mend cracked bricks nearby
        if (ExileSkills.has(p, BASTION)) {
            for (BlockPos q : BlockPos.betweenClosed(origin.offset(-8, -2, -8), origin.offset(8, 4, 8))) {
                BlockState s = level.getBlockState(q);
                if (s.is(Blocks.CRACKED_STONE_BRICKS)) {
                    level.setBlockAndUpdate(q, Blocks.STONE_BRICKS.defaultBlockState());
                    level.sendParticles(ParticleTypes.HAPPY_VILLAGER, q.getX() + 0.5, q.getY() + 0.5, q.getZ() + 0.5, 3, 0.2, 0.2, 0.2, 0);
                    break;
                } else if (s.is(Blocks.CRACKED_DEEPSLATE_BRICKS)) {
                    level.setBlockAndUpdate(q, Blocks.DEEPSLATE_BRICKS.defaultBlockState());
                    break;
                }
            }
        }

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

        // Grand Hall: shelter boon inside a large home room
        if (ExileSkills.has(p, GRAND_HALL) && com.cybersicilian.exile_core.house.Houses.inHome(p, origin)) {
            p.addEffect(new MobEffectInstance(MobEffects.SATURATION, 40, 0, true, false, false));
        }
    }
}
