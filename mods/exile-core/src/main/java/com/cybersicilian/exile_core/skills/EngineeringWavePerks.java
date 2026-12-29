package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.compat.DriveReadings;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.NicheActs;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.event.ItemStackedOnOtherEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Engineering's machine and workshop perks (#1819):
 * Shear Pin, Freewheel, Hand Crank, Tolerances, Clockmaker, Hot Work, Logic, Substations,
 * Stencils, Colour Code, Belt Sense, Dual Patterns, Blueprints, and Factory Mind.
 */
public final class EngineeringWavePerks {
    public static final String SHEAR_PIN = "engineering.shear_pin",
            FREEWHEEL = "engineering.freewheel",
            HAND_CRANK = "engineering.hand_crank",
            TOLERANCES = "engineering.tolerances",
            CLOCKMAKER = "engineering.clockmaker",
            HOT_WORK = "engineering.hot_work",
            LOGIC = "engineering.logic",
            SUBSTATIONS = "engineering.substations",
            STENCILS = "engineering.stencils",
            COLOUR_CODE = "engineering.colour_code",
            BELT_SENSE = "engineering.belt_sense",
            DUAL_PATTERNS = "engineering.dual_patterns",
            BLUEPRINTS = "engineering.blueprints",
            FACTORY_MIND = "engineering.factory_mind";

    static final String AUTOMATON_KEY = "exile_clockwork_automaton",
            BLUEPRINT_KEY = "exile_machine_blueprint",
            TOLERANCE_KEY = "exile_tight_tolerance";

    private static final Set<Long> DUAL_ASSEMBLERS = new HashSet<>();
    private static final Map<Long, DyeColor> CONDUIT_COLOURS = new HashMap<>();
    private static final Map<Long, String> STENCIL_LABELS = new HashMap<>();
    private static final Map<UUID, BlockPos> PENDING_SUBSTATION = new HashMap<>();
    private static final Map<Long, Long> SUBSTATION_LINKS = new HashMap<>();

