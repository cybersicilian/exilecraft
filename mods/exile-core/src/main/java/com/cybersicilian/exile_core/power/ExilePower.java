package com.cybersicilian.exile_core.power;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.body.SicknessSources;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Wires up {@link PowerCells}: config, radiation sickness, the cell tooltip and the signal-source audit. */
public final class ExilePower {
    private static final int SICKNESS_EVERY = 40;

    private ExilePower() {}

    public static void init(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.COMMON, PowerConfig.SPEC, "exile_core-power.toml");
        ResonanceCoil.init(modBus);
        GeothermalVents.init(modBus);
        com.cybersicilian.exile_core.power.quantum.QuantumIlluminator.init(modBus);
        com.cybersicilian.exile_core.power.beam.optics.Optics.init(modBus);
        LaserOptics.init(modBus);   // ruby rod and sapphire glass, the laser grid's gems (#1516)
        com.cybersicilian.exile_core.power.beam.BeamWork.init(modBus);   // beam processing (#1345)
        com.cybersicilian.exile_core.power.lumen.LumenLens.init(modBus);   // the Lumen, Belt Mk3 (#2419)
        NeoForge.EVENT_BUS.addListener(ExilePower::sickness);
        NeoForge.EVENT_BUS.addListener(ExilePower::tooltip);
        NeoForge.EVENT_BUS.addListener((ServerStartedEvent e) -> audit());
    }

    /** Mildly radioactive: standing within the radius of a charged cell brings on Hunger and Weakness I, unless worn
     *  radiation shielding (Tinkers lead lining) blocks it (design call: cell sickness and lead lining; #875). */
    private static void sickness(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % SICKNESS_EVERY != 0 || p.isSpectator()) return;
        int r = PowerConfig.sicknessRadius();
        if (r > 0 && !SicknessSources.shielded(p, SicknessSources.RADIATION_SHIELDING)
                && nearCharged(p.level(), p.blockPosition(), r)) {
            p.addEffect(new MobEffectInstance(MobEffects.HUNGER, SICKNESS_EVERY * 2, 0, true, true));
            p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, SICKNESS_EVERY * 2, 0, true, true));
        }
    }

    /** Whether a charged cell lies within {@code r} blocks (a cube) of {@code at} or the block above it. */
    public static boolean nearCharged(Level level, BlockPos at, int r) {
        for (BlockPos q : BlockPos.betweenClosed(at.offset(-r, -r, -r), at.offset(r, r + 1, r))) {
            if (level.isLoaded(q) && PowerCells.charge(level.getBlockState(q)) > 0) return true;
        }
        return false;
    }

    private static void tooltip(ItemTooltipEvent e) {
        ItemStack stack = e.getItemStack();
        if (!(stack.getItem() instanceof BlockItem bi)) return;
        // Rated values at 256 RPM. Lower speeds incur integer rounding and a minimum motor draw.
        switch (BuiltInRegistries.BLOCK.getKey(bi.getBlock()).toString()) {
            case "createaddition:alternator" -> e.getToolTip().add(Component.translatableWithFallback(
                    "tooltip.exile_core.alternator", "Rotation → Electricity · ≈88%% at 256 RPM").withStyle(net.minecraft.ChatFormatting.GRAY));
            case "createaddition:electric_motor" -> e.getToolTip().add(Component.translatableWithFallback(
                    "tooltip.exile_core.motor", "Electricity → Rotation · ≈85%% at 256 RPM").withStyle(net.minecraft.ChatFormatting.GRAY));
        }
        if (!PowerCells.isCell(bi.getBlock().defaultBlockState())) return;
        BlockItemStateProperties props = stack.getOrDefault(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY);
        Integer n = props.get(PowerCells.CHARGE);
        int charge = n == null ? PowerCells.FULL : n;
        e.getToolTip().add(Component.translatableWithFallback("tooltip.exile_core.cell_charge",
                "Single-use cell: charge %s/%s, decaying; mildly radioactive", charge, PowerCells.FULL));
    }

    /**
     * Writes {@code logs/exile-power.tsv}: every block that can emit a signal and how the power rule treats it
     * (cell, needs_power, carries, or unsorted). An unsorted block emits without power: tag it.
     */
    private static void audit() {
        List<String> lines = new ArrayList<>(List.of("block\tclass"));
        int unsorted = 0;
        for (Block b : BuiltInRegistries.BLOCK) {
            BlockState d = b.defaultBlockState();
            if (b.getStateDefinition().getPossibleStates().stream().noneMatch(BlockState::isSignalSource)) continue;
            String cls = PowerCells.isCell(d) ? "cell" : d.is(PowerCells.NEEDS_POWER) ? "needs_power"
                    : d.is(PowerCells.CARRIES_POWER) ? "carries" : "unsorted";
            if (cls.equals("unsorted")) unsorted++;
            lines.add(BuiltInRegistries.BLOCK.getKey(b) + "\t" + cls);
        }
        try {
            Path out = Path.of("logs", "exile-power.tsv");
            Files.createDirectories(out.getParent());
            Files.write(out, lines);
            ExileCore.LOGGER.info("Exile power: {} signal sources, {} unsorted (logs/exile-power.tsv)", lines.size() - 1, unsorted);
        } catch (IOException ex) {
            ExileCore.LOGGER.warn("Exile power: could not write logs/exile-power.tsv", ex);
        }
    }
}
