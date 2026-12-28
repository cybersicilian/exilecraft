package com.cybersicilian.exile_core.power.fusion;

import com.cybersicilian.exile_core.multiblock.form.Bays;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Tell;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.cybersicilian.exile_core.multiblock.form.FormBehaviours;
import com.cybersicilian.exile_core.multiblock.form.FormedBehaviour;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.FormedParts;
import com.cybersicilian.exile_core.multiblock.form.FormedStock;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.sky.LocalSky;
import com.google.gson.JsonObject;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

/**
 * The formed daylight breeder (#2342, {@code exile/multiblocks/daylight_breeder.json}): Act 9, the fusion reactor's fuel.
 * A lithium blanket under glass collectors. Lithium loads on the blanket; while the local sun is up over the collectors
 * ({@link LocalSky#nightAt}: the place's own sun, so latitude and season set the rate) and the sky over each is open,
 * one lithium becomes one unit of tritium every {@code breed_ticks}. The tritium is held here, up to
 * {@code tritium_cap}, until a {@link FusionReactor} whose fuel port this breeder touches draws it ({@link #draw}).
 *
 * <ul>
 *   <li><b>Blanket</b> (the controller): lithium loads; an empty hand reads the tritium held.</li>
 *   <li><b>Collector</b>: an empty hand says whether the sun breeds now, a {@link Why#TIME} mark by night and a
 *       {@link Why#MISSING} mark under a shut sky.</li>
 * </ul>
 * Unformed, the blanket's lithium drops; the tritium is lost.
 */
