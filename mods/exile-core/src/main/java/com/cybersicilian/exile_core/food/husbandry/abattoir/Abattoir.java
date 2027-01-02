package com.cybersicilian.exile_core.food.husbandry.abattoir;

import com.cybersicilian.exile_core.food.husbandry.PenWork;
import com.cybersicilian.exile_core.multiblock.form.TransferShelf;
import com.cybersicilian.exile_core.multiblock.form.MachineActivity;
import com.cybersicilian.exile_core.multiblock.form.KeptStores;
import com.cybersicilian.exile.rules.multiblock.MultiblockPattern;
import com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeStats;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Tell;
import com.cybersicilian.exile_core.food.husbandry.Tending;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.cybersicilian.exile_core.multiblock.form.FormBehaviours;
import com.cybersicilian.exile_core.multiblock.form.FormedBehaviour;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.WorkDeadline;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanelSource;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.multiblock.panel.MachineRecord;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import com.cybersicilian.exile_core.multiblock.form.HusbandryStations;
import com.cybersicilian.exile_core.multiblock.form.PanelControl;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * The formed abattoir (#2352, docs/multiblocks.md § Mekanism and Industrial Foregoing, formed): Act 4, the Mill era. Its
 * verb: slaughter and butcher penned livestock in bulk, meat, hide, bone and fat, with no XP. A killing floor
 * ({@code exile/multiblocks/abattoir.json}) penned by bars, with a kept gate the herd goes in by, cutting tables and a
 * hook rail along the back over the <b>bin</b> (a kept barrel: the cuts land in it, so hoppers reach it); the iron
 * <b>post</b> (the controller) holds the plate and opens the panel ({@link AbattoirPanel}).
 *
 * <p>Every {@link #CYCLE_TICKS} (shortened by speed upgrades) it kills one carcass (more with jobs upgrades): an adult
 * of {@link #LIVESTOCK} standing on the floor, never a named, tamed, leashed or ridden one, so wild mobs, townsfolk,
 * bosses and pets never qualify and it has no mob-farm role. The kill is no player's ({@code genericKill}), so it drops
 * no XP; the carcass gives its own loot table, as the bestiary lists it, and the cutting tables add
 * {@code properties.abattoir.cuts} (bone and fat by default) and the species' own {@code properties.abattoir.species}
 * cuts on top (a pig's and a goat's hide, a pig's extra fat: #2605), a yield upgrade a chance of one more of each.
 * Everything goes to the bin; a bin with no empty slot stops it before the kill. A player tending it (near the post,
 * {@link Tending}) earns Husbandry for each carcass; on its own it trains nobody. Unformed, the gate and bin stand as
 * they were.
 */
public final class Abattoir implements FormedBehaviour, MachinePanelSource {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "abattoir");
    /** {@code exile_core:livestock}: the husbandry tag of farm animals, the only ones the floor takes. */
    public static final TagKey<EntityType<?>> LIVESTOCK =
            TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "livestock"));
    static final String BIN = "bin", GATE = "gate", POST = "post", PEN = "pen", TABLES = "tables";
    /** Base ticks between kills: thirty seconds, before upgrades. */
    static final int CYCLE_TICKS = 600;
    static final int CHECK_TICKS = 20;
    static final String NEXT = "next", PERIOD = "period", PENNED = "penned";
    static final Abattoir INSTANCE = new Abattoir();

    private Abattoir() {}

    /** Registers itself on the mod bus, so {@code ExileCore} needs no line for it. */
    @EventBusSubscriber(modid = ExileCore.MODID, bus = EventBusSubscriber.Bus.MOD)
    public static final class ModEvents {
        private ModEvents() {}

        @SubscribeEvent
        public static void setup(FMLCommonSetupEvent e) {
            MachineActivity.serverOnly(ID, TransferShelf.RETURN);
            FormBehaviours.register(ID, INSTANCE);
        }
    }

    /** One cut the tables dress out of every carcass. */
    record Cut(Item item, int count) {}

    /** What stopped (or didn't stop) a kill: the panel's state reads the same. */
    enum Step { BUTCHERED, NO_STOCK, NO_BIN, BIN_FULL }

    record Kill(int carcasses, int items, Step step) {}

    /** Read at rest while a player looks (cue/Tell, #2624): the pen shows how much stock waits in it, as a click shows. */
    @Override
    public Tell tell(FormedMachine m, String part) {
        if (!PEN.equals(part) || !(m.level() instanceof ServerLevel level)) return null;
        return Tell.Reading.of(Tell.Dial.of(Cue.Gauge.FILL, Math.min(1f, stock(m, level).size() / 9f), new ItemStack(Items.BEEF)));
    }

    @Override
    public ItemInteractionResult use(FormedMachine m, String part, Player player, InteractionHand hand, ItemStack stack, BlockHitResult hit) {
        if (!PEN.equals(part) || !stack.isEmpty()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!(m.level() instanceof ServerLevel level)) return ItemInteractionResult.SUCCESS;
        if (player instanceof ServerPlayer sp)
            Cue.glance(sp, hit.getBlockPos(), Cue.Gauge.FILL, Math.min(1f, stock(m, level).size() / 9f), new ItemStack(Items.BEEF));
        return ItemInteractionResult.CONSUME;
    }

    @Override
    public boolean ticks() { return true; }
    @Override public int maxPanelLanes() { return 4; }

    @Override
    public void serverTick(FormedMachine m) {
        if (!(m.level() instanceof ServerLevel level)) return;
        long now = level.getGameTime();
        if (Math.floorMod(now + m.controllerPos().asLong(), CHECK_TICKS) == 0) {
            HusbandryStations.refresh(m);
            PenWork.refresh(m, "abattoir", cell(m, BIN));
            m.data().putInt(PENNED, stock(m, level).size());
        }
        if (!WorkDeadline.due(now, m.data().getLong(NEXT), m.controllerPos().asLong(), CHECK_TICKS)) return;
        UpgradeStats ups = MachinePanels.upgrades(m).stats();
        int period = ups.ticks(CYCLE_TICKS);
        m.data().putLong(NEXT, now + period);
        m.data().putInt(PERIOD, period);
        if (MachineSettings.running(m)) kill(m, level, ups.jobs(), ups.yield());
        else new PenWork(m, "abattoir", cell(m, BIN)).publish("held");
        m.changed();
    }

    /** Kills and dresses up to {@code jobs} carcasses from the floor into the bin. */
    static Kill kill(FormedMachine m, ServerLevel level, int jobs, double yield) {
        HusbandryStations.refresh(m);
        var work = new PenWork(m, "abattoir", cell(m, BIN));
        IItemHandler bin = bin(m, level);
        if (bin == null) return done(m, level, work, new Kill(0, 0, Step.NO_BIN));
        if (TransferShelf.queued(m)) {
            work.deliver(bin);
            return new Kill(0, 0, TransferShelf.queued(m) ? Step.BIN_FULL : Step.NO_STOCK);
        }
        List<Animal> stock = stock(m, level);
        if (stock.isEmpty()) return done(m, level, work, new Kill(0, 0, Step.NO_STOCK));
        int carcasses = 0, items = 0;
        var routes=HusbandryStations.routes(m,bin);
        boolean modular=PanelControl.modular(m);
        int quota=modular?Math.min(routes.size(),PanelControl.jobs(m,jobs)):Math.max(1,jobs);
        int cursor=0;
        for (Animal a : stock) {
            if (carcasses>=quota) break;
            while (cursor<routes.size() && !hasRoom(routes.get(cursor))) cursor++;
            if (TransferShelf.queued(m) || cursor==routes.size()) return done(m,level,work,
                    new Kill(carcasses,items,carcasses>0?Step.BUTCHERED:Step.BIN_FULL));
            var target=routes.get(cursor);
            if (!takes(a)) continue;
            var point = a.blockPosition();
            EntityType<?> species = a.getType();
            List<ItemStack> carcass = slaughter(a, level);
            if (carcass == null) continue;
            work.acted(point, species, "dress");
            for (Cut c : cuts(m, species)) {
                int n = c.count() + (level.random.nextDouble() < yield ? 1 : 0);
                if (n > 0) carcass.add(new ItemStack(c.item(), n));
            }
            for (ItemStack s : carcass) {
                items += s.getCount();
                var destination=target==bin?bin(m,level):target;
                if (destination == null) work.shelf().keep(point, s);
                else {
                    int accepted = work.shelf().deposit(destination, point, s, true);
                    work.pass().leg(point, true, s, accepted);
                }
            }
            carcasses++;
            if (modular) cursor++;
        }
        return done(m, level, work, new Kill(carcasses, items, carcasses > 0 ? Step.BUTCHERED : Step.NO_STOCK));
    }

    private static Kill done(FormedMachine m, ServerLevel level, PenWork work, Kill k) {
        if (k.carcasses() > 0) {
            work.pass().finish(m.data().getInt(PERIOD));
            MachineRecord.add(m, k.carcasses());
            Tending.pay(m, level, Tending.ABATTOIR, k.carcasses());
            level.playSound(null, m.controllerPos(), SoundEvents.PLAYER_ATTACK_STRONG, SoundSource.BLOCKS, 0.6f, 0.8f);
            HusbandryStations.refresh(m);
            m.data().putInt(PENNED, stock(m, level).size());
        }
        work.publish(k.step().name().toLowerCase(java.util.Locale.ROOT));
        m.changed();
        return k;
    }

    /**
     * Kills one animal as no player's kill, so its death runs as usual (its loot table, death events) but drops no XP,
     * and takes back what fell; null when it didn't die.
     */
    @Nullable
    private static List<ItemStack> slaughter(Animal a, ServerLevel level) {
        // A fresh drop can already be lying on the table during this tick.
        var near=a.getBoundingBox().inflate(1.0);
        var lying=new java.util.HashSet<Integer>();
        for (var item:level.getEntitiesOfClass(ItemEntity.class,near)) lying.add(item.getId());
        a.hurt(level.damageSources().genericKill(), Float.MAX_VALUE);
        if (!a.isDeadOrDying()) return null;
        List<ItemStack> out = new ArrayList<>();
        for (ItemEntity e : level.getEntitiesOfClass(ItemEntity.class, near, it -> it.isAlive() && it.getAge()==0 && !lying.contains(it.getId()))) {
            out.add(e.getItem().copy());
            e.discard();
        }
        return out;
    }

    /** The animals the floor will take: adult livestock on it, never named, tamed, leashed or ridden. */
    static List<Animal> stock(FormedMachine m, ServerLevel level) {
        AABB floor = floor(m);
        // The spatial query intersects bounding boxes; custody requires the animal's
        // position to be inside the pen, not merely its body touching the boundary.
        return level.getEntitiesOfClass(Animal.class, floor, a -> floor.contains(a.position()) && takes(a));
    }

    static boolean takes(Animal a) {
        if (!a.isAlive() || a.isBaby() || !a.getType().is(LIVESTOCK)) return false;
        if (a.hasCustomName() || a.isLeashed() || a.isVehicle() || a.isPassenger()) return false;
        return !(a instanceof OwnableEntity o) || o.getOwnerUUID() == null;
    }

    /** The killing floor's box: the interior cells, two blocks high. */
    static AABB floor(FormedMachine m) {
        int x0 = Integer.MAX_VALUE, y0 = Integer.MAX_VALUE, z0 = Integer.MAX_VALUE, x1 = Integer.MIN_VALUE, y1 = Integer.MIN_VALUE, z1 = Integer.MIN_VALUE;
        for (MultiblockPattern.Cell c : m.layout().interior()) {
            x0 = Math.min(x0, c.dx()); y0 = Math.min(y0, c.dy()); z0 = Math.min(z0, c.dz());
            x1 = Math.max(x1, c.dx()); y1 = Math.max(y1, c.dy()); z1 = Math.max(z1, c.dz());
        }
        BlockPos o = m.controllerPos();
        if (x0 == Integer.MAX_VALUE) return new AABB(o);
        return new AABB(o.getX() + x0, o.getY() + y0, o.getZ() + z0, o.getX() + x1 + 1, o.getY() + y1 + 2, o.getZ() + z1 + 1);
    }

    /**
     * The cuts the tables add to a carcass of {@code species}: every carcass's {@code properties.abattoir.cuts}, then the
     * species' own list under {@code properties.abattoir.species} (keyed by entity id). Items of missing mods are skipped.
     */
    static List<Cut> cuts(FormedMachine m, EntityType<?> species) {
        JsonObject props = MultiblockTable.INSTANCE.get(m.definition()).map(d -> d.properties()).orElseGet(JsonObject::new);
        JsonObject abattoir = GsonHelper.getAsJsonObject(props, "abattoir", new JsonObject());
        List<Cut> out = new ArrayList<>();
        read(GsonHelper.getAsJsonArray(abattoir, "cuts", new JsonArray()), out);
        JsonObject bySpecies = GsonHelper.getAsJsonObject(abattoir, "species", new JsonObject());
        String key = BuiltInRegistries.ENTITY_TYPE.getKey(species).toString();
        if (bySpecies.has(key) && bySpecies.get(key).isJsonArray()) read(bySpecies.getAsJsonArray(key), out);
        return out;
    }

    private static void read(JsonArray cuts, List<Cut> out) {
        for (JsonElement e : cuts) {
            if (!e.isJsonObject()) continue;
            JsonObject o = e.getAsJsonObject();
            ResourceLocation id = ResourceLocation.tryParse(GsonHelper.getAsString(o, "item", ""));
            if (id == null) continue;
            BuiltInRegistries.ITEM.getOptional(id).ifPresent(item -> out.add(new Cut(item, Math.max(0, GsonHelper.getAsInt(o, "count", 1)))));
        }
    }

    /** Whether the bin has an empty slot for a carcass. */
    static boolean hasRoom(IItemHandler h) {
        for (int i = 0; i < h.getSlots(); i++) if (h.getStackInSlot(i).isEmpty()) return true;
        return false;
    }

    static Optional<BlockPos> cell(FormedMachine m, String part) {
        return m.layout().cellsOf(part).stream().findFirst().map(m::worldPos);
    }

    @Nullable
    static IItemHandler bin(FormedMachine m, Level level) {
        return cell(m, BIN).map(p -> KeptStores.access(m,Capabilities.ItemHandler.BLOCK,p)).orElse(null);
    }

    @Override
    public void unforming(FormedMachine m) {
        if (m.level() instanceof ServerLevel) new TransferShelf(m).release();
    }

    @Override
    public void formed(FormedMachine m) {
        m.data().putLong(NEXT, m.level().getGameTime() + CYCLE_TICKS);
        m.data().putInt(PERIOD, CYCLE_TICKS);
    }

    // ---- Panel and plate (AbattoirPanel) ------------------------------------------------------------------------

    @Override
    public List<MachinePanel.Gauge> gauges(FormedMachine m) { return AbattoirPanel.gauges(m); }

    @Override
    public MachinePanel.State state(FormedMachine m) { return AbattoirPanel.state(m); }

    @Override
    public MachinePanel.Flow flow(FormedMachine m) { return AbattoirPanel.flow(m); }

    @Override
    public List<MachineSettings.Def> settings() { return AbattoirPanel.SETTINGS; }

    @Override
    public Optional<BlockPos> workCell(FormedMachine m) { return Optional.empty(); }   // the floor works itself

    @Override
    public boolean act(FormedMachine m, ServerPlayer player, String action, String arg, int value) {
        return AbattoirPanel.act(m, player, action);
    }
}
