package com.cybersicilian.exile_core.power.mill;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.multiblock.form.FormBehaviours;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.FormedStock;
import com.cybersicilian.exile_core.multiblock.form.OrderBook;
import com.cybersicilian.exile_core.multiblock.form.QueuedProcessor;
import com.cybersicilian.exile_core.multiblock.form.StockMachine;
import com.cybersicilian.exile_core.multiblock.form.StockPort;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel.Kind;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel.State;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.multiblock.panel.QueueView.Status;
import com.cybersicilian.exile.rules.multiblock.form.FormLayout;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

/** A bulk kinetic consumer. Power arrives vertically from any Create network.
 * There is no generator, synthetic speed, time-based fallback or host windmill check. */
public final class MillstoneBasin implements StockMachine, QueuedProcessor {
    public static final ResourceLocation ID=ResourceLocation.fromNamespaceAndPath(ExileCore.MODID,"millstone_basin");
    public static final ResourceLocation WIDE=ResourceLocation.fromNamespaceAndPath(ExileCore.MODID,"millstone_basin_wide");
    static final MillstoneBasin INSTANCE=new MillstoneBasin();
    static final String TEXT="exile_core.millstone_basin.";
    private static final String STORE="grist", IN="hopper", OUT="sifter";
    private static final int SLOTS=12;
    private MillstoneBasin() {}

    @EventBusSubscriber(modid=ExileCore.MODID,bus=EventBusSubscriber.Bus.MOD)
    public static final class ModEvents {
        private ModEvents() {}
        @SubscribeEvent public static void setup(FMLCommonSetupEvent e) {
            FormBehaviours.register(ID,INSTANCE);
            FormBehaviours.register(WIDE,INSTANCE);
        }
    }

    /** Interpolate the signed, server-integrated revolution count for at most one
     * heartbeat. A paused or unloaded clutch holds its last angle. */
    public static float degrees(FormedMachine m,float partial) {
        var d=m.data();
        return (float)((d.getDouble(BasinDrive.ANGLE)+BasinDrive.coast(m,partial))*.3);
    }

    /** Drawing only. A prediction at the end of the track cannot create a product. */
    public static float travel(FormedMachine m,float partial) {
        return BasinDrive.travel(m,partial);
    }

    static int rollers(FormedMachine m) { return m.layout().cellsOf("runner").size(); }
    static int bite(FormedMachine m) { return 4*rollers(m); }
    @Override public boolean canForm(Level level, BlockPos pos, FormLayout layout, boolean framed) {
        int n=layout.cellsOf("runner").size();
        return (n==2 || n==4) && layout.cellsOf(IN).size()==1 && layout.cellsOf(OUT).size()==1
                && layout.cellsOf("spindle").size()==1 && !layout.requiredAir().isEmpty();
    }

    static FormedStock stock(FormedMachine m) {
        return FormedStock.read(m.data(),STORE,SLOTS,m.level().registryAccess());
    }

    static void save(FormedMachine m,FormedStock stock) {
        // Work belongs to the feed in the bowl. Emptying or replacing that feed
        // must not leave credit for a later, identical load. Output-only changes
        // and partial removals retain the work on the remaining feed.
        var previous=stock(m);
        if (previous.count()>0 && (stock.count()==0
                || !ItemStack.isSameItemSameComponents(previous.kind(),stock.kind()))) BasinDrive.debit(m);
        stock.write(m,STORE,IN,OUT);
        // Crumb colour is a finish. Port and product samples use the committed bed and table.
        m.data().putByte("grist_kind",(byte)(stock.count()==0 ? 0 :
                stock.kind().is(com.cybersicilian.exile_core.quern.Grinding.GRAIN) || stock.kind().is(Items.WHEAT) ? 1 : 2));
        m.changed();
    }

    @Override public boolean acceptsFeed(FormedMachine m,ItemStack offered) {
        return BasinRecipes.get(m.level(),offered)!=null;
    }
    @Override public StockPort ports(FormedMachine m) {
        return new StockPort(IN,OUT,SLOTS,()->stock(m),s->save(m,s),s->acceptsFeed(m,s),
                ()->MachinePanels.upgrades(m).stats().scaled(64*rollers(m)));
    }
    @Override public QueuedProcessor.Line production(FormedMachine m) { return new BasinLine(m); }
    @Override public boolean ticks() { return true; }

    @Override public void serverTick(FormedMachine m) {
        if (!(m.level() instanceof ServerLevel level)) return;
        if (m.data().getFloat(BasinDrive.RPM)==0 && Math.floorMod(level.getGameTime()+m.controllerPos().asLong(),5)!=0) return;
        if (m.data().getByte("grist_kind")==0 && !m.data().contains(STORE)) { BasinDrive.release(m); return; }
        if (!MachineSettings.running(m)) { BasinDrive.release(m); return; }
        var line=new BasinLine(m);
        boolean ordered=OrderBook.enabled(m);
        boolean ready=ordered ? OrderBook.demand(m)>0 :
                line.pass(0,ItemStack.EMPTY,1,0,false).status()==Status.READY;
        if (!ready) { BasinDrive.release(m); return; }
        if (!line.turn()) return;
        if (ordered) OrderBook.run(m,1);
        else line.pass(0,ItemStack.EMPTY,bite(m),0,true);
    }

