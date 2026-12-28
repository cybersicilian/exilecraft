package com.cybersicilian.exile_core.compat;

import com.cybersicilian.exile.rules.multiblock.form.FormSpec;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.crafting.tier.StationTiers;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.multiblock.MultiblockControllerBlockEntity;
import com.cybersicilian.exile_core.multiblock.form.Fittings;
import com.cybersicilian.exile_core.multiblock.form.FormService;
import com.cybersicilian.exile_core.multiblock.form.FormedParts;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.multiblock.panel.MachinePlates;
import net.neoforged.neoforge.capabilities.Capabilities;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Inspect by looking with a forming hammer. Never intercept a mod's actual use or strike. */
@EventBusSubscriber(modid = ExileCore.MODID)
public final class StructureGuide {
    private StructureGuide() {}

    @SubscribeEvent
    public static void inspect(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.isSpectator() || !p.isShiftKeyDown()
                || (p.tickCount + p.getId()) % 15 != 0) return;
        var held = p.getMainHandItem();
        boolean hammer = FormService.toolMatches(FormSpec.DEFAULT_TOOL, held);
        if (!hammer && !Fittings.held(held)) return;
        if (!(p.pick(p.blockInteractionRange(), 1f, false) instanceof BlockHitResult hit)
                || hit.getType() != HitResult.Type.BLOCK) return;
        var level = p.serverLevel();
        var at = hit.getBlockPos();
        if (!level.isLoaded(at)) return;
        var master = FormedParts.master(level, at).orElse(null);
        if (master != null) {
            if (master.knownLayout().isEmpty()) return;
            Fittings.preview(master, p, hammer ? ItemStack.EMPTY : held);
            if (!hammer) return;
            var state = MachinePanels.source(master).map(source -> source.state(master)).orElse(null);
            if (state != null && state.at() != null && !state.wanted().isEmpty()) Cue.want(p, state.at(), state.wanted());
            else if (master.body().why() != null)
                Cue.no(p, state != null && state.at() != null ? state.at() : at, master.body().why());
            else {
                var plate = MachinePlates.of(master.data()).orElse(null);
                int index = Fittings.of(master).gauge();
                if (plate != null && index < plate.gauges().size()) {
                    var g = plate.gauges().get(index);
                    Cue.glance(p, at, g.kind(), g.share(), new ItemStack(g.icon()));
                } else Cue.mark(p, at);
            }
            return;
        }
        if (!hammer) return;
        var be = level.getBlockEntity(at);
        if (be instanceof MultiblockControllerBlockEntity structure) {
            if (!structure.isFormed() || structure.definition().isEmpty()) { Cue.no(p, at, Why.MISSING); return; }
            var pattern = structure.definition().get().pattern();
            int budget = 6;
            for (var cell : pattern.cells(com.cybersicilian.exile.rules.multiblock.Facing.valueOf(structure.facing().name()).rotation())) {
                if (!pattern.addonSlots().contains(cell.key())) continue;
                var pos = at.offset(cell.dx(), cell.dy(), cell.dz());
                if (!level.isLoaded(pos)) continue;
                for (var addon : pattern.addons()) {
                    for (var matcher : addon.matchers()) {
                        if (matcher.kind() != com.cybersicilian.exile.rules.multiblock.BlockMatcher.Kind.EXACT) continue;
                        var block = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(matcher.value()));
                        if (level.getBlockState(pos).is(block)) Cue.mark(p, pos);
                        else Cue.want(p, pos, block);
                    }
                }
                if (--budget == 0) break;
            }
            return;
        }
        var id = BuiltInRegistries.BLOCK.getKey(level.getBlockState(at).getBlock());
        if (be != null && id.getNamespace().equals("oritech") && oritech(p, be)) return;
        if (be != null && id.getNamespace().equals("create") && query(be, "getSpeed") instanceof Number rpm) {
            boolean stalled = Boolean.TRUE.equals(query(be, "isOverStressed"));
            boolean detached = Boolean.FALSE.equals(query(be, "hasNetwork"));
            if (stalled || detached) Cue.no(p, at, stalled ? Why.BUSY : Why.MISSING);
            else Cue.mark(p, at);
            p.displayClientMessage(Component.translatable("exile_core.inspect." +
                    (stalled ? "overload" : detached ? "detached" : "shaft"), rpm.floatValue()), true);
            return;
        }
        if (id.getNamespace().equals("complicated_bees")) {
            String[] bands = com.cybersicilian.exile_core.compat.bees.BeeRooms.bandKeys(level, at);
            if (bands != null) {
                p.displayClientMessage(Component.translatable("exile_core.inspect.climate",
                        Component.translatable(bands[0]), Component.translatable(bands[1])), true);
            }
        }
        var tier = com.cybersicilian.exile_core.crafting.tier.StationLadders.INSTANCE.forStation(id).isPresent()
                ? StationTiers.at(level, at, id).orElse(null) : null;
        if (tier != null) {
            var ladder = tier.ladder();
            var next = ladder.tier(tier.built() + 1);
            var block = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(next.station()));
            Cue.glance(p, at, Cue.Gauge.PROGRESS, tier.built() / (double) ladder.top(), new ItemStack(block));
        }
        var panel = MachinePanels.host(level, at);
        if (panel.isEmpty() && tier == null && be != null && !id.getNamespace().equals("minecraft"))
            readPort(p, hit);
        panel.ifPresent(host -> {
            var state = host.state();
            if (state.at() != null && !state.wanted().isEmpty()) Cue.want(p, state.at(), state.wanted());
            else if (tier == null) {
                var gauges = host.gauges();
                if (!gauges.isEmpty()) {
                    var g = gauges.getFirst();
                    Cue.glance(p, at, g.kind(), g.share(), new ItemStack(g.icon()));
                }
            }
            if (host.upgradeSpec().slots() > 0) {
                var result = MachinePanels.upgrades(host);
                for (var part : result.found()) {
                    var q = part.pos();
                    Cue.mark(p, new BlockPos(q.x(), q.y(), q.z()));
                }
            }
        });
    }

    /** Respect the face a player chose. Query only public tank and power readings, never simulate a transfer. */
    private static void readPort(ServerPlayer p, BlockHitResult hit) {
        var level = p.serverLevel();
        var at = hit.getBlockPos();
        var tanks = level.getCapability(Capabilities.FluidHandler.BLOCK, at, hit.getDirection());
        if (tanks != null && tanks.getTanks() > 0) {
            int count = Math.min(8, tanks.getTanks());
            int slot = (int) Math.floorMod(level.getGameTime() / 60, count);
            var fluid = tanks.getFluidInTank(slot);
            int cap = tanks.getTankCapacity(slot);
            if (cap > 0) {
                var icon = fluid.isEmpty() ? ItemStack.EMPTY : new ItemStack(fluid.getFluid().getBucket());
                Cue.glance(p, at, Cue.Gauge.FILL, Math.min(1d, fluid.getAmount() / (double) cap), icon);
                return;
            }
        }
        var energy = level.getCapability(Capabilities.EnergyStorage.BLOCK, at, hit.getDirection());
        if (energy != null && energy.getMaxEnergyStored() > 0)
            Cue.glance(p, at, Cue.Gauge.FUEL, energy.getEnergyStored() / (double) energy.getMaxEnergyStored());
    }

    // getMethod includes default methods declared by the optional mod’s interfaces.
    private static Object query(BlockEntity be, String method) {
        try { return be.getClass().getMethod(method).invoke(be); }
        catch (ReflectiveOperationException | RuntimeException ignored) { return null; }
    }

    /** Native coordinates include extenders. Never call initAddons or claim a block during inspection. */
    private static boolean oritech(ServerPlayer player, BlockEntity be) {
        var level = player.serverLevel();
        var pos0 = be.getBlockPos();
        if (level.hasChunksAt(pos0.offset(-5,0,-5), pos0.offset(5,0,5))
                && query(be, "getNextMissingCore") instanceof BlockPos missing && level.isLoaded(missing)) {
            Cue.want(player, missing, BuiltInRegistries.BLOCK.get(ResourceLocation.parse("oritech:machine_core_1")));
            return true;
        }
        int count = 0;
        if (query(be, "getCurrentTarget") instanceof BlockPos target && !target.equals(BlockPos.ZERO)
                && level.isLoaded(target)) Cue.mark(player, target);
        if (query(be, "getOpenAddonSlots") instanceof List<?> open) {
            if (query(be, "getConnectedAddons") instanceof List<?> connected && (!open.isEmpty() || !connected.isEmpty()))
                player.displayClientMessage(Component.translatable("exile_core.inspect.addons", connected.size(), open.size()), true);
            for (var entry : open) {
                if (!(entry instanceof BlockPos pos) || !level.isLoaded(pos) || !level.getBlockState(pos).canBeReplaced()) continue;
                Cue.want(player, pos, new ItemStack[0]);
                if (++count >= 8) break;
            }
        }
        if (query(be, "getModuleCount") instanceof Number modules) {
            // RefineryBlockEntity.refreshModules only counts consecutive active modules at +2 and +3.
            int active = Math.clamp(modules.intValue(), 0, 2);
            var module = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("oritech:refinery_module_block"));
            player.displayClientMessage(Component.translatable("exile_core.inspect.refinery." + active), true);
            for (int i = 0; i < 2; i++) {
                var at = pos0.above(2 + i);
                if (!level.isLoaded(at)) break;
                if (i < active) Cue.mark(player, at);
                else if (level.getBlockState(at).canBeReplaced()) Cue.want(player, at, module);
                else {
                    Cue.no(player, at, Why.PLACE, new ItemStack(module));
                    break;
                }
            }
            return true;
        }
        return count > 0;
    }
}
