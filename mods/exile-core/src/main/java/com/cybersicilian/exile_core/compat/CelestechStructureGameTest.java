package com.cybersicilian.exile_core.compat;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.multiblock.installation.AssemblySite;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * The first Stellar Fabricator in the operator kit, including Exilecraft's material substitutions (#3755).
 * Use the real CelesTech loader, library and placement code without making Core depend on the optional mod.
 * Only the full pack exercises this trial. No inventory, energy or machine behaviour is mocked.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class CelestechStructureGameTest {
    private static final String ASSEMBLY = "com.crist.celestech.ensamblador.";
    private static final int ASSEMBLER = 12;
    private static final int TICKS = 152;
    private static final int POWER = 40;
    private static final Map<String, Integer> BILL = Map.of(
            "minecraft:copper_ingot", 16, "celestech:containment_crystal", 6,
            "minecraft:redstone", 16, "minecraft:fire_charge", 4,
            "alloyed:steel_ingot", 24, "create:mechanical_piston", 8, "alloyed:steel_sheet", 5,
            "exile_core:installation_stellar_spindle", 8);

    private CelestechStructureGameTest() {}

    @GameTest(template = "room7")
    public static void paidFabricatorSurvivesABlockedSiteAndPlacesOnce(GameTestHelper h) {
        for (String mod : List.of("celestech", "create", "alloyed")) {
            if (!ModList.get().isLoaded(mod)) {
                ExileCore.LOGGER.info("Stellar Fabricator trial skipped, missing {}", mod);
                h.succeed();
                return;
            }
        }
        try {
            Class<?> blueprint = Class.forName("com.crist.celestech.guia.Plano");
            Object plan = blueprint.getField("FABRICADOR").get(null);
            Class<?> machine = Class.forName(ASSEMBLY + "CargadorEstructurasBE");
            BlockPos origin = h.absolutePos(new BlockPos(1, 1, 1));
            Object loader = machine.getMethod("ponerEntero", Level.class, BlockPos.class).invoke(null, h.getLevel(), origin);
            h.assertTrue(loader != null && (boolean) machine.getMethod("isFormado").invoke(loader), "incomplete 2×2 loader");
            checkQuotes(h, blueprint, loader);
            machine.getMethod("elegirParaPruebas", blueprint, int.class).invoke(loader, plan, 1);
            ItemStack assembler = pack(h, origin, loader);
            place(h, assembler, (String) blueprint.getMethod("id").invoke(plan));
        } catch (ReflectiveOperationException e) {
            throw new GameTestAssertException("CelesTech loader or placement failed: " + e + " (" + e.getCause() + ")");
        }
        h.succeed();
    }

    /** Compare every legal direct selection, including combined wall charges, tier stock and actual stack limits. */
    private static void checkQuotes(GameTestHelper h, Class<?> blueprint, Object loader) throws ReflectiveOperationException {
        JsonObject reference;
        try (var input = CelestechStructureGameTest.class.getResourceAsStream("/assets/exile_core/loader_stock.json")) {
            if (input == null) throw new GameTestAssertException("missing loader stock reference");
            reference = JsonParser.parseReader(new InputStreamReader(input, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (IOException e) {
            throw new GameTestAssertException("unreadable loader reference " + e);
        }
        Class<?> costs = Class.forName(ASSEMBLY + "CosteEstructura");
        Class<?> machine = loader.getClass();
        Method select = machine.getMethod("elegirParaPruebas", blueprint, int.class);
        Method quote = machine.getMethod("coste");
        Method cells = Class.forName(ASSEMBLY + "Colocacion")
                .getMethod("celdas", blueprint, BlockPos.class, Direction.class);
        Method status = machine.getMethod("motivo");
        var tray = (ItemStackHandler) machine.getMethod("inventario").invoke(loader);
        h.assertTrue(tray.insertItem(ASSEMBLER, stack("celestech:structure_assembler", 1), false).isEmpty(),
                "could not seat the assembler");
        Method ticks = costs.getMethod("ticks", blueprint, int.class);
        Method power = costs.getMethod("energiaPorTick", int.class);
        int[] rates = {40, 150, 500, 1500, 3000};
        int tested = 0;
        for (Object plan : blueprint.getEnumConstants()) {
            Block controller = (Block) blueprint.getMethod("controlador").invoke(plan);
            String host = BuiltInRegistries.BLOCK.getKey(controller).toString();
            if (!reference.has(host)) continue;
            JsonObject row = reference.remove(host).getAsJsonObject();
            int first = (int) blueprint.getMethod("tierMinimo").invoke(plan);
            int walls = (int) blueprint.getMethod("paredes").invoke(plan);
            h.assertTrue(row.get("tier").getAsInt() == first && row.get("walls").getAsInt() == walls,
                    host + " has tier " + first + " and " + walls + " walls");
            checkSite(h, host, cells, plan);
            for (int tier = first; tier <= 5; tier++) {
                String name = host + " tier " + tier;
                var expected = new HashMap<String, Integer>();
                addCosts(expected, row.getAsJsonObject("base"));
                addCosts(expected, row.getAsJsonObject("tiers").getAsJsonObject(Integer.toString(tier)));
                var actual = new HashMap<String, Integer>();
                int slots = 0;
                select.invoke(loader, plan, tier);
                for (var entry : (List<?>) quote.invoke(loader)) {
                    ItemStack stack = (ItemStack) entry;
                    h.assertFalse(stack.isEmpty(), name + " has empty stock");
                    ItemStack remaining = stack.copy();
                    while (!remaining.isEmpty()) {
                        h.assertTrue(slots < ASSEMBLER, name + " needs a larger tray");
                        int size = remaining.getCount();
                        remaining = tray.insertItem(slots++, remaining, false);
                        h.assertTrue(remaining.getCount() < size, name + " refused " + stack);
                    }
                    actual.merge(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(), stack.getCount(), Integer::sum);
                }
                h.assertTrue(actual.equals(expected), name + " costs " + actual + ", expected " + expected);
                h.assertTrue((int) status.invoke(loader) == 0, name + " refused the exact payment");
                tray.extractItem(slots - 1, 1, false);
                h.assertTrue((int) status.invoke(loader) == 3, name + " accepted a short payment");
                for (int slot = 0; slot < slots; slot++) tray.extractItem(slot, 64, false);
                h.assertTrue((int) ticks.invoke(null, plan, tier) == 100 + 4 * walls
                        && (int) power.invoke(null, tier) == rates[tier - 1], name + " time or FE changed");
                tested++;
            }
        }
        tray.extractItem(ASSEMBLER, 1, false);
        h.assertTrue(reference.isEmpty() && tested == 73, "checked " + tested + " quotes, missing " + reference.keySet());
    }

    /** Include decorative hitboxes and required air. Counting just the paid shell misses overhead obstructions. */
    private static void checkSite(GameTestHelper h, String host, Method cells, Object plan)
            throws ReflectiveOperationException {
        AssemblySite expected = AssemblySite.find(host).site();
        for (Direction side : Direction.Plane.HORIZONTAL) {
            Set<?> offsets = (Set<?>) cells.invoke(null, plan, BlockPos.ZERO, side);
            int west = 0, east = 0, north = 0, south = 0, height = 1;
            for (Object point : offsets) {
                var pos = (BlockPos) point;
                int x = pos.getX(), z = pos.getZ();
                int forward = x * side.getStepX() + z * side.getStepZ();
                int right = z * side.getStepX() - x * side.getStepZ();
                h.assertTrue(pos.getY() >= 0, host + " extends below the controller");
                west = Math.max(west, -right);
                east = Math.max(east, right);
                north = Math.max(north, forward);
                south = Math.max(south, -forward);
                height = Math.max(height, pos.getY() + 1);
            }
            var actual = new AssemblySite(west, east, north, south, height, offsets.size());
            h.assertTrue(actual.equals(expected), host + " facing " + side + " needs " + actual + ", expected " + expected);
        }
    }

    private static void addCosts(Map<String, Integer> bill, JsonObject items) {
        items.entrySet().forEach(line -> bill.merge(line.getKey(), line.getValue().getAsInt(), Integer::sum));
    }

    private static ItemStack pack(GameTestHelper h, BlockPos at, Object loader) throws ReflectiveOperationException {
        Class<?> type = loader.getClass();
        var stock = (ItemStackHandler) type.getMethod("inventario").invoke(loader);
        Method status = type.getMethod("motivo"), tick = type.getMethod("tickServidor");
        var bill = new HashMap<String, Integer>();
        for (Object cost : (List<?>) type.getMethod("coste").invoke(loader)) {
            ItemStack stack = (ItemStack) cost;
            bill.merge(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(), stack.getCount(), Integer::sum);
        }
        h.assertTrue(BILL.equals(bill), "tier one needs a different material list: " + bill);
        h.assertTrue((int) status.invoke(loader) == 1, "loader accepted a missing assembler");
        h.assertTrue(stock.insertItem(ASSEMBLER, stack("celestech:structure_assembler", 1), false).isEmpty(),
                "could not insert an empty structure assembler");
        h.assertTrue((int) status.invoke(loader) == 3, "loader accepted an empty materials tray");
        int position = 0;
        for (var line : BILL.entrySet()) {
            ItemStack stack = stack(line.getKey(), line.getValue());
            h.assertTrue(stock.insertItem(position++, stack, false).isEmpty(), "tray rejected " + line.getKey());
        }
        h.assertTrue((int) status.invoke(loader) == 0, "operator kit cannot pay for the first machine");
        var energy = h.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, at, Direction.DOWN);
        h.assertTrue(energy != null && energy.getEnergyStored() == 0, "need a fresh loader accepting power from below");
        Method progress = type.getMethod("progresoTicks");
        h.assertTrue((int) type.getMethod("ticksTotales").invoke(loader) == TICKS, "check the 13 walls");
        type.getMethod("ordenarParaPruebas").invoke(loader);
        tick.invoke(loader);
        h.assertTrue((int) progress.invoke(loader) == 0, "loader worked without power");
        h.assertTrue(energy.receiveEnergy(POWER * (TICKS - 1), false) == POWER * (TICKS - 1), "power refused");
        for (int i = 0; i < TICKS; i++) tick.invoke(loader);
        h.assertTrue((int) progress.invoke(loader) == TICKS - 1 && energy.getEnergyStored() == 0,
                "job did not pause one paid tick from completion");
        Method total = Class.forName(ASSEMBLY + "Biblioteca").getMethod("total", ItemStack.class);
        h.assertTrue((int) total.invoke(null, stock.getStackInSlot(ASSEMBLER)) == 0, "delivered an unpaid package");
        energy.receiveEnergy(POWER, false);
        tick.invoke(loader);
        for (int i = 0; i < ASSEMBLER; i++) h.assertTrue(stock.getStackInSlot(i).isEmpty(), "unspent input in slot " + i);
        ItemStack packed = stock.extractItem(ASSEMBLER, 1, false);
        h.assertTrue(energy.getEnergyStored() == 0 && (int) total.invoke(null, packed) == 1, "missing paid package");
        return packed;
    }

    private static ItemStack stack(String id, int count) {
        var key = ResourceLocation.parse(id);
        if (!BuiltInRegistries.ITEM.containsKey(key)) throw new GameTestAssertException("missing item " + id);
        return new ItemStack(BuiltInRegistries.ITEM.get(key), count);
    }

    private static void place(GameTestHelper h, ItemStack assembler, String id) throws ReflectiveOperationException {
        Class<?> library = Class.forName(ASSEMBLY + "Biblioteca");
        Method choose = library.getMethod("elegir", ItemStack.class, String.class, int.class);
        Method count = library.getMethod("cantidad", ItemStack.class, String.class, int.class);
        Method build = Class.forName(ASSEMBLY + "Colocacion").getMethod("colocar", ServerPlayer.class, BlockPos.class, Direction.class);
        h.assertTrue((boolean) choose.invoke(null, assembler, id, 1), "tier one absent from library");
        BlockPos center = h.absolutePos(new BlockPos(4, 1, 4));
        ServerPlayer player = MockPlayers.join(h, "Fabricator");
        try {
            MockPlayers.trained(player, center.north(2), Skill.ENGINEERING, 65);
            player.setItemInHand(InteractionHand.MAIN_HAND, assembler);
            BlockPos roof = center.above(2); // top hitbox, beyond the two paid wall courses
            h.getLevel().setBlockAndUpdate(roof, Blocks.STONE.defaultBlockState());
            h.assertFalse((boolean) build.invoke(null, player, center, Direction.NORTH), "built through a low roof");
            h.assertTrue(h.getLevel().getBlockState(roof).is(Blocks.STONE)
                    && (int) count.invoke(null, assembler, id, 1) == 1, "failed placement damaged the roof or spent a package");
            h.getLevel().removeBlock(roof, false);
            h.assertTrue((boolean) build.invoke(null, player, center, Direction.NORTH), "open 3×3×3 site was rejected");
            h.assertTrue(h.getLevel().getBlockState(center).is(BuiltInRegistries.BLOCK.get(
                    ResourceLocation.parse("celestech:stellar_fabricator"))), "wrong controller at the centre");
            h.assertTrue((int) count.invoke(null, assembler, id, 1) == 0, "Survival kept the package after placement");
        } finally {
            MockPlayers.leave(player);
        }
    }
}
