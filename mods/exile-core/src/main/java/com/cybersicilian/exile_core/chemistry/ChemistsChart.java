package com.cybersicilian.exile_core.chemistry;

import com.cybersicilian.exile.rules.Progress;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.alchemy.Vec2;
import com.cybersicilian.exile.rules.chemistry.ElementChart;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.workshop.ApplianceBlockEntity;
import com.cybersicilian.exile_core.workshop.WorkshopScanner;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Container;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.entity.player.UseItemOnBlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Elements by flame (#1122, docs/progression/chemistry-early.md §2): the flame test at the bench hearth, element
 * firsts and the Chart they fill. Rules in {@link ElementChart}; data in {@link ElementChartData}.
 *
 * <ul>
 *   <li><b>The flame test.</b> Use a dust or crystal on an idle hearth ({@link #HEARTH}) with a lit fire touching it:
 *       the flame burns the element's colour and the action bar names it. A Starglass shard burns a colour no Chart
 *       element gives, and Resonium's square shows a question mark. The first time each element shows trains its
 *       skills once. A hearth working a batch takes the use as a stroke instead.</li>
 *   <li><b>Firsts.</b> Every {@value #POLL} ticks a player's inventory is read for canonical forms; the first one of
 *       each element fills its square and pays its skills once, however it was got (made, picked up, traded).</li>
 *   <li><b>Fog.</b> {@link #fogPatches} gives the brew-map patches the cauldron clears for its steersman.</li>
 * </ul>
 */
public final class ChemistsChart {
    /** The bench's flame: the lab's hearth appliances (Core's roasting hearth). */
    public static final TagKey<Block> HEARTH =
            TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "workshop/lab/hearth"));
    static final int POLL = 40;

    private ChemistsChart() {}

    public static void init(IEventBus modBus) {
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) -> e.addListener(ElementChartData.INSTANCE));
        NeoForge.EVENT_BUS.addListener(ChemistsChart::onUse);
        NeoForge.EVENT_BUS.addListener((PlayerTickEvent.Post e) -> {
            if (e.getEntity() instanceof ServerPlayer sp && sp.tickCount % POLL == 0) checkFirsts(sp);
        });
    }

    static Progress progress(ServerPlayer p) { return ExileXp.of(p).progress(); }

    /** Brew-map patches this player's isolated elements clear (the cauldron reads them for its steersman). */
    public static List<Vec2> fogPatches(ServerPlayer p) {
        return ElementChartData.chart().fogPatches(progress(p), ElementChartData::landing);
    }

    // ---- The flame test --------------------------------------------------------------------------------------

    /** Before the hearth's own use: a burnable item on an idle hearth is held to its flame. */
    static void onUse(UseItemOnBlockEvent e) {
        if (e.getUsePhase() != UseItemOnBlockEvent.UsePhase.BLOCK) return;
        Level level = e.getLevel();
        BlockPos pos = e.getPos();
        if (!level.getBlockState(pos).is(HEARTH)) return;
        if (level.getBlockEntity(pos) instanceof ApplianceBlockEntity be && be.busy()) return;   // a stroke, or taking products
        ElementChartData.Entry entry = ElementChartData.flameOf(e.getItemStack());
        if (entry == null) return;
        e.cancelWithResult(ItemInteractionResult.sidedSuccess(level.isClientSide));
        if (e.getPlayer() instanceof ServerPlayer sp && level instanceof ServerLevel sl) test(sp, sl, pos, entry);
    }

    /** Holds {@code entry}'s item to the hearth's flame; empty when the hearth is cold. */
    static Optional<ElementChart.Flame> test(ServerPlayer p, ServerLevel level, BlockPos hearth, ElementChartData.Entry entry) {
        if (!lit(level, hearth)) {
            p.displayClientMessage(Component.translatable("exile_core.chemistry.flame.cold"), true);
            return Optional.empty();
        }
        Optional<ElementChart.Flame> shown = ElementChartData.chart().flame(progress(p), entry.symbol());
        if (shown.isEmpty()) return shown;
        ElementChart.Flame f = shown.get();
        double x = hearth.getX() + 0.5, y = hearth.getY() + 0.7, z = hearth.getZ() + 0.5;
        level.sendParticles(ParticleTypes.SMALL_FLAME, x, y, z, 4, 0.1, 0.05, 0.1, 0.005);
        level.sendParticles(entry.flame(), x, y + 0.2, z, 14, 0.12, 0.2, 0.12, 0.02);
        level.playSound(null, hearth, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 0.3f, 1.6f);
        p.displayClientMessage(f.named()
                ? Component.translatable("exile_core.chemistry.flame." + key(f.symbol()))
                : Component.translatable("exile_core.chemistry.flame.unknown"), true);
        if (f.first()) for (Skill s : entry.skills()) ExileXp.award(p, s, ElementChartData.flameXp());
        return shown;
    }

    /** A lit fire touching the hearth (a campfire under it, a furnace beside it): what the lab reads as heat. */
    static boolean lit(Level level, BlockPos hearth) {
        for (Direction d : Direction.values()) {
            BlockPos n = hearth.relative(d);
            BlockState s = level.getBlockState(n);
            if (!s.isAir() && WorkshopScanner.burning(level, n, s)) return true;
        }
        return false;
    }

    // ---- Firsts ----------------------------------------------------------------------------------------------

    /** Isolates every element whose canonical form the player holds for the first time; returns how many. */
    public static int checkFirsts(ServerPlayer p) {
        if (p instanceof FakePlayer || ElementChartData.entries().isEmpty()) return 0;
        Progress progress = progress(p);
        ElementChart chart = ElementChartData.chart();
        int n = 0;
        for (ElementChartData.Entry e : ElementChartData.entries().values()) {
            if (ElementChart.isolated(progress, e.symbol()) || !holds(p.getInventory(), e)) continue;
            if (!chart.isolate(progress, e.symbol())) continue;
            n++;
            for (Skill s : e.skills()) ExileXp.award(p, s, ElementChartData.isolateXp());
            p.displayClientMessage(Component.translatable("exile_core.chemistry.isolated",
                    Component.translatable("exile_core.element." + key(e.symbol()))), true);
            p.playNotifySound(SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.8f, 1.2f);
        }
        return n;
    }

    private static boolean holds(Container inv, ElementChartData.Entry e) {
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (!s.isEmpty() && e.isolates(s)) return true;
        }
        return false;
    }

    static String key(String symbol) { return symbol.toLowerCase(Locale.ROOT); }
}
