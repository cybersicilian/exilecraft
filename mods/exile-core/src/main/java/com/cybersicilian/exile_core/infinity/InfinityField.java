package com.cybersicilian.exile_core.infinity;

import com.cybersicilian.exile.rules.infinity.FieldRadius;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.form.FormBehaviours;
import com.cybersicilian.exile_core.multiblock.form.FormedBehaviour;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.util.FakePlayer;

/** The formed master owns both physical stacks. The index holds only positions and expires when ticking stops. */
@EventBusSubscriber(modid = ExileCore.MODID)
public final class InfinityField implements FormedBehaviour {
    private static final String RELIC = "relic";
    private static final String INGOT = "infinity";
    static final String OWNER = "InfinityOwner";
    private static final String RANGE = "InfinityRadius";
    private static final ResourceLocation INFINITY = ResourceLocation.fromNamespaceAndPath("avaritia", "infinity_ingot");
    private static final Map<Level, Map<BlockPos, Long>> LIVE = new WeakHashMap<>();
    private final ResourceLocation relic;

    private InfinityField(String material) {
        relic = ResourceLocation.fromNamespaceAndPath("exile_frontier", material);
    }

    @SubscribeEvent
    public static void setup(FMLCommonSetupEvent event) {
        FormBehaviours.register(id("winterheart"), new InfinityField("frostmaw_core"));
        FormBehaviours.register(id("deep_silence"), new InfinityField("warden_carapace"));
        FormBehaviours.register(id("atmospheric_engine"), new InfinityField("orrery_gimbal"));
        FormBehaviours.register(id("eternal_hearth"), new InfinityField("keepers_crucible"));
        FormBehaviours.register(id("iteration_engine"), new InfinityField("wakesteel_ingot"));
        FormBehaviours.register(id("world_seam"), new InfinityField("dragon_membrane"));
        FormBehaviours.register(id("infinite_coupling"), new InfinityField("drawsteel_ingot"));
        for (var service : com.cybersicilian.exile.rules.infinity.SupplyPlan.Service.values()) {
            var field = FormBehaviours.of(id(service.machine)).orElseThrow();
            com.cybersicilian.exile_core.multiblock.form.FormedItemFaces.register(field,
                    (m, level, part) -> part.equals("service") ? new ServiceMedia(m, service)
                            : EngineProduction.face(m, part), "delivery");
            com.cybersicilian.exile_core.multiblock.form.FormedEnergyFaces.register(field, (m, level, part) ->
                    part.equals("power") ? new com.cybersicilian.exile_core.multiblock.form.FormedEnergyFaces.Charge(
                            m, SupplyNetwork.POWER, 128_000, 8_000) : null);
        }
    }