public final class DaylightBreeder implements FormedBehaviour {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "daylight_breeder");
    public static final String BLANKET = "blanket", COLLECTOR = "collector";
    static final TagKey<Item> LITHIUM_DUST = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "dusts/lithium"));
    static final TagKey<Item> LITHIUM_INGOT = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "ingots/lithium"));
    static final String STOCK = "blanket", TRITIUM = "tritium", NEXT = "next";
    static final int BLANKET_CAP = 64, CHECK_TICKS = 20;
    public static final DaylightBreeder INSTANCE = new DaylightBreeder();

    private DaylightBreeder() {}

    /** Registers itself on the mod bus, so {@code ExileCore} needs no line for it. */
    @EventBusSubscriber(modid = ExileCore.MODID, bus = EventBusSubscriber.Bus.MOD)
    public static final class ModEvents {
        private ModEvents() {}

        @SubscribeEvent
        public static void setup(FMLCommonSetupEvent e) { FormBehaviours.register(ID, INSTANCE); }
    }

    static JsonObject spec() {
        return MultiblockTable.INSTANCE.get(ID)
                .map(d -> GsonHelper.getAsJsonObject(d.properties(), "daylight_breeder", new JsonObject()))
                .orElseGet(JsonObject::new);
    }

    public static int breedTicks() { return Math.max(20, GsonHelper.getAsInt(spec(), "breed_ticks", 1200)); }

    public static int tritiumCap() { return Math.max(1, GsonHelper.getAsInt(spec(), "tritium_cap", 64)); }

    public static boolean lithium(ItemStack stack) { return stack.is(LITHIUM_DUST) || stack.is(LITHIUM_INGOT); }

    public static FormedStock stock(FormedMachine m) {
        return FormedStock.read(m.data(), STOCK, 1, m.level().registryAccess());
    }

    static void save(FormedMachine m, FormedStock s) {
        s.write(m.data(), STOCK, m.level().registryAccess());
        m.changed();
    }

    public static int tritium(FormedMachine m) { return m.data().getInt(TRITIUM); }

    /** Takes up to {@code n} units of tritium out; how many it gave. */
    public static int draw(FormedMachine m, int n) {
        int got = Math.min(Math.max(0, n), tritium(m));
        if (got > 0) {
            m.data().putInt(TRITIUM, tritium(m) - got);
            m.changed();
        }
        return got;
    }

    /** The formed breeder touching {@code port} face to face, if any. */
    public static Optional<FormedMachine> beside(Level level, BlockPos port) {
        for (Direction d : Direction.values()) {
            Optional<FormedMachine> m = FormedParts.master(level, port.relative(d)).<FormedMachine>map(x -> x)
                    .filter(x -> ID.equals(x.definition()));
            if (m.isPresent()) return m;
        }
        return Optional.empty();
    }

    /** Why the sun doesn't breed now, or empty when it does: a shut sky over a collector, or night over the breeder. */
    public static Optional<Why> shaded(FormedMachine m) {
        if (!(m.level() instanceof ServerLevel level)) return Optional.of(Why.MISSING);
        List<BlockPos> collectors = m.layout().cellsOf(COLLECTOR).stream().map(m::worldPos).toList();
        if (collectors.isEmpty()) return Optional.of(Why.MISSING);
        for (BlockPos c : collectors) if (!level.canSeeSky(c.above())) return Optional.of(Why.MISSING);
        return LocalSky.nightAt(level, collectors.get(0)) ? Optional.of(Why.TIME) : Optional.empty();
    }

    @Override
    public Tell tell(FormedMachine m, String part) {
        return BLANKET.equals(part)
                ? Tell.Reading.of(Tell.Dial.of(Cue.Gauge.FILL, tritium(m) / (double) tritiumCap(), new ItemStack(Items.GLASS_BOTTLE)))
                : null;
    }

    @Override
    public ItemInteractionResult use(FormedMachine m, String part, Player player, InteractionHand hand, ItemStack stack, BlockHitResult hit) {
        if (!(m.level() instanceof ServerLevel)) return ItemInteractionResult.SUCCESS;
        ServerPlayer sp = player instanceof ServerPlayer p ? p : null;
        BlockPos at = hit.getBlockPos();
        if (COLLECTOR.equals(part) && stack.isEmpty()) {
            Optional<Why> why = shaded(m);
            if (sp != null) {
                if (why.isPresent()) Cue.no(sp, at, why.get());
                else Cue.glance(sp, at, Cue.Gauge.TIME, 1.0, new ItemStack(Items.SUNFLOWER));
            }
            return ItemInteractionResult.CONSUME;
        }
        if (!BLANKET.equals(part)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (stack.isEmpty()) {
            if (sp != null) Cue.glance(sp, at, Cue.Gauge.FILL, tritium(m) / (double) tritiumCap(), new ItemStack(Items.GLASS_BOTTLE));
            return ItemInteractionResult.CONSUME;
        }
        FormedStock s = stock(m);
        if (load(m, s, stack) == 0 && sp != null) Cue.no(sp, at, lithium(stack) ? Why.FULL : Why.WRONG_TOOL);
        return ItemInteractionResult.CONSUME;
    }

    /** Loads what of {@code stack} the blanket takes (lithium only); how many went on. */
    public static int load(FormedMachine m, FormedStock s, ItemStack stack) {
        if (!lithium(stack)) return 0;
        int moved = s.load(stack, MachinePanels.upgrades(m).stats().scaled(BLANKET_CAP));
        if (moved > 0) save(m, s);
        return moved;
    }

    @Override
    public boolean ticks() { return true; }

    @Override
    public void serverTick(FormedMachine m) {
        if (!(m.level() instanceof ServerLevel level)) return;
        long now = level.getGameTime();
        if (Math.floorMod(now + m.controllerPos().asLong(), CHECK_TICKS) != 0 || now < m.data().getLong(NEXT)) return;
        m.data().putLong(NEXT, now + MachinePanels.upgrades(m).stats().ticks(breedTicks()));
        if (!MachineSettings.running(m) || LocalSky.nightAt(level, m.controllerPos())) return;
        if (shaded(m).isEmpty() && !breed(m)) return;
        int rows = Bays.count(m);
        for (int row = 1; row <= rows; row++) {
            boolean clear = true;
            for (int x = -1; x <= 1; x++) clear &= level.canSeeSky(Bays.at(m, x, 2, row));
            if (clear && !breed(m)) break;
        }
    }

    /** One breeding: one lithium off the blanket becomes one tritium, when there is lithium and room. True if it bred. */
    public static boolean breed(FormedMachine m) {
        FormedStock s = stock(m);
        if (s.count() == 0 || tritium(m) >= tritiumCap()) return false;
        s.use(1);
        m.data().putInt(TRITIUM, tritium(m) + 1);
        save(m, s);
        return true;
    }

    @Override
    public void formed(FormedMachine m) {
        save(m, FormedStock.empty(1));
        m.data().putInt(TRITIUM, 0);
        m.data().putLong(NEXT, m.level().getGameTime() + breedTicks());
    }

    @Override
    public void unforming(FormedMachine m) {
        Level level = m.level();
        BlockPos at = m.controllerPos();
        for (ItemStack l : stock(m).clearBed()) Containers.dropItemStack(level, at.getX() + 0.5, at.getY() + 1, at.getZ() + 0.5, l);
        m.data().remove(STOCK);
        m.data().remove(TRITIUM);
    }
}