    @Override public void unloaded(FormedMachine m) { BasinDrive.detach(m); }

    @Override public void unforming(FormedMachine m) {
        BasinDrive.release(m);
        m.data().remove("grist_kind");
        var stock=stock(m);
        var at=m.controllerPos();
        m.data().remove(STORE);
        BasinDrive.debit(m);
        for (var stack:stock.clearBed()) Containers.dropItemStack(m.level(),at.getX()+.5,at.getY()+1,at.getZ()+.5,stack);
        for (var stack:stock.lift(-1)) Containers.dropItemStack(m.level(),at.getX()+.5,at.getY()+1,at.getZ()+.5,stack);
    }

    @Override public ItemInteractionResult use(FormedMachine m,String part,Player user,InteractionHand hand,
                                               ItemStack held,BlockHitResult hit) {
        if (!IN.equals(part) && !OUT.equals(part)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!(user instanceof ServerPlayer player)) return ItemInteractionResult.SUCCESS;
        if (!player.isAlive() || player.isSpectator() || !m.level().mayInteract(player,hit.getBlockPos()))
            return ItemInteractionResult.FAIL;
        if (IN.equals(part)) {
            if (held.isEmpty()) ports(m).act(player,MachinePanels.TAKE,MachinePanels.IN,0);
            else if (ports(m).load(stock(m),held,false)==0)
                player.displayClientMessage(Component.translatable(TEXT+"reject"),true);
        } else if (held.isEmpty()) {
            var s=stock(m);
            var products=s.lift(-1);
            if (!products.isEmpty()) save(m,s);
            for (var stack:products) MachinePanels.give(player,stack);
        } else return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        return ItemInteractionResult.CONSUME;
    }

    @Override public MachinePanel.Recipe recipe(FormedMachine m) { return new BasinLine(m).bill(); }
    @Override public float progress(FormedMachine m) {
        var feed=stock(m).kind();
        var plan=BasinRecipes.get(m.level(),feed);
        return plan==null ? 0 : (float)(BasinDrive.progress(m,plan,feed)/plan.cost());
    }
    private static String number(float value) { return String.format(Locale.ROOT,"%.1f",value); }
    @Override public List<MachinePanel.Gauge> gauges(FormedMachine m) {
        float rpm=BasinDrive.speed(m,true);
        float su=BasinDrive.load(m)*Math.abs(rpm);
        return List.of(
                new MachinePanel.Gauge(Cue.Gauge.TIME,Items.COMPASS,Math.min(1,Math.abs(rpm)/256),number(rpm),TEXT+"rpm",TEXT+"speed"),
                new MachinePanel.Gauge(Cue.Gauge.FUEL,Items.GRINDSTONE,Math.min(1,Math.abs(rpm)/256),number(su),TEXT+"su",TEXT+"load"),
                new MachinePanel.Gauge(Cue.Gauge.PROGRESS,Items.WHEAT,progress(m),Integer.toString(bite(m)),TEXT+"items",TEXT+"bite"));
    }
    private static State point(FormedMachine m,Kind kind,String key,String part) {
        return State.of(kind,Component.translatable(TEXT+key)).pointing(m.worldPos(m.layout().cellsOf(part).getFirst()),ItemStack.EMPTY);
    }

    @Override public State state(FormedMachine m) {
        if (!MachineSettings.running(m)) return State.of(Kind.IDLE,Component.translatable(TEXT+"paused"));
        var gap=BasinDrive.obstruction(m);
        if (gap!=null) return State.of(Kind.BLOCKED,Component.translatable(TEXT+"path")).pointing(gap,ItemStack.EMPTY);
        var reason=production(m).pass(0,ItemStack.EMPTY,1,0,false).status();
        if (reason==Status.INPUT) return point(m,Kind.STARVED,"feed",IN);
        if (reason==Status.RECIPE) return point(m,Kind.BLOCKED,"reject",IN);
        if (reason==Status.FULL) return point(m,Kind.BLOCKED,"full",OUT);
        if (OrderBook.enabled(m) && OrderBook.demand(m)==0) return OrderBook.state(m);
        if (BasinDrive.speed(m,false)==0) return State.of(Kind.STARVED,Component.translatable(TEXT+"shaft"))
                .pointing(BasinDrive.shaft(m),ItemStack.EMPTY);
        if (BasinDrive.speed(m,true)==0) return State.of(Kind.BLOCKED,Component.translatable(TEXT+"stall"))
                .pointing(BasinDrive.shaft(m),ItemStack.EMPTY);
        return State.of(Kind.WORKING,Component.translatable(TEXT+"working",rollers(m),bite(m)));
    }
}
