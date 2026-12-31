package com.cybersicilian.exile_core.food.husbandry.parlour;

import com.cybersicilian.exile_core.multiblock.form.WorkPass;
import com.cybersicilian.exile_core.multiblock.form.KeptStores;
import com.cybersicilian.exile_core.multiblock.panel.PanelResource;
import com.cybersicilian.exile_core.multiblock.form.Bays;
import com.cybersicilian.exile.rules.multiblock.MultiblockPattern;
import com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeStats;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Tell;
import com.cybersicilian.exile_core.food.FoodStacks;
import com.cybersicilian.exile_core.food.husbandry.Livestock;
import com.cybersicilian.exile_core.food.husbandry.Tending;
import com.cybersicilian.exile_core.multiblock.form.FormBehaviours;
import com.cybersicilian.exile_core.multiblock.form.FormedBehaviour;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.WorkDeadline;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanelSource;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.multiblock.panel.MachineRecord;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.multiblock.panel.PanelSignals.Point;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.MushroomCow;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.IShearable;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * The formed milking parlour (#2350, docs/multiblocks.md § Mekanism and Industrial Foregoing, formed): Act 3, the top
 * tier of husbandry (#316). Its verb: take a penned herd's produce without slaughter. A stall row
 * ({@code exile/multiblocks/milking_parlour.json}) whose working parts are kept real blocks:
 *
 * <ul>
 *   <li><b>Troughs</b> (Animal Feeding Troughs in the back wall): the herd eats there, so husbandry's fed day is set the
 *       usual way ({@link Livestock#ate}); IF's feeder folds in here.</li>
 *   <li><b>Pail rack</b> (a barrel): pails ({@link Livestock#PAILS}) and shears go in; milk, wool and eggs come out.</li>
 *   <li><b>Creep gate</b> (a fence gate): the herd goes in through it, and each round the young are put out through it
 *       (IF's baby separator folds in here). <b>Post</b> (the controller): the plate, and the panel ({@link ParlourPanel}).</li>
 * </ul>
 * Every {@link #CYCLE_TICKS} (shortened by speed upgrades) it makes a round of the stalls. Husbandry's trough-first rule
 * (#2357) holds: only an adult that ate today gives anything. A fed milker gives one pail a day ({@link #MILKED_DAY});
 * a sheep (or any shearable but a mooshroom) is clipped when its wool has regrown, which it does only on fed days; eggs
 * laid in the stalls, which fed hens alone lay, are gathered. A fed mooshroom also gives one bowl of stew a day from
 * a bowl in the rack ({@link #STEWED_DAY}, #2605), as a hand's bowl would. Up to {@link #HEAD} animals a round, times
 * the jobs upgrades. A full rack stops it. A player tending it (near the post, {@link Tending}) earns Husbandry for
 * what each round takes; on its own it trains nobody. Unformed, the troughs, rack and gate stand as they were with what they hold.
 */
public final class MilkingParlour implements FormedBehaviour, MachinePanelSource {
    @Override public boolean acceptsFeed(FormedMachine machine,ItemStack stack) {
        return stack.is(Livestock.PAILS) || stack.is(Items.BOWL) || stack.is(Tags.Items.TOOLS_SHEAR);
    }


    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "milking_parlour");
    static final String TROUGH = "trough", RACK = "rack", GATE = "gate", POST = "post";
    /** Base ticks between rounds: thirty seconds, before upgrades. */
    static final int CYCLE_TICKS = 600;
    static final int CHECK_TICKS = 20;
    /** Animals seen to in a round, before jobs upgrades. */
    static final int HEAD = 4;
    /** On an animal's persistent data: the overworld day the parlour last milked it, plus one (0 is never). */
    static final String MILKED_DAY = "exile_core.parlour_milked";
    /** On a mooshroom's persistent data: the overworld day the parlour last took its stew, plus one (0 is never). */
    static final String STEWED_DAY = "exile_core.parlour_stewed";
    static final String NEXT = "next", PERIOD = "period", FED = "fed", HERD = "herd";
    static final MilkingParlour INSTANCE = new MilkingParlour();

    private MilkingParlour() {}

    /** Registers itself on the mod bus, so {@code ExileCore} needs no line for it. */
    @EventBusSubscriber(modid = ExileCore.MODID, bus = EventBusSubscriber.Bus.MOD)
    public static final class ModEvents {
        private ModEvents() {}

        @SubscribeEvent
        public static void setup(FMLCommonSetupEvent e) { FormBehaviours.register(ID, INSTANCE); }
    }

    /** What one round took; the panel's state reads {@link Step} the same way. */
    record Round(int milk, int stew, int wool, int eggs, int young, Step step) {
        int taken() { return milk + stew + wool + eggs; }
    }

    enum Step { TOOK, EMPTY_STALLS, NONE_FED, NOTHING_DUE, NO_RACK, RACK_FULL }

    /** Read at rest while a player looks (cue/Tell, #2624): the rail shows how much of the herd in the stalls is fed, as a click shows. */
    @Override
    public Tell tell(FormedMachine m, String part) {
        if (!"rail".equals(part) || !(m.level() instanceof ServerLevel level)) return null;
        List<Animal> herd = herd(m, level);
        long fed = herd.stream().filter(Livestock::fed).count();
        return Tell.Reading.of(Tell.Dial.of(Cue.Gauge.FILL, herd.isEmpty() ? 0f : fed / (float) herd.size(), ParlourPanel.trough()));
    }

    @Override
    public ItemInteractionResult use(FormedMachine m, String part, Player player, InteractionHand hand, ItemStack stack, BlockHitResult hit) {
        if (!"rail".equals(part) || !stack.isEmpty()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!(m.level() instanceof ServerLevel level)) return ItemInteractionResult.SUCCESS;
        List<Animal> herd = herd(m, level);
        long fed = herd.stream().filter(Livestock::fed).count();
        if (player instanceof ServerPlayer sp)
            Cue.glance(sp, hit.getBlockPos(), Cue.Gauge.FILL, herd.isEmpty() ? 0f : fed / (float) herd.size(), ParlourPanel.trough());
        return ItemInteractionResult.CONSUME;
    }

    @Override
    public boolean ticks() { return true; }

    @Override
    public void serverTick(FormedMachine m) {
        if (!(m.level() instanceof ServerLevel level)) return;
        long now = level.getGameTime();
        if (Math.floorMod(now + m.controllerPos().asLong(), CHECK_TICKS) == 0) {
            List<Animal> herd = herd(m, level);
            m.data().putInt(HERD, herd.size());
            m.data().putInt(FED, (int) herd.stream().filter(Livestock::fed).count());
        }
        if (!WorkDeadline.due(now, m.data().getLong(NEXT), m.controllerPos().asLong(), CHECK_TICKS)) return;
        UpgradeStats ups = MachinePanels.upgrades(m).stats();
        int period = ups.ticks(CYCLE_TICKS);
        m.data().putLong(NEXT, now + period);
        m.data().putInt(PERIOD, period);
        if (MachineSettings.running(m)) round(m, level, ups.jobs());
        m.changed();
    }

    /** One round of the stalls: put the young out, then milk, clip and gather from up to {@code HEAD * jobs} fed adults. */
    static Round round(FormedMachine m, ServerLevel level, int jobs) {
        int young = sortYoung(m, level);
        IItemHandler rack = rack(m, level);
        if (rack == null) return new Round(0, 0, 0, 0, young, Step.NO_RACK);
        var pass = new WorkPass(m);
        int eggs = gatherEggs(m, level, rack, pass);
        List<Animal> herd = herd(m, level);
        if (herd.isEmpty()) return done(m, level, pass, new Round(0, 0, 0, eggs, young, eggs > 0 ? Step.TOOK : Step.EMPTY_STALLS));
        long today = FoodStacks.today(level);
        int milk = 0, stew = 0, wool = 0, seen = 0, fed = 0;
        int headLimit = HEAD * Math.max(1, jobs) * (1 + Bays.count(m));
        boolean full = false;
        for (Animal a : herd) {
            if (seen >= headLimit) break;
            if (!Livestock.fed(a)) continue;
            fed++;
            boolean due = false;
            if (a.getType().is(Livestock.MILKED) && a.getPersistentData().getLong(MILKED_DAY) != today + 1) {
                due = true;
                switch (draw(a, level, rack, pass, it -> it.is(Livestock.PAILS))) {
                    case TOOK -> { milk++; a.getPersistentData().putLong(MILKED_DAY, today + 1); }
                    case FULL -> full = true;
                    case NONE -> {}
                }
            }
            if (!full && a instanceof MushroomCow && a.getPersistentData().getLong(STEWED_DAY) != today + 1) {
                due = true;
                switch (draw(a, level, rack, pass, it -> it.is(Items.BOWL))) {
                    case TOOK -> { stew++; a.getPersistentData().putLong(STEWED_DAY, today + 1); }
                    case FULL -> full = true;
                    case NONE -> {}
                }
            }
            if (!full && shearable(a, level)) {
                due = true;
                switch (shear(a, level, rack, pass)) {
                    case TOOK -> wool++;
                    case FULL -> full = true;
                    case NONE -> {}
                }
            }
            if (due) seen++;
            if (full) break;
        }
        Step step = milk + stew + wool + eggs > 0 ? Step.TOOK : full ? Step.RACK_FULL : fed == 0 ? Step.NONE_FED : Step.NOTHING_DUE;
        return done(m, level, pass, new Round(milk, stew, wool, eggs, young, step));
    }

    private static Round done(FormedMachine m, ServerLevel level, WorkPass pass, Round r) {
        if (r.taken() > 0) {
            pass.finish(m.data().getInt(PERIOD));
            MachineRecord.add(m, r.taken());
            Tending.pay(m, level, Tending.PARLOUR, r.taken());
            level.playSound(null, m.controllerPos(), r.milk() + r.stew() > 0 ? SoundEvents.COW_MILK : SoundEvents.SHEEP_SHEAR, SoundSource.BLOCKS, 0.6f, 1.0f);
        }
        m.changed();
        return r;
    }

    private enum Took { TOOK, FULL, NONE }

    /**
     * Draws from one fed animal with a {@code vessel} from the rack (a pail for milk, a bowl for a mooshroom's stew), as
     * a hand would ({@code mobInteract}), so Meadow's milkers work too. It took something if anything came back that
     * isn't the vessel.
     */
    private static Took draw(Animal a, ServerLevel level, IItemHandler rack, WorkPass pass, Predicate<ItemStack> vessel) {
        int slot = find(rack, vessel);
        if (slot < 0) return Took.NONE;
        if (!hasRoom(rack)) return Took.FULL;
        var hand = FakePlayerFactory.get(level, new com.mojang.authlib.GameProfile(
                java.util.UUID.fromString("92d42ecf-6ee2-423d-a224-3193af5fb163"), "[ExileParlour]"));
        if (!hand.getInventory().isEmpty()) return Took.NONE;
        ItemStack pail = rack.extractItem(slot, 1, false);
        if (pail.isEmpty()) return Took.NONE;
        var supplied = pail.copy();
        List<ItemStack> got = new ArrayList<>();
        try {
            hand.setItemInHand(InteractionHand.MAIN_HAND, pail);
            a.interact(hand, InteractionHand.MAIN_HAND);
            // The selected inventory slot already is the main hand. Collect it once.
            for (int i = 0; i < hand.getInventory().getContainerSize(); i++) got.add(hand.getInventory().getItem(i).copy());
        } finally {
            hand.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            hand.getInventory().clearContent();
        }
        boolean milked = got.stream().anyMatch(s -> !s.isEmpty() && !vessel.test(s));
        if (milked && got.stream().noneMatch(vessel)) pass.leg(a.blockPosition(), false, supplied, 1);
        for (ItemStack s : got) {
            int stored = put(rack, s, a);
            if (milked && !vessel.test(s)) pass.leg(a.blockPosition(), true, s, stored);
        }
        return milked ? Took.TOOK : Took.NONE;
    }

    private static boolean shearable(Animal a, Level level) {
        return a instanceof IShearable s && !(a instanceof MushroomCow) && s.isShearable(null, new ItemStack(Items.SHEARS), level, a.blockPosition());
    }

    private static int shearsSlot(IItemHandler rack) {
        return find(rack, it -> it.is(Tags.Items.TOOLS_SHEAR));
    }

    /** Clips one animal with shears from the rack, which wear as in a hand; the fleece goes to the rack. */
    private static Took shear(Animal a, ServerLevel level, IItemHandler rack, WorkPass pass) {
        int slot = shearsSlot(rack);
        if (slot < 0 || !(a instanceof IShearable s)) return Took.NONE;
        if (!hasRoom(rack)) return Took.FULL;
        ItemStack shears = rack.extractItem(slot, 1, false);
        if (!s.isShearable(null, shears, level, a.blockPosition())) {
            put(rack, shears, a);
            return Took.NONE;
        }
        List<ItemStack> fleece = s.onSheared(null, shears, level, a.blockPosition());
        shears.hurtAndBreak(1, level, (ServerPlayer) null, item -> {});
        put(rack, shears, a);
        for (ItemStack f : fleece) pass.leg(a.blockPosition(), true, f, put(rack, f, a));
        return fleece.isEmpty() ? Took.NONE : Took.TOOK;
    }

    /** Eggs lying in the stalls go to the rack. */
    private static int gatherEggs(FormedMachine m, ServerLevel level, IItemHandler rack, WorkPass pass) {
        int n = 0;
        for (Pen pen : pens(m)) for (ItemEntity e : level.getEntitiesOfClass(ItemEntity.class, pen.box().inflate(0.5), it -> it.isAlive() && it.getItem().is(Tags.Items.EGGS))) {
            ItemStack left = ItemHandlerHelper.insertItemStacked(rack, e.getItem().copy(), false);
            int accepted = e.getItem().getCount() - left.getCount();
            pass.leg(e.blockPosition(), true, e.getItem(), accepted);
            n += accepted;
            if (left.isEmpty()) e.discard();
            else e.setItem(left);
        }
        return n;
    }

    /** Puts every baby in the stalls out through the creep gate, onto the cell beyond it; how many went. */
    static int sortYoung(FormedMachine m, ServerLevel level) {
        int n = 0;
        for (Pen pen : pens(m)) {
            Vec3 out = pen.exit();
            if (out == null || !level.isLoaded(BlockPos.containing(out))) continue;
            for (Animal a : level.getEntitiesOfClass(Animal.class, pen.box(), Animal::isBaby)) {
                a.teleportTo(out.x, out.y, out.z);
                a.getNavigation().stop();
                n++;
            }
        }
        return n;
    }

    /** The middle of the cell past the gate, on the side away from the stalls. */
    static Optional<Vec3> beyondGate(FormedMachine m) {
        Optional<BlockPos> gate = cell(m, GATE);
        if (gate.isEmpty()) return Optional.empty();
        BlockPos g = gate.get();
        for (MultiblockPattern.Cell c : m.layout().interior()) {
            BlockPos in = m.controllerPos().offset(c.dx(), c.dy(), c.dz());
            if (in.getY() == g.getY() && in.distManhattan(g) == 1) {
                BlockPos past = g.offset(g.getX() - in.getX(), 0, g.getZ() - in.getZ());
                return Optional.of(Vec3.atBottomCenterOf(past));
            }
        }
        return Optional.empty();
    }

    /** The adults and young penned in the stalls. */
    static List<Animal> herd(FormedMachine m, ServerLevel level) {
        List<Animal> herd = new ArrayList<>();
        for (Pen pen : pens(m)) herd.addAll(level.getEntitiesOfClass(Animal.class, pen.box(), a -> a.isAlive() && !a.isBaby()));
        return herd;
    }

    private record Pen(AABB box, Vec3 exit) {}

    private static List<Pen> pens(FormedMachine m) {
        List<Pen> pens = new ArrayList<>();
        pens.add(new Pen(stalls(m), beyondGate(m).orElse(null)));
        int extensions = Bays.count(m);
        for (int i = 1; i <= extensions; i++) {
            int x = 7 * i;
            var box = AABB.encapsulatingFullBlocks(Bays.at(m, x + 1, 0, -2), Bays.at(m, x + 5, 1, -1));
            pens.add(new Pen(box, Vec3.atBottomCenterOf(Bays.at(m, x + 3, 0, 1))));
        }
        return pens;
    }

    /** The stalls' box: the interior cells, two blocks high. */
    static AABB stalls(FormedMachine m) {
        int x0 = Integer.MAX_VALUE, y0 = Integer.MAX_VALUE, z0 = Integer.MAX_VALUE, x1 = Integer.MIN_VALUE, y1 = Integer.MIN_VALUE, z1 = Integer.MIN_VALUE;
        for (MultiblockPattern.Cell c : m.layout().interior()) {
            x0 = Math.min(x0, c.dx()); y0 = Math.min(y0, c.dy()); z0 = Math.min(z0, c.dz());
            x1 = Math.max(x1, c.dx()); y1 = Math.max(y1, c.dy()); z1 = Math.max(z1, c.dz());
        }
        BlockPos o = m.controllerPos();
        if (x0 == Integer.MAX_VALUE) return new AABB(o);
        return new AABB(o.getX() + x0, o.getY() + y0, o.getZ() + z0, o.getX() + x1 + 1, o.getY() + y1 + 2, o.getZ() + z1 + 1);
    }

    private static int find(IItemHandler h, Predicate<ItemStack> want) {
        for (int i = 0; i < h.getSlots(); i++) if (want.test(h.getStackInSlot(i))) return i;
        return -1;
    }

    /** Whether the rack has an empty slot for what a round takes. */
    static boolean hasRoom(IItemHandler h) {
        for (int i = 0; i < h.getSlots(); i++) if (h.getStackInSlot(i).isEmpty()) return true;
        return false;
    }

    /** Into the rack; what won't fit drops at the animal. */
    private static int put(IItemHandler rack, ItemStack s, Animal at) {
        if (s.isEmpty()) return 0;
        ItemStack left = ItemHandlerHelper.insertItemStacked(rack, s.copy(), false);
        int accepted = s.getCount() - left.getCount();
        if (!left.isEmpty()) at.spawnAtLocation(left);
        return accepted;
    }

    static Optional<BlockPos> cell(FormedMachine m, String part) {
        return m.layout().cellsOf(part).stream().findFirst().map(m::worldPos);
    }

    @Nullable
    static IItemHandler rack(FormedMachine m, Level level) {
        return cell(m, RACK).map(p -> KeptStores.access(m,Capabilities.ItemHandler.BLOCK,p)).orElse(null);
    }

    @Override
    public void formed(FormedMachine m) {
        m.data().putLong(NEXT, m.level().getGameTime() + CYCLE_TICKS);
        m.data().putInt(PERIOD, CYCLE_TICKS);
    }

    // ---- Panel and plate (ParlourPanel) -------------------------------------------------------------------------

    @Override
    public List<MachinePanel.Gauge> gauges(FormedMachine m) { return ParlourPanel.gauges(m); }

    @Override
    public MachinePanel.State state(FormedMachine m) { return ParlourPanel.state(m); }

    @Override
    public MachinePanel.Flow flow(FormedMachine m) { return ParlourPanel.flow(m); }

    @Override
    public List<PanelResource> panelContents(FormedMachine m) {
        IItemHandler rack = rack(m, m.level());
        if (rack == null) return List.of();
        int slot = shearsSlot(rack);
        if (slot < 0) return List.of();
        var shears = rack.getStackInSlot(slot);
        return List.of(PanelResource.item("wear", -1, slot, shears, shears.getCount(), rack.getSlotLimit(slot)));
    }

    @Override
    public List<Point> instruments(FormedMachine m) {
        var readings = new ArrayList<Point>(2);
        int period = m.data().getInt(PERIOD);
        if (period > 0) readings.add(Point.cycle(period - (m.data().getLong(NEXT) - m.level().getGameTime()), period));
        // The panel shows a count. Only the exact next pair of shears can tell us how many uses are left.
        IItemHandler rack = rack(m, m.level());
        int slot = rack == null ? -1 : shearsSlot(rack);
        if (slot >= 0) Point.durability(rack.getStackInSlot(slot)).ifPresent(readings::add);
        return readings;
    }

    @Override
    public List<MachineSettings.Def> settings() { return ParlourPanel.SETTINGS; }

    @Override
    public Optional<BlockPos> workCell(FormedMachine m) { return Optional.empty(); }   // the stalls work themselves

    @Override
    public boolean act(FormedMachine m, ServerPlayer player, String action, String arg, int value) {
        return ParlourPanel.act(m, player, action);
    }
}
