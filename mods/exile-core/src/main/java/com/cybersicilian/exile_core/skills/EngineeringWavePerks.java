package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.units.PhysicalUnits;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.compat.DriveReadings;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.wiring.LogicGateBlock;
import net.minecraft.world.item.BlockItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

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
            BLUEPRINT_KEY = "exile_machine_blueprint";


    private EngineeringWavePerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(EngineeringWavePerks::onBlockUse);
        ServerPerkTicks.add(e -> {
            if (e.getEntity() instanceof ServerPlayer p && p.tickCount % 40 == 0 &&
                    isAutomaton(p.getMainHandItem()) && PerkAction.active(p,"clockwork") &&
                    NicheActs.real(p)) collect(p);
        });
        NeoForge.EVENT_BUS.addListener(EngineeringWavePerks::onItemUse);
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

    static boolean isConduit(BlockState s) {
        var key = BuiltInRegistries.BLOCK.getKey(s.getBlock());
        return key.getNamespace().equals("create") && (key.getPath().equals("belt") || key.getPath().contains("pipe") || key.getPath().equals("mechanical_pump"));
    }

    static boolean isMachine(BlockState s) {
        if (s.is(Blocks.CRAFTER) || s.is(Blocks.FURNACE) || s.is(Blocks.BLAST_FURNACE)
                || s.is(Blocks.SMOKER) || s.is(Blocks.DISPENSER) || s.is(Blocks.PISTON)) return true;
        String path = BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath();
        return path.contains("press") || path.contains("mixer") || path.contains("mill") || path.contains("crusher")
                || path.contains("crafter") || path.contains("assembler") || path.contains("motor") || path.contains("generator");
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
            case RESERVE -> Component.translatable("exile_core.drive.reserve", PhysicalUnits.shaftPower(drive.exile$spare()));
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

        if (ExileSkills.has(p, DUAL_PATTERNS) && level.mayInteract(p, pos)
                && p.mayUseItemAt(pos, e.getFace(), held)
                && level.getBlockEntity(pos) instanceof com.cybersicilian.exile_core.compat.PatternSlot slot
                && slot.exile$pattern(p, held)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            return;
        }

        // Drive inspection takes precedence over starting an idle machine.
        if (held.isEmpty()) {
            if (p.getOffhandItem().isEmpty() && inspectDrive(p, level, pos, state)) {
                e.setCanceled(true);
                e.setCancellationResult(InteractionResult.SUCCESS);
                return;
            }
            if (BuilderPlans.mayEdit(p, pos)
                    && level.getBlockEntity(pos) instanceof DriveReadings drive && drive.exile$crank()) {
                e.setCanceled(true);
                e.setCancellationResult(InteractionResult.SUCCESS);
                p.causeFoodExhaustion(ExileSkills.has(p, HAND_CRANK) ? 0.4F : 0.8F);
                level.playSound(null, pos, SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 0.6F, 1.2F);
                ExileXp.awardFirst(p, Skill.ENGINEERING, 3.0, "hand_crank:" + pos.asLong());
            }
            return;
        }

        if (isConduit(state) && level.mayInteract(p, pos) && p.mayUseItemAt(pos, e.getFace(), held)
                && (held.getItem() instanceof DyeItem && ExileSkills.has(p, COLOUR_CODE)
                    || held.is(Items.PAPER) && !isBlueprint(held) && ExileSkills.has(p, STENCILS))
                && net.neoforged.fml.ModList.get().isLoaded("create")
                && com.cybersicilian.exile_core.compat.create.LineMeter.mark(p, pos, held)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            return;
        }

        if (isBlueprint(held)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            MachinePlan.show(p, pos.relative(e.getFace()), held);
            return;
        }
        if (held.is(Items.MAP) && HandCosts.stock(held) && BuilderPlans.mayEdit(p, pos)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            MachinePlan.trace(p, pos, held);
            return;
        }

        // Clockmaker: clock on a crafting table/anvil builds a wind-up Clockwork Automaton
        if (held.is(Items.CLOCK) && !isAutomaton(held) && HandCosts.stock(held) && BuilderPlans.mayEdit(p, pos)
                && (state.is(Blocks.CRAFTING_TABLE) || HandStations.anvil(state)
                || HandStations.side(state, e.getFace(), com.cybersicilian.exile_core.crafting.StationKind.ENGINEERING_BENCH))) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            if (!p.getAbilities().instabuild) held.shrink(1);
            ItemStack bot = makeAutomaton();
            if (!p.getInventory().add(bot)) p.drop(bot, false);
            Cue.done(level, pos);
            ExileXp.awardFirst(p, Skill.ENGINEERING, 6.0, "clockmaker");
            return;
        }

        // The offhand gate is a reusable pattern. The redstone pays for the second circuit.
        if (held.is(Items.REDSTONE) && state.getBlock() instanceof LogicGateBlock
                && p.getOffhandItem().getItem() instanceof BlockItem item && item.getBlock() instanceof LogicGateBlock input
                && HandCosts.stock(held) && HandCosts.stock(p.getOffhandItem())
                && BuilderPlans.mayEdit(p, pos) && p.mayUseItemAt(pos, e.getFace(), held)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            if (!LogicGateBlock.pack(level, pos, state, input.logic)) return;
            HandCosts.reagent(p, held, LOGIC);
            Cue.done(level, pos);
            ExileXp.awardFirst(p, Skill.ENGINEERING, 4.0, "logic:" + pos.asLong());
            return;
        }

        if (held.is(Tags.Items.INGOTS_COPPER) && HandCosts.stock(held) && BuilderPlans.mayEdit(p, pos)
                && p.mayUseItemAt(pos, e.getFace(), held)
                && com.cybersicilian.exile_core.wiring.Substations.use(p, pos)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
        }
    }

    /** Clockwork Automaton activation: collects nearby loose drops into your pack. */
    private static void onItemUse(PlayerInteractEvent.RightClickItem e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p)
                || !NicheActs.real(p)) return;
        ItemStack held = e.getItemStack();
        if (!isAutomaton(held)) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        boolean stop = PerkAction.active(p, "clockwork");
        int seconds = ExileSkills.has(p, CLOCKMAKER) ? 30 : 15;
        PerkAction.start(p, "clockwork", stop ? 0 : 20 * seconds);
        if (!stop) collect(p);
        p.displayClientMessage(Component.literal(stop ? "Clockwork stopped" : "Clockwork · " + seconds + " s"), true);
    }

    /** Use the normal pickup path so ownership, delays, quest triggers and inventory limits all apply. */
    private static void collect(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        ItemStack filter = p.getOffhandItem();
        int gathered = 0;
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(10), ItemEntity::isAlive)) {
            if (item.hasPickUpDelay() || item.getOwner() != null && item.getOwner() != p
                    || !filter.isEmpty() && !item.getItem().is(filter.getItem())
                    || p.distanceToSqr(item) > 100 || !p.hasLineOfSight(item)) continue;
            int before = item.getItem().getCount();
            item.playerTouch(p);
            if ((item.isRemoved() || item.getItem().getCount() < before) && ++gathered == 8) break;
        }
        if (gathered == 0) return;
        level.playSound(null, p.blockPosition(), SoundEvents.PISTON_CONTRACT, SoundSource.PLAYERS, 0.5F, 1.4F);
    }
}
