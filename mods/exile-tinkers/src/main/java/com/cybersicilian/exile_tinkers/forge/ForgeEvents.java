package com.cybersicilian.exile_tinkers.forge;

import com.cybersicilian.exile_core.anim.Beats;
import com.cybersicilian.exile_core.anim.WorkBeat;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;

import com.cybersicilian.exile.rules.HeatLevel;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.forging.ForgeHeat;
import com.cybersicilian.exile.rules.forging.ForgeQuality;
import com.cybersicilian.exile.rules.forging.Temper;
import com.cybersicilian.exile_core.data.ExileXp;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * The forge's verbs, all on use (no menu). Holding use repeats every 4 ticks, so holding an ingot on a fire keeps
 * heating it. With metal in hand, the block or fluid you look at decides:
 * <ul>
 *   <li>a quench bath ({@code exile/forging/quench}): quench a hot piece. Steel takes its temper from how hot it was;
 *       other metals just cool (they work-harden instead);</li>
 *   <li>a heat source ({@link ForgeTable#heatAt}: Exile Core's {@code Heat.at}, else {@code heat_sources.json}):
 *       heat the piece towards that fire's rung of the heat ladder;</li>
 *   <li>the top or side of an anvil ({@code anvils.json}): lay it down to work ({@link WorkpieceBlock}).</li>
 * </ul>
 * Sneak-use on a piece turns the part wheel; with an empty hand it lifts the piece. All decisions are server side.
 */
public final class ForgeEvents {
    /** Ticks of heating one held use gives (the client's repeat rate). */
    static final int HEAT_STEP = 4;

    private ForgeEvents() {
    }

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        BlockPos pos = event.getPos();
        BlockState state = event.getLevel().getBlockState(pos);
        if (state.is(Forge.WORKPIECE.get()) && player.isSecondaryUseActive()) {
            consume(event);
            if (event.getHand() == InteractionHand.MAIN_HAND
                    && event.getLevel().getBlockEntity(pos) instanceof WorkpieceBlockEntity piece) {
                long now = event.getLevel().getGameTime();
                if (event.getItemStack().isEmpty()) {
                    lift(player, pos, piece);
                } else {
                    piece.cycle(player, now);
                }
            }
            return;
        }
        if (act(player, event.getHand())) {
            consume(event);
        }
    }

    @SubscribeEvent
    public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        if (event.getEntity() instanceof ServerPlayer player && act(player, event.getHand())) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
        }
    }

    /** Lets cooled metal in a player's inventory shed its heat data, so it stacks again. */
    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.tickCount % 40 == 0) {
            long now = player.level().getGameTime();
            for (ItemStack stack : player.getInventory().items) {
                Heat.settle(stack, now);
            }
        }
    }

    private static void consume(PlayerInteractEvent.RightClickBlock event) {
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
    }

    /** Uses forgeable metal in hand on what the player is looking at; true when something happened. */
    static boolean act(ServerPlayer player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        Optional<ForgeTable.Metal> metal = held.isEmpty() ? Optional.empty() : ForgeTable.metalFor(held);
        if (metal.isEmpty()) {
            return false;
        }
        HitResult hit = player.pick(player.blockInteractionRange(), 1.0F, true);
        if (!(hit instanceof BlockHitResult block) || hit.getType() != HitResult.Type.BLOCK) {
            return false;
        }
        ServerLevel level = player.serverLevel();
        BlockPos pos = block.getBlockPos();
        BlockState state = level.getBlockState(pos);
        FluidState fluid = level.getFluidState(pos);
        long now = level.getGameTime();
        // Match the same bath the smithy reads, without replacing the vessel or consuming a brew.
        if (com.cybersicilian.exile_core.alchemy.AlchemistCauldronBlockEntity.isWaterBath(level, pos)) {
            fluid = net.minecraft.world.level.material.Fluids.WATER.defaultFluidState();
        }
        Optional<ForgeTable.Quench> bath = ForgeTable.quenchAt(state, fluid);
        if (bath.isPresent()) {
            return quench(player, held, metal.get(), bath.get(), pos, now);
        }
        Optional<HeatLevel> fire = ForgeTable.heatAt(level, pos);
        if (fire.isPresent()) {
            heatInHand(player, hand, metal.get(), fire.get(), pos, now);
            return true;
        }
        if (block.getDirection() == Direction.DOWN || held.has(Forge.FORGED.get())) return false;
        var anvil = ForgeTable.anvilAt(level, pos);
        if (anvil.isPresent()) {
            if (level.getBlockEntity(pos.above()) instanceof WorkpieceBlockEntity piece) {
                if (!feed(player, hand, piece, now)) Cue.no(player, pos.above(), Why.WRONG_TOOL);
                return true;
            }
            if (!level.getBlockState(pos.above()).canBeReplaced()) {
                Cue.no(player, pos.above(), Why.FULL);
                return true;
            }
            lay(player, hand, metal.get(), anvil.get(), pos.above(), now);
            return true;
        }
        return false;
    }

    /** One held use on a fire. A cold ingot is split off the stack first, so only that one heats. */
    static void heatInHand(ServerPlayer player, InteractionHand hand, ForgeTable.Metal metal, HeatLevel fire,
                           BlockPos at, long now) {
        ItemStack held = player.getItemInHand(hand);
        ItemStack piece = held;
        if (held.getCount() > 1 && !held.has(Forge.HEAT.get()) && !held.has(Forge.WORK.get())) {
            piece = held.split(1);
            player.setItemInHand(hand, piece);
        }
        Heat before = piece.get(Forge.HEAT.get());
        long since = before == null ? Long.MIN_VALUE : now - before.since();
        // A held interval is spent in the fire. Applying air cooling as well makes some flares unreachable.
        boolean continuous = before != null && since >= 0 && since <= HEAT_STEP + 1;
        double was = continuous ? before.celsius() : Heat.of(piece, now);
        double retention = Smith.heatRetention(player);
        double temp = ForgeHeat.heated(was, fire.celsius(), continuous ? since : HEAT_STEP);
        Heat.set(piece, temp, now, retention);
        // Holding use repeats every four ticks. Start once per grip, never restart mid-stroke.
        if (!continuous) {
            if (Tongs.opposite(player, hand)) Beats.beat(player, WorkBeat.CLAMP, "smithy");
            else if (!player.isCreative() && temp < WorkpieceBlock.GLOW_AT) {
                Cue.show(player, Cue.hands(player), new ItemStack(Forge.TONGS.get()));
            }
        }
        // Return loose ingots only after the hot one bears its heat component. Otherwise add() can merge
        // the stack back into the selected slot and heat every ingot in it.
        if (piece != held && !player.getInventory().add(held)) player.drop(held, false);
        double ready = carryHeat(metal.workTemp(), fire.celsius(), retention);
        ServerLevel level = player.serverLevel();
        // Every use shows it: a lick of flame over the fire, and the heat dial filling towards working heat.
        level.sendParticles(ParticleTypes.FLAME, at.getX() + 0.5, at.getY() + 1.0, at.getZ() + 0.5, 2,
                0.15, 0.05, 0.15, 0.01);
        if (player.getRandom().nextInt(3) == 0) {
            level.playSound(null, at, SoundEvents.FIRE_AMBIENT, SoundSource.BLOCKS, 0.6F, 1.2F);
        }
        Cue.glance(player, at, Cue.Gauge.HEAT, Heat.workShare(temp, ready), piece);
        if (was < ready && temp >= ready) {
            // Working heat reached: the metal flares, and a bright ring says it is ready for the anvil.
            Cue.burst(level, Cue.hands(player), SoundEvents.BLAZE_SHOOT, 0.35F, 1.6F, ParticleTypes.LAVA, 3);
        }
    }

    /** Aim for four seconds to step to the anvil and strike. Keep headroom on marginal fires. */
    static double carryHeat(double working, double fire, double retention) {
        double kept = ForgeHeat.cooled(working, 80, retention) - ForgeHeat.AMBIENT;
        double span = working - ForgeHeat.AMBIENT;
        if (kept <= 0 || fire <= working) return working;
        return Math.min(working + (fire - working) * 0.5, ForgeHeat.AMBIENT + span * span / kept);
    }

    /** Heats a stack for {@code ticks} in a fire of {@code fire} °C; returns its temperature after. */
    public static double heat(ItemStack stack, double fire, double ticks, long now, double retention) {
        double temp = ForgeHeat.heated(Heat.of(stack, now), fire, ticks);
        Heat.set(stack, temp, now, retention);
        return temp;
    }

    /** The anvil base and the thin piece on top accept the same stock. A refusal also handles the click. */
    static boolean feed(ServerPlayer player, InteractionHand hand, WorkpieceBlockEntity piece, long now) {
        ItemStack held = player.getItemInHand(hand);
        int before = held.getCount();
        if (!piece.add(player, held, now) && !piece.fold(player, held, now)) return false;
        if (held.getCount() < before) {
            Beats.beat(player, Tongs.opposite(player, hand) ? WorkBeat.CLAMP : WorkBeat.LAY, "smithy");
        }
        return true;
    }

    private static void lay(ServerPlayer player, InteractionHand hand, ForgeTable.Metal metal, ForgeTable.Anvil anvil,
                            BlockPos at, long now) {
        ItemStack held = player.getItemInHand(hand);
        if (anvil.tier() < metal.anvil()) {
            Cue.upgrade(player, at.below(), AnvilMetal.requirement(metal.anvil()));
            return;
        }
        // A piece already under way goes down whole; fresh ingots one at a time.
        ServerLevel level = player.serverLevel();
        if (!level.setBlock(at, Forge.WORKPIECE.get().defaultBlockState()
                .setValue(WorkpieceBlock.FACING, player.getDirection().getClockWise()), Block.UPDATE_ALL)) return;
        if (level.getBlockEntity(at) instanceof WorkpieceBlockEntity entity) {
            entity.lay(held.split(held.has(Forge.WORK.get()) ? held.getCount() : 1), now);
            level.playSound(null, at, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 0.9F, 0.9F);
            Beats.beat(player, Tongs.opposite(player, hand) ? WorkBeat.CLAMP : WorkBeat.LAY, "smithy");
            entity.glance(player, now);
        }
    }

    private static void lift(ServerPlayer player, BlockPos pos, WorkpieceBlockEntity piece) {
        ItemStack taken = piece.takePiece();
        player.serverLevel().removeBlock(pos, false);
        if (player.getMainHandItem().isEmpty()) {
            player.setItemInHand(InteractionHand.MAIN_HAND, taken);
            Beats.beat(player, Tongs.holds(player.getOffhandItem()) ? WorkBeat.CLAMP : WorkBeat.TAKE, "smithy");
        } else if (!player.getInventory().add(taken)) {
            player.drop(taken, false);
        }
    }

    /**
     * Quenches a hot piece in a bath. A forged steel part takes its temper from the heat it is quenched at
     * ({@link Temper#at}); a straw-hard quench may crack it a grade down; forge oil adds grades. Below Smithing 45
     * the colours can't be read, so the temper comes out bronze whenever it hardens. Other metal just cools.
     */
    public static boolean quench(ServerPlayer player, ItemStack held, ForgeTable.Metal metal, ForgeTable.Quench bath,
                                 BlockPos at, long now) {
        if (!held.has(Forge.HEAT.get())) {
            return false;
        }
        double temp = Heat.of(held, now);
        held.remove(Forge.HEAT.get());
        ServerLevel level = player.serverLevel();
        level.playSound(null, at, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.9F, 0.8F);
        Beats.beat(player, WorkBeat.QUENCH, "smithy");   // the body's beat (#2884)
        level.sendParticles(ParticleTypes.CLOUD, at.getX() + 0.5, at.getY() + 1.0, at.getZ() + 0.5, 8,
                0.2, 0.1, 0.2, 0.02);
        Forged forged = held.get(Forge.FORGED.get());
        if (forged == null || forged.temper().isEmpty()) {
            Cue.done(level, at);
            return true;
        }
        if (!metal.quenchIn().contains(bath.id())) {
            held.set(Forge.FORGED.get(), forged.withTemper(Temper.SOFT));
            Cue.no(player, at, Why.WRONG_TOOL);
            return true;
        }
        Temper temper = Temper.at(temp, metal.workTemp());
        ForgeQuality quality = forged.quality();
        boolean differential = temper == Temper.STRAW && !Smith.canCrack(player);
        boolean shock = Temper.shockRisk(temp, metal.workTemp(), Smith.readsTemper(player));
        if (temper == Temper.STRAW && shock && !differential && player.getRandom().nextDouble() < bath.crackChance()
                && quality != ForgeQuality.ROUGH) {
            quality = ForgeQuality.values()[quality.ordinal() - 1];
            level.playSound(null, at, SoundEvents.ITEM_BREAK, SoundSource.BLOCKS, 0.7F, 0.8F);
        }
        if (bath.qualityBonus() > 0 && temper != Temper.SOFT) {
            int up = Math.min(ForgeQuality.SUPERIOR.ordinal(), quality.ordinal() + bath.qualityBonus());
            quality = ForgeQuality.values()[Math.max(quality.ordinal(), up)];
        }
        held.set(Forge.FORGED.get(), forged.quenched(temper, differential).withQuality(quality));
        if (temper != Temper.SOFT) {
            ExileXp.award(player, Skill.SMITHING, 4.0);
        }
        Cue.done(level, at);
        return true;
    }
}
