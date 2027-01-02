package com.cybersicilian.exile_core.infinity;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.form.FormBehaviours;
import com.cybersicilian.exile_core.multiblock.form.FormedBehaviour;
import com.cybersicilian.exile_core.multiblock.form.FormedEnergyFaces;
import com.cybersicilian.exile_core.multiblock.form.FormedEnergyFaces.Charge;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.util.FakePlayer;

/** A ring around a retained singularity. Each fitted wing must carry its own ingot and be physically complete.
 * A shared pulse pays for the entire load. An unstable ring shuts down before it spends any charge. */
@EventBusSubscriber(modid = ExileCore.MODID)
public final class WorldEngine implements FormedBehaviour {
    static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "world_engine");
    private static final WorldEngine ENGINE = new WorldEngine();
    private static final String CORE = "singularity";
    private static final String POWER = "power";
    static final String OWNER = "EngineOwner";
    private static final java.util.Map<String, String> WINGS = java.util.Map.of(
            "weather", "minecraft:blue_ice", "daylight", "exile_frontier:prismium_block",
            "gravity", "minecraft:obsidian", "time", "minecraft:gold_block",
            "minerals", "minecraft:iron_block", "ecology", "minecraft:grass_block",
            "restoration", "minecraft:crying_obsidian", "seam", "minecraft:amethyst_block");
    private static final int PULSE = 20;
    private static final int CAPACITY = 1_000_000;
    private static final int RANGE = 64;
    private static final ResourceLocation SINGULARITY = EnginePart.ARTIFICIAL_SINGULARITY.id;
    private static final ResourceLocation INGOT = ResourceLocation.parse("avaritia:infinity_ingot");

    @SubscribeEvent public static void setup(FMLCommonSetupEvent event) {
        FormBehaviours.register(ID, ENGINE);
        com.cybersicilian.exile_core.multiblock.form.FormedItemFaces.register(ENGINE,
                (m, level, part) -> switch (part) {
                    case "assembly" -> new EngineAssembly(m);
                    case "terrain" -> new TerrainFeed(m);
                    default -> null;
                }, "terrain");
        FormedEnergyFaces.register(ENGINE, (m, level, part) -> POWER.equals(part)
                ? new Charge(m, POWER, CAPACITY, 32_000) : null);
    }

    private static ItemStack held(FormedMachine m, String port) {
        return ItemStack.parseOptional(m.level().registryAccess(), m.data().getCompound(port));
    }

    private static boolean has(FormedMachine m, String port, ResourceLocation item) {
        return item.equals(BuiltInRegistries.ITEM.getKey(held(m, port).getItem()));
    }

    /** A wing is built outward from its socket. The same test works after any quarter turn. */
    private static boolean wing(FormedMachine m, String port, String material) {
        var socket = m.layout().cellsOf(port).getFirst();
        BlockPos first = m.worldPos(socket);
        int dx = Integer.signum(socket.dx());
        int dz = dx == 0 ? Integer.signum(socket.dz()) : 0;
        var block = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(material));
        if (block == net.minecraft.world.level.block.Blocks.AIR) return false;
        for (int length = 1; length <= 3; length++) {
            for (int width = -1; width <= 1; width++) {
                BlockPos foot = first.offset(dx * length - dz * width, 0, dz * length + dx * width);
                if (!m.level().hasChunkAt(foot) || !m.level().getBlockState(foot).is(block)) return false;
                if (width == 0 && !m.level().getBlockState(foot.above()).is(net.minecraft.world.level.block.Blocks.SEA_LANTERN))
                    return false;
            }
        }
        return true;
    }

    private static int load(FormedMachine m) {
        int demand = 0;
        for (String port : WINGS.keySet()) if (fitted(m, port)) demand += 4;
        if (fitted(m, "weather") && fitted(m, "daylight")) demand += 2;
        if (fitted(m, "gravity") && fitted(m, "time")) demand += 2;
        if (fitted(m, "minerals") && fitted(m, "ecology")) demand += 2;
        if (fitted(m, "restoration") && fitted(m, "seam")) demand += 2;
        return demand;
    }

    static boolean fitted(FormedMachine m, String port) {
        return WINGS.containsKey(port) && m.data().contains(port) && has(m, port, INGOT);
    }

    private static int stability(FormedMachine m) {
        int limit = 6;
        int ceiling = 30;
        if (has(m, "northCoil", INGOT)) ceiling += 5;
        if (has(m, "southCoil", INGOT)) ceiling += 5;
        for (var anchor : m.layout().cellsOf("brace")) {
            BlockPos p = m.worldPos(anchor).above();
            if (!m.level().hasChunkAt(p) || !m.level().getBlockState(p).is(net.minecraft.world.level.block.Blocks.BEACON))
                continue;
            limit += 2;
            for (int y = 1; y <= 4; y++) {
                if (!m.level().getBlockState(p.above(y)).is(net.minecraft.world.level.block.Blocks.DIAMOND_BLOCK)) break;
                limit += 2;
            }
        }
        return Math.min(limit, ceiling);
    }

    private static boolean ready(FormedMachine m) {
        if (!has(m, CORE, SINGULARITY) || load(m) > stability(m) || new EngineAssembly(m).missing() != null)
            return false;
        for (var entry : WINGS.entrySet())
            if (fitted(m, entry.getKey()) && !wing(m, entry.getKey(), entry.getValue())) return false;
        return true;
    }

    @Override public boolean ticks() { return true; }

    @Override public void serverTick(FormedMachine m) {
        long now = m.level().getGameTime();
        int demand = load(m);
        if (demand == 0 || !ready(m) || !com.cybersicilian.exile_core.multiblock.panel.MachineSettings.running(m)) {
            stop(m);
            return;
        }
        boolean pay = m.data().getLong("paidUntil") <= now;
        if (pay && Charge.stored(m, POWER) < 4_000 * demand) {
            stop(m);
            return;
        }
        if (!SupplyNetwork.serve(m, SupplyNetwork.enabled(m), pay)) {
            stop(m);
            if (m.level() instanceof net.minecraft.server.level.ServerLevel level && now % 20 == 0)
                EngineDisplay.fault(m, level);
            return;
        }
        if (pay) {
            Charge.spend(m, POWER, 4_000 * demand);
            m.data().putLong("paidUntil", now + PULSE);
            m.changed();
        }
        InfinityField.index(m);
        if (m.level() instanceof net.minecraft.server.level.ServerLevel level && now % 4 == 0) {
            if (!m.data().getBoolean("displaying")) {
                m.data().putBoolean("displaying", true);
                m.changed();
            }
            EngineDisplay.pulse(m, level, demand, now);
        }
        if (fitted(m, "seam")) WorldSeam.travel(m);
        if (fitted(m, "restoration") && now % 10 == 0) Restoration.restore(m, OWNER);
        if (m.level() instanceof net.minecraft.server.level.ServerLevel level && m.data().hasUUID(OWNER)
                && (fitted(m, "minerals") || fitted(m, "ecology"))) {
            var owner = level.getServer().getPlayerList().getPlayer(m.data().getUUID(OWNER));
            WorldEngineEffects.earth(m, level, owner);
        }
    }

    static boolean operating(FormedMachine m, String port, BlockPos pos) {
        return WINGS.containsKey(port) && m.definition().equals(ID) && m.data().getLong("paidUntil") > m.level().getGameTime()
                && SupplyNetwork.connected(m, com.cybersicilian.exile.rules.infinity.SupplyPlan.required(SupplyNetwork.enabled(m)))
                && com.cybersicilian.exile.rules.infinity.FieldRadius.contains(RANGE,
                        pos.getX() - m.controllerPos().getX(), 0, pos.getZ() - m.controllerPos().getZ())
                && fitted(m, port);
    }

    @Override public ItemInteractionResult use(FormedMachine m, String part, Player player, InteractionHand hand,
                                                ItemStack stack, BlockHitResult hit) {
        if (!(player instanceof ServerPlayer operator) || operator instanceof FakePlayer) return ItemInteractionResult.FAIL;
        var data = m.data();
        if (data.hasUUID(OWNER) && !data.getUUID(OWNER).equals(player.getUUID()) && !player.hasPermissions(2)) {
            player.displayClientMessage(Component.translatable("exile_core.infinity.owner"), true);
            return ItemInteractionResult.FAIL;
        }
        if (part.equals("terrain")) {
            var feed = new TerrainFeed(m);
            for (int slot = 0; slot < feed.getSlots(); slot++) {
                if (!feed.isItemValid(slot, stack)) continue;
                stack.setCount(feed.insertItem(slot, stack, false).getCount());
                return ItemInteractionResult.CONSUME;
            }
            if (!stack.isEmpty()) return ItemInteractionResult.FAIL;
            var buckets = feed.extractItem(4, 16, false);
            if (!buckets.isEmpty()) operator.getInventory().placeItemBackInInventory(buckets);
            return ItemInteractionResult.CONSUME;
        }
        if (part.equals("assembly")) {
            var assembly = new EngineAssembly(m);
            for (int i = 0; i < assembly.getSlots(); i++) {
                if (!assembly.isItemValid(i, stack)) continue;
                var rest = assembly.insertItem(i, stack, false);
                stack.setCount(rest.getCount());
                return ItemInteractionResult.CONSUME;
            }
            var shortage = assembly.missing();
            operator.displayClientMessage(shortage == null ? Component.translatable("exile_core.infinity.assembled")
                    : Component.translatable("exile_core.infinity.needs", shortage.stack().getHoverName()), true);
            return ItemInteractionResult.CONSUME;
        }
        if (player.isShiftKeyDown() && stack.isEmpty() && fitted(m, part)) {
            switch (part) {
                case "gravity" -> {
                    boolean normal = data.getBoolean("normalGravity");
                    boolean heavy = data.getBoolean("heavy");
                    data.putBoolean("normalGravity", heavy && !normal);
                    data.putBoolean("heavy", !heavy && !normal);
                }
                case "minerals" -> {
                    if (!WorldEngineEffects.registerDeposit(m, operator)) return ItemInteractionResult.FAIL;
                }
                case "restoration" -> {
                    if (Restoration.survey(m, operator) < 0) return ItemInteractionResult.FAIL;
                }
                case "seam" -> {
                    if (!ready(m)) return ItemInteractionResult.FAIL;
                    WorldSeam.pair(m, operator);
                    return ItemInteractionResult.CONSUME;
                }
                default -> { return ItemInteractionResult.FAIL; }
            }
        } else if (part.equals("dial")) {
            if (!stack.isEmpty()) return ItemInteractionResult.FAIL;
            data.putBoolean("rain", !data.getBoolean("rain"));
        } else if (part.equals(CORE) || WINGS.containsKey(part)
                || part.equals("northCoil") || part.equals("southCoil")) {
            ResourceLocation required = part.equals(CORE) ? SINGULARITY : INGOT;
            ItemStack previous = held(m, part);
            if (previous.isEmpty() && !stack.isEmpty() && BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(required)) {
                data.put(part, stack.copyWithCount(1).save(m.level().registryAccess()));
                stack.shrink(1);
                if (!data.hasUUID(OWNER)) data.putUUID(OWNER, operator.getUUID());
            } else if (!previous.isEmpty() && stack.isEmpty()) {
                data.remove(part);
                if (!data.contains(CORE) && !data.contains("northCoil") && !data.contains("southCoil")
                        && WINGS.keySet().stream().noneMatch(data::contains)) {
                    data.remove(OWNER);
                    data.remove("Structure");
                    data.remove("deposit");
                    data.remove("SeamLink");
                    data.remove("SeamToken");
                }
                operator.getInventory().placeItemBackInInventory(previous);
            } else {
                operator.displayClientMessage(previous.isEmpty()
                        ? Component.translatable("exile_core.infinity.needs", BuiltInRegistries.ITEM.get(required).getDescription())
                        : Component.translatable("exile_core.infinity.busy", previous.getHoverName()), true);
                return ItemInteractionResult.FAIL;
            }
            data.remove("paidUntil");
            stop(m);
        } else if (!part.equals(POWER) && !part.equals("service"))
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        m.changed();
        if (data.contains("serviceFault")) {
            operator.displayClientMessage(Component.translatable("exile_core.infinity.missing_service",
                    Component.translatable("exile_core.infinity." + data.getString("serviceFault"))), true);
            return ItemInteractionResult.CONSUME;
        }
        operator.displayClientMessage(Component.translatable("exile_core.infinity.track", load(m), stability(m),
                Charge.stored(m, POWER), Component.translatable(data.getBoolean("rain")
                        ? "exile_core.infinity.rain" : "exile_core.infinity.clear")), true);
        return ItemInteractionResult.CONSUME;
    }

    private static void stop(FormedMachine m) {
        InfinityField.remove(m);
        if (m.data().getBoolean("displaying")) {
            EngineDisplay.remove(m);
            m.data().remove("displaying");
            m.changed();
        }
    }

    @Override public void unforming(FormedMachine m) {
        stop(m);
        SupplyNetwork.invalidate(m);
        new EngineAssembly(m).release();
        new TerrainFeed(m).release();
        var sockets = new java.util.ArrayList<>(WINGS.keySet());
        sockets.add(CORE);
        sockets.add("northCoil");
        sockets.add("southCoil");
        for (String key : sockets) {
            var stack = held(m, key);
            m.data().remove(key);
            if (!stack.isEmpty()) Block.popResource(m.level(), m.controllerPos().above(), stack);
        }
    }
}