    private EngineeringWavePerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(EngineeringWavePerks::onBlockUse);
        NeoForge.EVENT_BUS.addListener(EngineeringWavePerks::onItemUse);
        NeoForge.EVENT_BUS.addListener(EngineeringWavePerks::onStacked);
        NeoForge.EVENT_BUS.addListener(EngineeringWavePerks::onShockDamage);
        NeoForge.EVENT_BUS.addListener(EngineeringWavePerks::onTick);
    }

    /** Clockmaker: crafts a single-task wind-up Clockwork Automaton. */
    public static ItemStack makeAutomaton() {
        ItemStack bot = new ItemStack(Items.CLOCK);
        bot.set(DataComponents.ITEM_NAME, Component.translatable("exile_core.item_name.clockwork_automaton"));
        CustomData.update(DataComponents.CUSTOM_DATA, bot, tag -> tag.putBoolean(AUTOMATON_KEY, true));
        return bot;
    }

    public static boolean isAutomaton(ItemStack stack) {
        return !stack.isEmpty() && stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(AUTOMATON_KEY);
    }

    /** Blueprints: captures a machine room layout into a reusable Machine Blueprint. */
    public static ItemStack makeBlueprint(BlockPos origin, int machineCount) {
        ItemStack bp = new ItemStack(Items.PAPER);
        bp.set(DataComponents.ITEM_NAME, Component.translatable("exile_core.item_name.machine_blueprint"));
        CustomData.update(DataComponents.CUSTOM_DATA, bp, tag -> {
            tag.putLong(BLUEPRINT_KEY, origin.asLong());
            tag.putInt("machines", machineCount);
        });
        return bp;
    }

    public static boolean isBlueprint(ItemStack stack) {
        return !stack.isEmpty() && stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(BLUEPRINT_KEY);
    }

    public static boolean hasDualPattern(BlockPos pos) { return DUAL_ASSEMBLERS.contains(pos.asLong()); }
    public static DyeColor conduitColour(BlockPos pos) { return CONDUIT_COLOURS.get(pos.asLong()); }
    public static boolean hasFactoryMind(ServerPlayer p) { return NicheActs.real(p) && ExileSkills.has(p, FACTORY_MIND); }

    /** Tolerances: precision bonus (+15%) for mechanical crafters built/run by {@code p}. */
    public static double toleranceBonus(ServerPlayer p) {
        return NicheActs.real(p) && ExileSkills.has(p, TOLERANCES) ? 0.15 : 0.0;
    }

    static boolean isConduit(BlockState s) {
        if (s.is(Blocks.DROPPER)) return true;
        String path = BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath();
        return path.contains("belt") || path.contains("pipe") || path.contains("chute") || path.endsWith("_funnel") || path.contains("conduit") || path.contains("cable");
    }

    static boolean isMachine(BlockState s) {
        if (s.is(Blocks.CRAFTER) || s.is(Blocks.FURNACE) || s.is(Blocks.BLAST_FURNACE)
                || s.is(Blocks.SMOKER) || s.is(Blocks.DISPENSER) || s.is(Blocks.PISTON)) return true;
        String path = BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath();
        return path.contains("press") || path.contains("mixer") || path.contains("mill") || path.contains("crusher")
                || path.contains("crafter") || path.contains("assembler") || path.contains("motor") || path.contains("generator");
    }

    static boolean isTransformer(BlockState s) {
        if (s.is(Blocks.COPPER_BLOCK) || s.is(Blocks.LIGHTNING_ROD)) return true;
        String path = BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath();
        return path.contains("transformer") || path.contains("substation") || path.contains("coil") || path.contains("accumulator");
    }

    /** Inspect the installed part. Create Connected alone handles overloads and transmission. */
    static boolean inspectDrive(ServerPlayer p, ServerLevel level, BlockPos pos, BlockState state) {
        var id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        if (!id.getNamespace().equals("create_connected")) return false;
        boolean clutch = id.getPath().equals("freewheel_clutch");
        if (!clutch && !id.getPath().equals("shear_pin")) return false;
        if (!ExileSkills.has(p, clutch ? FREEWHEEL : SHEAR_PIN)
                || !(level.getBlockEntity(pos) instanceof DriveReadings drive)) return false;
        boolean uncoupled = false;
        if (clutch) {
            if (!(state.getBlock().getStateDefinition().getProperty("uncoupled") instanceof BooleanProperty setting))
                return false;
            uncoupled = state.getValue(setting);
        }
        Component message = switch (drive.exile$reading(clutch, uncoupled)) {
            case IDLE -> Component.translatable("exile_core.drive.idle");
            case OVERLOADED -> Component.translatable("exile_core.drive.overloaded");
            case RESERVE -> Component.translatable("exile_core.drive.reserve", drive.exile$spare());
            case BLOCKED -> Component.translatable("exile_core.drive.blocked");
            case PASSING -> Component.translatable("exile_core.drive.passing", Math.abs(drive.exile$speed()));
        };
        p.displayClientMessage(message, true);
        return true;
    }

    /** Block interactions for all Mechanic, Electrician, and Architect Engineering perks. */
    private static void onBlockUse(PlayerInteractEvent.RightClickBlock e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p)
                || !p.isSecondaryUseActive() || !NicheActs.real(p)) return;
        ServerLevel level = p.serverLevel();
        BlockPos pos = e.getPos();
        BlockState state = level.getBlockState(pos);
        ItemStack held = p.getMainHandItem();

        // 1. Hand Crank & Belt Sense (bare-handed crouch)
        if (held.isEmpty()) {
            if (p.getOffhandItem().isEmpty() && inspectDrive(p, level, pos, state)) {
                e.setCanceled(true);
                e.setCancellationResult(InteractionResult.SUCCESS);
                return;
            }
            if (isConduit(state) && ExileSkills.has(p, BELT_SENSE)) {
                e.setCanceled(true);
                e.setCancellationResult(InteractionResult.SUCCESS);
                Cue.burst(level, pos.getCenter().add(0, 0.3, 0), SoundEvents.AMETHYST_BLOCK_CHIME, 0.5F, 1.35F, ParticleTypes.END_ROD, 4);
                ExileXp.awardFirst(p, Skill.ENGINEERING, 2.0, "belt_sense:" + pos.asLong());
                return;
            }
            IEnergyStorage es = level.getCapability(Capabilities.EnergyStorage.BLOCK, pos, e.getFace());
            if ((es != null || isMachine(state)) && ExileSkills.has(p, HAND_CRANK)) {
                e.setCanceled(true);
                e.setCancellationResult(InteractionResult.SUCCESS);
                if (es != null && es.canReceive()) es.receiveEnergy(500, false);
                level.playSound(null, pos, SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 0.6F, 1.2F);
                ExileXp.awardFirst(p, Skill.ENGINEERING, 3.0, "hand_crank:" + pos.asLong());
                return;
            }
            return;
        }

        // 2. Colour Code: dye on a conduit/belt/pipe isolates its colour channel
        if (held.getItem() instanceof DyeItem dye && isConduit(state) && ExileSkills.has(p, COLOUR_CODE)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            CONDUIT_COLOURS.put(pos.asLong(), dye.getDyeColor());
            if (!p.getAbilities().instabuild) held.shrink(1);
            level.playSound(null, pos, SoundEvents.DYE_USE, SoundSource.BLOCKS, 0.7F, 1.15F);
            ExileXp.awardFirst(p, Skill.ENGINEERING, 3.0, "colour_code:" + dye.getDyeColor().getName());
            return;
        }

        // 3. Stencils: paper on a conduit labels what it carries
        if (held.is(Items.PAPER) && !isBlueprint(held) && isConduit(state) && ExileSkills.has(p, STENCILS)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            STENCIL_LABELS.put(pos.asLong(), BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath());
            if (!p.getAbilities().instabuild) held.shrink(1);
            level.playSound(null, pos, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 0.7F, 1.2F);
            ExileXp.awardFirst(p, Skill.ENGINEERING, 3.0, "stencils:" + pos.asLong());
            return;
        }

        // 4. Blueprints: map on a machine copies the machine room into a Machine Blueprint
        if ((held.is(Items.MAP) || held.is(Items.FILLED_MAP)) && isMachine(state) && ExileSkills.has(p, BLUEPRINTS)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            int machines = countNearbyMachines(level, pos);
            ItemStack bp = makeBlueprint(pos, machines);
            if (!p.getInventory().add(bp)) p.drop(bp, false);
            Cue.done(level, pos);
            ExileXp.awardFirst(p, Skill.ENGINEERING, 5.0, "blueprint:" + machines);
            return;
        }

        // 5. Dual Patterns: paper on a crafter/assembler loads a second recipe pattern
        if (held.is(Items.PAPER) && !isBlueprint(held)
                && (state.is(Blocks.CRAFTER) || BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath().contains("assembler"))
                && ExileSkills.has(p, DUAL_PATTERNS)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            DUAL_ASSEMBLERS.add(pos.asLong());
            if (!p.getAbilities().instabuild) held.shrink(1);
            Cue.done(level, pos);
            ExileXp.awardFirst(p, Skill.ENGINEERING, 5.0, "dual_patterns:" + pos.asLong());
            return;
        }

        // 8. Clockmaker: clock on a crafting table/anvil builds a wind-up Clockwork Automaton
        if (held.is(Items.CLOCK) && !isAutomaton(held) && (state.is(Blocks.CRAFTING_TABLE) || state.is(Blocks.ANVIL))
                && ExileSkills.has(p, CLOCKMAKER)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            if (!p.getAbilities().instabuild) held.shrink(1);
            ItemStack bot = makeAutomaton();
            if (!p.getInventory().add(bot)) p.drop(bot, false);
            Cue.done(level, pos);
            ExileXp.awardFirst(p, Skill.ENGINEERING, 6.0, "clockmaker");
            return;
        }

        // 9. Logic: redstone on a repeater/comparator/observer packs extra gates into the wiring block
        if (held.is(Items.REDSTONE)
                && (state.is(Blocks.REPEATER) || state.is(Blocks.COMPARATOR) || state.is(Blocks.OBSERVER))
                && ExileSkills.has(p, LOGIC)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            if (!p.getAbilities().instabuild) held.shrink(1);
            Cue.burst(level, pos.getCenter().add(0, 0.25, 0), SoundEvents.COMPARATOR_CLICK, 0.8F, 1.4F, ParticleTypes.ELECTRIC_SPARK, 6);
            ExileXp.awardFirst(p, Skill.ENGINEERING, 4.0, "logic:" + pos.asLong());
            return;
        }

        // 10. Substations: copper ingot on two transformers links distant grids
        if (held.is(Tags.Items.INGOTS_COPPER) && isTransformer(state) && ExileSkills.has(p, SUBSTATIONS)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            BlockPos first = PENDING_SUBSTATION.remove(p.getUUID());
            if (first == null || first.equals(pos)) {
                PENDING_SUBSTATION.put(p.getUUID(), pos.immutable());
                Cue.mark(p, pos);
            } else {
                SUBSTATION_LINKS.put(first.asLong(), pos.asLong());
                if (!p.getAbilities().instabuild) held.shrink(1);
                Cue.done(level, pos);
                Cue.burst(level, pos.getCenter().add(0, 0.5, 0), SoundEvents.LIGHTNING_BOLT_THUNDER, 0.35F, 1.6F,
                        ParticleTypes.ELECTRIC_SPARK, 10);
                ExileXp.awardFirst(p, Skill.ENGINEERING, 6.0, "substation:" + pos.asLong());
            }
        }
    }

    /** Clockwork Automaton activation: collects nearby loose drops into your pack. */
    private static void onItemUse(PlayerInteractEvent.RightClickItem e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p)
                || !NicheActs.real(p)) return;
        ItemStack held = e.getItemStack();
        if (!isAutomaton(held) || !ExileSkills.has(p, CLOCKMAKER)) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        ServerLevel level = p.serverLevel();
        int gathered = 0;
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(10.0), ItemEntity::isAlive)) {
            if (p.getInventory().add(item.getItem().copy())) {
                item.discard();
                gathered++;
            }
        }
        level.playSound(null, p.blockPosition(), SoundEvents.PISTON_CONTRACT, SoundSource.PLAYERS, 0.7F, gathered > 0 ? 1.4F : 0.9F);
    }

    /** Tolerances: secondary-click iron/copper nugget onto any tool or machine part to lap it to tight tolerances. */
    private static void onStacked(ItemStackedOnOtherEvent e) {
        if (!(e.getPlayer() instanceof ServerPlayer p) || e.getClickAction() != ClickAction.SECONDARY
                || !NicheActs.real(p) || !e.getSlot().allowModification(p) || !ExileSkills.has(p, TOLERANCES)) return;
        ItemStack base = e.getStackedOnItem();
        ItemStack mat = e.getCarriedItem();
        if (base.isEmpty() || !mat.is(Items.IRON_NUGGET)) return;
        if (base.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(TOLERANCE_KEY)) return;
        e.setCanceled(true);
        CustomData.update(DataComponents.CUSTOM_DATA, base, tag -> tag.putBoolean(TOLERANCE_KEY, true));
        if (!p.getAbilities().instabuild) mat.shrink(1);
        e.getSlot().setChanged();
        p.level().playSound(null, p.blockPosition(), SoundEvents.GRINDSTONE_USE, SoundSource.PLAYERS, 0.6F, 1.35F);
        ExileXp.awardFirst(p, Skill.ENGINEERING, 4.0, "tolerances:" + BuiltInRegistries.ITEM.getKey(base.getItem()));
    }

    /** Hot Work: live-wire shock/lightning damage is turned aside while working on power lines. */
    private static void onShockDamage(LivingIncomingDamageEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p) || !ExileSkills.has(p, HOT_WORK)) return;
        if (e.getSource().is(DamageTypes.LIGHTNING_BOLT) || e.getSource().getMsgId().contains("shock")
                || e.getSource().getMsgId().contains("electric")) {
            e.setAmount(e.getAmount() * 0.25F);
            p.serverLevel().sendParticles(ParticleTypes.ELECTRIC_SPARK, p.getX(), p.getY() + 1.0, p.getZ(), 6, 0.3, 0.3, 0.3, 0.05);
        }
    }

    /** Factory Mind: grants Haste while working in a factory room with 3+ machines. */
    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % 100 != 71 || !p.isAlive() || !NicheActs.real(p)) return;
        ServerLevel level = p.serverLevel();
        if (ExileSkills.has(p, FACTORY_MIND) && countNearbyMachines(level, p.blockPosition()) >= 3) {
            p.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, 140, 0, true, false, false));
        }
    }

    private static int countNearbyMachines(ServerLevel level, BlockPos center) {
        int count = 0;
        for (BlockPos q : BlockPos.betweenClosed(center.offset(-6, -2, -6), center.offset(6, 3, 6))) {
            if (isMachine(level.getBlockState(q))) count++;
        }
        return count;
    }
}
