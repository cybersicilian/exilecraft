package com.cybersicilian.exile_core.compat;

import com.cybersicilian.exile_core.ExileCore;
import java.lang.reflect.Method;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Sculk hears pack machines (#1487; design call 11 in docs/progression/design-calls-vanilla-systems.md). The verb is
 * <i>listen for a machine</i>: a running machine sends the {@code exile_core:machine_hum} game event every
 * {@value #EVERY} ticks, staggered by position so a factory does not post on one tick. The event is in
 * {@code #minecraft:vibrations} (sculk sensors hear it) and {@code #minecraft:warden_can_listen} (so a running machine
 * draws the Warden), and its vibration frequency is {@value #FREQUENCY} through NeoForge's
 * {@code vibration_frequencies} data map, so a calibrated sensor set to it reads machines as a wireless in-world
 * signal. Wool hides a machine as it hides any vibration ({@code #minecraft:occludes_vibration_signals}).
 *
 * <p>Who hums: a Create kinetic block in {@link #HUMS} while it turns (from {@code mixin/compat/create/SmartTickerMixin},
 * which already runs on every Create machine's tick), and any Oritech block entity whose {@code isActivelyWorking()}
 * says so (from {@code mixin/compat/oritech/OritechHumMixin}). Shafts, cogs and belts stay quiet: only the tag's
 * machines hum. Off the beat the hook is one modulo; on it, a tag check, then the post. Server only.
 */
public final class MachineHum {
    /** Ticks between one machine's hums (two seconds). */
    public static final int EVERY = 40;
    /** The calibrated-sensor frequency, kept in step with {@code data/neoforge/data_maps/game_event/vibration_frequencies.json}. */
    public static final int FREQUENCY = 14;
    /** How far (blocks) the hum carries to a listener; a sculk sensor's own reach (8) still applies. */
    static final int RADIUS = 16;

    static final DeferredRegister<GameEvent> EVENTS = DeferredRegister.create(Registries.GAME_EVENT, ExileCore.MODID);
    public static final DeferredHolder<GameEvent, GameEvent> HUM = EVENTS.register("machine_hum", () -> new GameEvent(RADIUS));
    /** The Create machines that hum while they turn ({@code data/exile_core/tags/block/machine_hum.json}). */
    public static final TagKey<Block> HUMS = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "machine_hum"));

    private static final ClassValue<Method> WORKING = new ClassValue<>() {
        @Override protected Method computeValue(Class<?> type) {
            try {
                Method m = type.getMethod("isActivelyWorking");
                return m.getReturnType() == boolean.class ? m : null;
            } catch (NoSuchMethodException e) {
                return null;
            }
        }
    };

    private MachineHum() {}

    static void init(IEventBus modBus) { EVENTS.register(modBus); }

    /** Whether {@code pos} is on its hum beat this tick, on a server: the cheap first test of every hook. */
    public static boolean due(Level level, BlockPos pos) {
        return !level.isClientSide && Math.floorMod(level.getGameTime() + pos.asLong(), EVERY) == 0;
    }

    /** A Create machine at {@code pos} on its beat, turning: it hums if its block is one of {@link #HUMS}. */
    public static void turning(Level level, BlockPos pos, BlockState state) {
        if (state.is(HUMS)) hum(level, pos, state);
    }

    /** An Oritech block entity's tick ended: on its beat, it hums if it reports itself at work. */
    public static void ticked(BlockEntity be) {
        Level level = be.getLevel();
        if (level == null || !due(level, be.getBlockPos())) return;
        Method m = WORKING.get(be.getClass());
        if (m == null) return;
        try {
            if ((boolean) m.invoke(be)) hum(level, be.getBlockPos(), be.getBlockState());
        } catch (ReflectiveOperationException | RuntimeException broken) {
            // a fork change: the machine stays quiet, nothing else breaks
        }
    }

    /** Sends the hum from {@code pos}. */
    public static void hum(Level level, BlockPos pos, BlockState state) {
        level.gameEvent(HUM, pos, GameEvent.Context.of(state));
    }
}