    static ResourceLocation id(String name) {
        return ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, name);
    }

    private static ItemStack held(FormedMachine machine, String port) {
        return ItemStack.parseOptional(machine.level().registryAccess(), machine.data().getCompound(port));
    }

    private static int radius(FormedMachine machine) {
        return FieldRadius.read(machine.data().getInt(RANGE));
    }

    static boolean poweredAt(FormedMachine machine) {
        return FormBehaviours.of(machine.definition()).orElse(null) instanceof InfinityField field && field.powered(machine);
    }

    private boolean powered(FormedMachine machine) {
        return com.cybersicilian.exile_core.multiblock.panel.MachineSettings.running(machine)
                && BuiltInRegistries.ITEM.getKey(held(machine, RELIC).getItem()).equals(relic)
                && BuiltInRegistries.ITEM.getKey(held(machine, INGOT).getItem()).equals(INFINITY);
    }

    @Override public boolean ticks() { return true; }

    @Override public void serverTick(FormedMachine machine) {
        if (machine.data().contains(INGOT) && machine.data().contains(RELIC) && powered(machine)) {
            if (machine.level().getGameTime() % 20 == 0) EngineProduction.run(machine);
            if (machine.definition().equals(id("world_seam"))) {
                if (powered(machine)) WorldSeam.travel(machine);
            } else if (machine.definition().equals(id("iteration_engine"))) {
                if (machine.level().getGameTime() % 10 == 0 && powered(machine))
                    Restoration.restore(machine, OWNER);
            } else {
                index(machine);
            }
        } else {
            remove(machine);
        }
    }

    static void index(FormedMachine machine) {
        LIVE.computeIfAbsent(machine.level(), level -> new HashMap<>())
                .put(machine.controllerPos(), machine.level().getGameTime());
    }

    static void remove(FormedMachine machine) {
        var active = LIVE.get(machine.level());
        if (active != null) active.remove(machine.controllerPos());
    }

    public static boolean contains(Level level, BlockPos pos, String name) {
        return find(level, pos, name) != null;
    }

    public static Boolean weather(Level level, BlockPos pos) {
        var engine = find(level, pos, "weather");
        if (engine == null) engine = find(level, pos, "atmospheric_engine");
        return engine == null ? null : engine.data().getBoolean("rain");
    }

    public static net.minecraft.world.phys.Vec3 wind(Level level, BlockPos pos) {
        var engine = find(level, pos, "atmospheric_engine");
        if (engine == null) return null;
        var data = engine.data();
        var direction = net.minecraft.core.Direction.from2DDataValue(data.getInt("windDirection"));
        double speed = data.getInt("windStrength") * 0.05;
        return new net.minecraft.world.phys.Vec3(direction.getStepX() * speed, 0, direction.getStepZ() * speed);
    }

    static FormedMasterBlockEntity find(Level level, BlockPos pos, String name) {
        if (!(level instanceof ServerLevel server) || !server.getServer().isSameThread()) return null;
        var active = LIVE.get(level);
        if (active == null) return null;
        long now = level.getGameTime();
        var it = active.entrySet().iterator();
        while (it.hasNext()) {
            var entry = it.next();
            BlockPos center = entry.getKey();
            if (entry.getValue() < now - 1 || !level.hasChunkAt(center)) {
                it.remove();
                continue;
            }
            if (!FieldRadius.contains(FieldRadius.MAX, pos.getX() - center.getX(),
                    0, pos.getZ() - center.getZ())) continue;
            if (!(level.getBlockEntity(center) instanceof FormedMasterBlockEntity master)
                    || master.unforming()) continue;
            if (master.definition().equals(WorldEngine.ID)) {
                if (WorldEngine.operating(master, name, pos)) return master;
                continue;
            }
            if (!master.definition().equals(id(name))) continue;
            int dy = name.equals("atmospheric_engine") ? 0 : pos.getY() - center.getY();
            if (FieldRadius.contains(radius(master), pos.getX() - center.getX(), dy,
                    pos.getZ() - center.getZ()) && FormBehaviours.of(master.definition()).orElse(null)
                    instanceof InfinityField field && field.powered(master)) return master;
        }
        return null;
    }

    @Override
    public ItemInteractionResult use(FormedMachine machine, String port, Player player, InteractionHand hand,
                                     ItemStack stack, BlockHitResult hit) {
        if (!(player instanceof ServerPlayer operator) || player instanceof FakePlayer) return ItemInteractionResult.FAIL;
        boolean weatherControl = machine.definition().equals(id("atmospheric_engine"))
                && (port.equals("direction") || port.equals("strength") || port.equals("rain"));
        if (port.equals("service") || port.equals("power")) {
            var media = ServiceMedia.of(machine);
            if (!stack.isEmpty()) {
                if (!port.equals("service") || !media.isItemValid(0, stack))
                    return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
                stack.setCount(media.insertItem(0, stack, false).getCount());
                return ItemInteractionResult.CONSUME;
            }
            operator.displayClientMessage(Component.translatable("exile_core.infinity.service",
                    com.cybersicilian.exile_core.multiblock.form.FormedEnergyFaces.Charge.stored(machine, SupplyNetwork.POWER),
                    media.required().getHoverName(), media.units(),
                    Component.translatable(powered(machine) ? "exile_core.infinity.connected" : "exile_core.infinity.stopped")), true);
            return ItemInteractionResult.CONSUME;
        }
        boolean link = machine.definition().equals(id("world_seam")) && port.equals("link");
        boolean survey = machine.definition().equals(id("iteration_engine")) && port.equals("survey");
        if (!port.equals(RELIC) && !port.equals(INGOT) && !port.equals("range") && !weatherControl && !survey && !link)
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        var state = machine.data();
        if (state.hasUUID(OWNER) && !state.getUUID(OWNER).equals(player.getUUID()) && !player.hasPermissions(2)) {
            player.displayClientMessage(Component.translatable("exile_core.infinity.owner"), true);
            return ItemInteractionResult.FAIL;
        }
        if (link) {
            if (!stack.isEmpty() || !powered(machine)) return ItemInteractionResult.FAIL;
            WorldSeam.pair(machine, operator);
            return ItemInteractionResult.CONSUME;
        }
        if (survey) {
            if (!stack.isEmpty() || !powered(machine)) return ItemInteractionResult.FAIL;
            int count = Restoration.survey(machine, operator);
            operator.displayClientMessage(count < 0
                    ? Component.translatable("exile_core.infinity.survey_failed")
                    : Component.translatable("exile_core.infinity.survey", count), true);
            return ItemInteractionResult.CONSUME;
        }
        if (weatherControl) {
            if (!stack.isEmpty()) return ItemInteractionResult.FAIL;
            switch (port) {
                case "direction" -> state.putInt("windDirection", (state.getInt("windDirection") + 1) % 4);
                case "strength" -> state.putInt("windStrength", (state.getInt("windStrength") + 1) % 5);
                case "rain" -> state.putBoolean("rain", !state.getBoolean("rain"));
            }
            machine.changed();
            var direction = net.minecraft.core.Direction.from2DDataValue(state.getInt("windDirection"));
            operator.displayClientMessage(Component.translatable("exile_core.infinity.wind",
                    Component.translatable("exile_core.infinity." + direction.getName()),
                    state.getInt("windStrength"), Component.translatable(state.getBoolean("rain")
                            ? "exile_core.infinity.rain" : "exile_core.infinity.clear")), true);
            return ItemInteractionResult.CONSUME;
        }
        if (port.equals("range")) {
            if (!stack.isEmpty()) return ItemInteractionResult.FAIL;
            state.putInt(RANGE, FieldRadius.next(radius(machine)));
        } else {
            ItemStack installed = held(machine, port);
            ResourceLocation required = port.equals(RELIC) ? relic : INFINITY;
            if (stack.isEmpty() && !installed.isEmpty()) {
                state.remove(port);
                if (!state.contains(RELIC) && !state.contains(INGOT)) {
                    state.remove(OWNER);
                    state.remove("Structure");
                    state.remove("SeamLink");
                    state.remove("SeamToken");
                }
                operator.getInventory().placeItemBackInInventory(installed);
            } else if (!installed.isEmpty()) {
                operator.displayClientMessage(Component.translatable("exile_core.infinity.busy", installed.getHoverName()), true);
                return ItemInteractionResult.FAIL;
            } else if (!stack.isEmpty() && BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(required)) {
                state.put(port, stack.copyWithCount(1).save(machine.level().registryAccess()));
                stack.shrink(1);
                if (!state.hasUUID(OWNER)) state.putUUID(OWNER, operator.getUUID());
            } else {
                operator.displayClientMessage(Component.translatable("exile_core.infinity.needs",
                        BuiltInRegistries.ITEM.get(required).getDescription()), true);
                return ItemInteractionResult.FAIL;
            }
        }
        machine.changed();
        serverTick(machine);
        var title = Component.translatable("exile_core.infinity." + machine.definition().getPath());
        var missing = held(machine, RELIC).isEmpty() ? relic : INFINITY;
        if (machine.definition().equals(id("world_seam"))) {
            operator.displayClientMessage(Component.translatable(powered(machine)
                    ? "exile_core.infinity.seam_ready" : "exile_core.infinity.needs",
                    BuiltInRegistries.ITEM.get(missing).getDescription()), true);
            return ItemInteractionResult.CONSUME;
        }
        if (machine.definition().equals(id("iteration_engine"))) {
            operator.displayClientMessage(Component.translatable(powered(machine)
                    ? "exile_core.infinity.survey_ready" : "exile_core.infinity.needs",
                    BuiltInRegistries.ITEM.get(missing).getDescription()), true);
            return ItemInteractionResult.CONSUME;
        }
        operator.displayClientMessage(powered(machine)
                ? Component.translatable("exile_core.infinity.on", title, radius(machine))
                : Component.translatable("exile_core.infinity.off", title,
                        BuiltInRegistries.ITEM.get(missing).getDescription(), radius(machine)), true);
        return ItemInteractionResult.CONSUME;
    }

    @Override public void unforming(FormedMachine machine) {
        remove(machine);
        EngineProduction.release(machine);
        ServiceMedia.of(machine).release();
        for (String port : new String[]{RELIC, INGOT}) {
            ItemStack item = held(machine, port);
            machine.data().remove(port);
            if (!item.isEmpty()) Block.popResource(machine.level(), machine.controllerPos().above(), item);
        }
    }
}
