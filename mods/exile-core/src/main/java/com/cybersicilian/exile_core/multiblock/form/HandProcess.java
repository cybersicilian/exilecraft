package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.multiblock.panel.PanelSignals;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.stamina.Stamina;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.cue.Tell;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.hints.ExileHints;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.multiblock.panel.MachineRecord;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.multiblock.panel.PanelReadings;
import com.cybersicilian.exile_core.multiblock.panel.PanelResource;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;

/**
 * One feed selects one operation. The hand and the feed share one interlock, recovery clock
 * and record. Feeding a machine never manufactures a player, a dose or advancement credit.
 */
record HandProcess(Item input, int cost, Result result, int recovery, List<HandProcess> alternatives,
                   List<StrokeScreen> screens, boolean rinse) implements StockMachine {
    HandProcess(Item input, int cost, Result result, int recovery) {
        this(input, cost, result, recovery, List.of(), List.of(), false);
    }

    HandProcess(Item input, int cost, Result result, int recovery, List<HandProcess> alternatives) {
        this(input, cost, result, recovery, alternatives, List.of(), false);
    }

    HandProcess {
        alternatives = List.copyOf(alternatives);
        screens = List.copyOf(screens);
    }

    static final String MARKER = "hand_process";
    static final String WORKED = "exile_core:worked_frame";
    private static final String READY = "stroke_ready", PERIOD = "stroke_period";
    private static final String KEY = "exile_core.hand_process.";

    sealed interface Result permits Product, Treatment {
        boolean deliver(Player player);
        Component label();
        ItemStack display();
        default List<ItemStack> products() { return List.of(); }
    }

    record Catch(Item item, int count) {}

    record Product(Item item, int count, List<Catch> extra) implements Result {
        Product(Item item, int count) { this(item, count, List.of()); }
        @Override public ItemStack display() { return new ItemStack(item, count); }
        @Override public List<ItemStack> products() {
            var all = new ArrayList<ItemStack>();
            all.add(display());
            for (var c : extra) all.add(new ItemStack(c.item(), c.count()));
            return List.copyOf(all);
        }
        @Override public Component label() {
            var label = Component.empty();
            for (var product : products()) {
                if (!label.getSiblings().isEmpty()) label.append(" + ");
                label.append(Component.translatable(KEY + "amount", product.getCount(), product.getHoverName()));
            }
            return label;
        }
        @Override public boolean deliver(Player player) {
            for (var made : products()) {
                player.getInventory().add(made);
                if (!made.isEmpty()) player.drop(made, false);
            }
            return true;
        }
    }

    record Treatment(Holder<MobEffect> effect, int seconds) implements Result {
        @Override public ItemStack display() { return ItemStack.EMPTY; }
        @Override public Component label() {
            return Component.translatable(KEY + "effect", effect.value().getDisplayName(), seconds);
        }
        @Override public boolean deliver(Player player) {
            MobEffectInstance current = player.getEffect(effect);
            // Never spend a reagent on a weaker or redundant dose.
            if (current != null && (current.getAmplifier() > 0 || current.isInfiniteDuration()
                    || current.getDuration() >= seconds * 20)) return false;
            return player.addEffect(new MobEffectInstance(effect, seconds * 20));
        }
    }

    static HandProcess parse(JsonObject o) { return HandPlans.parse(o); }

    @Nullable HandProcess select(ItemStack stack) {
        if (stack.is(input)) return this;
        for (var choice : alternatives) if (stack.is(choice.input)) return choice;
        return null;
    }

    @Nullable private HandProcess cut(FormedMachine m, ItemStack stack) {
        if (stack.isEmpty() || !stack.isStackable() && stack.getCount() != 1
                || stack.has(net.minecraft.core.component.DataComponents.BLOCK_ENTITY_DATA)
                || stack.has(net.minecraft.core.component.DataComponents.CONTAINER)
                || stack.has(net.minecraft.core.component.DataComponents.BUNDLE_CONTENTS)) return null;
        if (DressingFrames.ore(m)) return DressingFrames.select(m, stack, recovery);
        return StrokeScreen.select(this, m, stack);
    }

    private HandProcess shown(FormedMachine m) { return shown(m, stock(m)); }

    private HandProcess shown(FormedMachine m, FormedStock stock) {
        if (progress(m) < 1) {
            var paid = StrokeTrace.shown(m, recovery);
            return paid == null ? this : paid;
        }
        var next = cut(m, stock.kind().isEmpty() ? payment() : stock.kind());
        return next == null ? this : next;
    }

    @Override public List<PanelResource> panelContents(FormedMachine m) {
        return StrokeTrace.contents(m, progress(m) < 1);
    }

    private ItemStack payment() { return new ItemStack(input, cost); }
    @Override public float progress(FormedMachine m) {
        long left = m.data().getLong(READY) - m.level().getGameTime();
        return 1f - Math.clamp(left / (float) Math.max(1, m.data().getInt(PERIOD)), 0f, 1f);
    }

    @Override public ItemInteractionResult use(FormedMachine m, String part, Player player,
                                              InteractionHand hand, ItemStack stack, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND || player.isSpectator()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!StrokeScreen.adjust(this, m, part, player, stack, hit.getBlockPos()))
            stroke(m, player, stack, hit.getBlockPos());
        return ItemInteractionResult.SUCCESS;
    }

    @Override public MachinePanel.Flow flow(FormedMachine m) {
        var flow = StockMachine.super.flow(m);
        if (manual(m)) return flow;
        var bed = flow.in().getFirst();
        return new MachinePanel.Flow(List.of(bed.with(bed.actions() | MachinePanel.Buffer.STROKE)), flow.progress(), flow.out());
    }

    @Override public boolean act(FormedMachine m, ServerPlayer player, String action, String arg, int value) {
        if (!MachinePanels.CRANK.equals(action)) return StockMachine.super.act(m, player, action, arg, value);
        var at = m.controllerPos();
        if (!MachinePanels.IN.equals(arg) || value != 0 || player.isSpectator() || !player.isAlive()
                || player.level() != m.level() || !MachinePanels.inReach(player, at) || !m.level().mayInteract(player, at))
            return false;
        return stroke(m, player, player.getMainHandItem(), at);
    }

    /** Panel crank and world stroke share payment, protection, obstruction and recovery. */
    private boolean stroke(FormedMachine m, Player player, ItemStack stack, BlockPos at) {
        if (manual(m)) {
            player.displayClientMessage(Component.translatable("exile_core.frame.crank_ready"),true);
            return false;
        }
        var choice = cut(m, stack);
        var job = choice == null ? shown(m) : choice;
        var result = job.result;
        var outlet = result instanceof Product ? Dispatch.chute(m).orElse(null) : null;
        var delivery = result instanceof Product && MachineSettings.ejects(m) ? Fittings.port(m, "deliver").orElse(null) : null;
        Why refusal;
        if (!MachineSettings.running(m)) refusal = Why.CHOOSE;
        else if (progress(m) < 1) refusal = Why.BUSY;
        else if (!DressingFrames.wet(m)) {
            if (player instanceof ServerPlayer sp) Cue.want(sp, at, new ItemStack(Items.WATER_BUCKET));
            return false;
        }
        else if (choice == null || stack.getCount() < job.cost) refusal = Why.EMPTY;
        else if (delivery != null && !m.level().isLoaded(delivery.at()) || m.data().contains(StrokeCatch.PENDING))
            refusal = Why.FULL;
        else {
            BlockPos blocked = obstruction(m);
            if (blocked != null) {
                if (player instanceof ServerPlayer sp) Cue.no(sp, blocked, Why.PLACE);
                return false;
            }
            refusal = outlet == null ? Dispatch.deliver(m, result, player)
                    : StrokeCatch.ready(m, stock(m), outlet, result) ? null : Why.FULL;
        }
        if (refusal == null) {
            var paid = stack.copyWithCount(job.cost);
            stack.consume(job.cost, player);
            if (outlet != null) {
                var drawer = stock(m);
                StrokeCatch.stage(m, drawer, outlet, result);
                writeStock(m, drawer);
            }
            finish(m, job, paid, player.getAbilities().instabuild, 0,
                    outlet == null ? ProcessWork.Destination.PLAYER : ProcessWork.Destination.TABLE, "hand");
            if (player instanceof ServerPlayer sp) {
                if (result instanceof Product && outlet == null)
                    Cue.made(sp.serverLevel(), at, result.display(), sp);
                if (result instanceof Treatment)
                    Cue.stirred(sp.serverLevel(), Fittings.fitted(m, "patient").map(Fittings.Site::at).orElse(at));
                // Keep the cue on its owning cell, including hits on the upper, south and east boundaries.
                Cue.glance(sp, at, Cue.Gauge.PROGRESS, 1, result instanceof Product ? result.display() : job.payment());
                ExileHints.fire(sp, WORKED, m.definition().toString());
                if (!m.spec().group().isEmpty() && !m.spec().group().equals(m.definition().getPath()))
                    ExileHints.fire(sp, WORKED, m.definition().getNamespace() + ":" + m.spec().group());
            }
            return true;
        }
        if (player instanceof ServerPlayer sp) Cue.no(sp, at, refusal, job.payment());
        return false;
    }

    private static final String DRIVE="requires_drive";
    @Override public void formed(FormedMachine m) {
        m.data().putBoolean(MARKER, true);
        if (framed(m)) m.data().putBoolean(DRIVE,designSupportsCrank(m));
    }

    private static final String STOCK = "stroke_stock";
    private static final String BLOCKED = "stroke_obstruction";
    private static final String BACKED_UP = "stroke_chute_full";

    @Override public boolean ticks() { return true; }

    static FormedStock stock(FormedMachine m) {
        return FormedStock.read(m.data(), STOCK, StrokeCatch.SLOTS, m.level().registryAccess());
    }

    private static void save(FormedMachine m, FormedStock stock) {
        writeStock(m, stock);
        m.changed();
    }

    static void writeStock(FormedMachine m, FormedStock stock) {
        stock.write(m, STOCK, "plate", "bed");
        if (stock.count() == 0 && stock.table().isEmpty()) m.data().remove(STOCK);
    }

    /** A stack reserved for a chute callback is not yet an observed withdrawal. */
    static void reserveStock(FormedMachine m, FormedStock stock) {
        if (stock.count() == 0 && stock.table().isEmpty()) m.data().remove(STOCK);
        else stock.write(m.data(), STOCK, m.level().registryAccess());
    }

    @Override public StockPort ports(FormedMachine m) {
        return new StockPort("plate", result instanceof Product ? "bed" : "", StrokeCatch.SLOTS,
                () -> stock(m), s -> save(m, s), s -> cut(m, s) != null, () -> {
                    var held = stock(m).kind();
                    return held.isEmpty() ? payment().getMaxStackSize() : held.getMaxStackSize();
                });
    }

    /** Verify the same clearance for a stroke and a visible interlock. Never load a missing chunk. */
    @Nullable private BlockPos obstruction(FormedMachine m) {
        var cursor = new BlockPos.MutableBlockPos();
        for (var cell : m.layout().requiredAir()) {
            cursor.setWithOffset(m.controllerPos(), cell.dx(), cell.dy(), cell.dz());
            if (!m.level().isLoaded(cursor) || !m.level().getBlockState(cursor).isAir()) return cursor.immutable();
        }
        return null;
    }

    private void finish(FormedMachine m, HandProcess job, ItemStack paid, boolean free, int saving,
                        ProcessWork.Destination destination, String drive) {
        var result = job.result;
        int ticks = CycleRemainder.take(m.data(), DressingFrames.ticks(m, job.recovery) * MachinePanels.upgrades(m).stats().workTime()
                * ((100 - saving) / 100.0));
        StrokeTrace.commit(m, job, paid, free, ticks, destination, drive);
        m.data().remove(ROTATION);
        m.data().putInt(PERIOD, ticks);
        m.data().putLong(READY, m.level().getGameTime() + ticks);
        m.data().remove(BLOCKED);
        m.data().remove(BACKED_UP);
        MachineRecord.add(m, result instanceof Product p ? p.count() : 1);
        if (m instanceof FormedMasterBlockEntity master) master.body().set(MachinePanel.Kind.WORKING,null);
        m.changed();
        if (m.data().contains(StrokeCatch.PENDING) && m.level() instanceof ServerLevel level)
            StrokeCatch.flush(m, level);
    }

    @Override public void serverTick(FormedMachine m) {
        if (!(m.level() instanceof ServerLevel level)) return;
        long now = level.getGameTime();
        if (m.data().contains(StrokeTrace.PAID) && now >= m.data().getLong(READY)) {
            StrokeTrace.clear(m);
            m.changed();
        }
        if (m.data().contains(StrokeCatch.PENDING) && (Math.floorMod(now + m.controllerPos().asLong(), 5) != 0
                || StrokeCatch.flush(m, level))) return;
        if (!m.data().contains(STOCK)) return;
        if (manual(m)) {
            // Never mutate an outlet in a wire's capability callback. A full paid turn
            // remains ready through Hold, a detached cable, a blocked drawer and reload.
            if (DriveTurns.full(m) && m instanceof FormedMasterBlockEntity master
                    && framed(m) && designSupportsCrank(m) && wantsDrive(master))
                advance(m, level, null);
            return;
        }
        if (EscapementMill.due(m, now, m.data().getLong(READY))) work(m, level);
    }

    /** One scheduled attempt. A stalled stroke leaves payment in the inlet. */
    void work(FormedMachine m, ServerLevel level) {
        if (!manual(m)) advance(m,level,null);
    }

    private boolean framed(FormedMachine m) {
        return m instanceof FormedMasterBlockEntity master && !master.frameOffsets().isEmpty();
    }
    private boolean designSupportsCrank(FormedMachine m) {
        var plan=FramePlans.get(m.definition(),m.spec());
        return plan!=null && plan.ports().containsKey("crank");
    }
    // A reload must never promote a manual unit to an automatic one. Saves from before the
    // marker use the current plan. A missing plan or an existing paid partial stroke closes the drive.
    private boolean manual(FormedMachine m) {
        if (m.data().getBoolean(DRIVE) || m.data().contains(ROTATION)) return true;
        if (!framed(m)) return false;
        var plan=FramePlans.get(m.definition(),m.spec());
        return plan==null || plan.ports().containsKey("crank");
    }

    boolean turn(FormedMasterBlockEntity m,ServerPlayer operator) {
        if (!framed(m) || !designSupportsCrank(m) || !(result instanceof Product) || operator instanceof net.neoforged.neoforge.common.util.FakePlayer
                || !operator.getMainHandItem().isEmpty() || operator.level()!=m.level()) return false;
        long before=m.data().getLong(READY);
        if (m.level().getGameTime()<before || DriveTurns.full(m) || !wantsDrive(m)) {
            var current=state(m);
            if (current.kind()==MachinePanel.Kind.WORKING)
                operator.displayClientMessage(Component.translatable("exile_core.frame.crank_wait",before-m.level().getGameTime()),true);
            else operator.displayClientMessage(current.why(),true);
            return false;
        }
        advance(m,operator.serverLevel(),operator);
        return before!=m.data().getLong(READY);
    }

    static final String ROTATION="shaft_rpm_ticks";

    boolean wantsDrive(FormedMasterBlockEntity m) {
        if (!framed(m) || !designSupportsCrank(m) || !(result instanceof Product) || !DressingFrames.wet(m) || !MachineSettings.running(m)
                || m.level().getGameTime()<m.data().getLong(READY) || obstruction(m)!=null) return false;
        var s=stock(m);
        var job=cut(m, s.kind());
        if (job==null || !(job.result instanceof Product) || s.count()<job.cost) return false;
        var socket=MachineSettings.ejects(m) ? Fittings.port(m,"deliver").orElse(null) : null;
        if (socket!=null && !m.level().isLoaded(socket.at())) return false;
        var outlet=Dispatch.chute(m).orElse(null);
        return StrokeCatch.ready(m, s, outlet, job.result);
    }

    /** Paid partial turns belong to this machine. No second attempt during recovery. */
    int rotate(FormedMasterBlockEntity m,ServerLevel level,int rpm,FramePort port,BlockPos shaft) {
        if (rpm<=0 || !DriveTurns.open(m) || !wantsDrive(m)) return 0;
        int accepted=DriveTurns.shaft(m,port,shaft,rpm);
        if (accepted>0 && DriveTurns.full(m)) advance(m,level,null);
        return accepted;
    }

    /** Retain the aggregate turn entry point for existing process fixtures. */
    int rotate(FormedMasterBlockEntity m,ServerLevel level,int rpm) {
        if (rpm<=0 || !DriveTurns.open(m) || !wantsDrive(m)) return 0;
        int full=com.cybersicilian.exile.rules.units.RotaryDrive.REVOLUTION;
        int previous=Math.clamp(m.data().getInt(ROTATION),0,full-1);
        if (rpm<full-previous) {
            int next=previous+rpm;
            m.data().putInt(ROTATION,next);
            // Keep every paid RPM-tick. Replicate only the first movement and
            // visible steps across the feed tray, never every slow shaft tick.
            if (previous==0 || previous*16/full!=next*16/full) m.changed();
            else m.setChanged();
            return rpm;
        }
        long before=m.data().getLong(READY);
        advance(m,level,null);
        if (before==m.data().getLong(READY)) return 0;
        return full-previous;
    }

    private static void stall(FormedMachine m,boolean full,@Nullable BlockPos obstruction) {
        var data=m.data();
        if (full==data.getBoolean(BACKED_UP) && (obstruction==null ? !data.contains(BLOCKED)
                : data.contains(BLOCKED) && data.getLong(BLOCKED)==obstruction.asLong())) return;
        if (full) data.putBoolean(BACKED_UP,true); else data.remove(BACKED_UP);
        if (obstruction==null) data.remove(BLOCKED); else data.putLong(BLOCKED,obstruction.asLong());
        if (m instanceof FormedMasterBlockEntity master) master.body().refreshState(master);
        m.changed();
    }

    private void advance(FormedMachine m,ServerLevel level,@Nullable ServerPlayer operator) {
        long now=level.getGameTime();
        long ready=m.data().getLong(READY);
        if (now < ready || !DressingFrames.wet(m)) return;
        FormedStock stock = stock(m);
        var job = cut(m, stock.kind());
        if (job == null || stock.count() < job.cost || !MachineSettings.running(m)) return;
        var result = job.result;
        var socket = MachineSettings.ejects(m) ? Fittings.port(m, "deliver").orElse(null) : null;
        if (socket != null && !level.isLoaded(socket.at())) return;
        var outlet = Dispatch.chute(m).orElse(null);
        var pad = Fittings.fitted(m, "patient").orElse(null);
        Player patient = null;
        if (result instanceof Treatment dose) {
            patient = pad == null ? null : Dispatch.patient(level, pad);
            if (patient == null || patient.hasEffect(dose.effect())) return;
        } else if (!StrokeCatch.ready(m, stock, outlet, result)) {
            stall(m,true,null);
            return;
        }
        BlockPos blocked = obstruction(m);
        stall(m,false,blocked);
        if (blocked != null) return;
        int saving=0;
        boolean steady=false;
        if (operator!=null) {
            // Reserve inputs, output space and clearance first. A held use repeats every four ticks.
            steady=m.data().contains(READY) && now-ready<=4;
            int skill=Math.clamp(ExileSkills.level(operator,Skill.ENGINEERING),0,100);
            // Finish only the part of this revolution the connected drives have not already paid for.
            int full=com.cybersicilian.exile.rules.units.RotaryDrive.REVOLUTION;
            int missing=full-Math.clamp(m.data().getInt(ROTATION),0,full-1);
            if (!Stamina.trySpend(operator,4f*missing/full)) {
                operator.displayClientMessage(Component.translatable("exile_core.frame.crank_tired"),true);
                return;
            }
            saving=skill/5+(steady?10:0);
        }
        if (result instanceof Treatment) {
            if (!result.deliver(patient)) return;
            Cue.stirred(level, pad.at());
        } else StrokeCatch.stage(m, stock, outlet, result);
        var paid = stock.kind().copyWithCount(job.cost);
        stock.use(job.cost);
        writeStock(m, stock);
        finish(m, job, paid, false, saving, ProcessWork.Destination.TABLE,
                operator != null ? "crank" : manual(m) ? DriveTurns.driver(m) : "feed");
        if (operator!=null) {
            operator.displayClientMessage(Component.translatable(steady?"exile_core.frame.crank_rhythm"
                    :"exile_core.frame.crank_turn",m.data().getInt(PERIOD)),true);
            ExileHints.fire(operator,WORKED,m.definition().toString());
        }
    }

    @Override public void unforming(FormedMachine m) {
        var stock = stock(m);
        m.data().remove(STOCK);
        m.data().remove(StrokeCatch.PENDING);
        StrokeScreen.release(m);
        var pos = m.controllerPos();
        for (var stacks : List.of(stock.clearBed(), stock.lift(-1)))
            for (var stack : stacks)
                Containers.dropItemStack(m.level(), pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5, stack);
    }

    @Override public Tell tell(FormedMachine m, String part) {
        return Tell.Reading.of(Tell.Dial.of(Cue.Gauge.PROGRESS, progress(m), shown(m).payment()));
    }

    @Override public List<MachinePanel.Gauge> gauges(FormedMachine m) {
        float share = progress(m);
        return List.of(new MachinePanel.Gauge(Cue.Gauge.PROGRESS, shown(m).input, share, Math.round(share * 100) + "%", "", KEY + "ready"));
    }

    @Override public MachinePanel.State state(FormedMachine m) {
        if (manual(m) && !designSupportsCrank(m))
            return MachinePanel.State.of(MachinePanel.Kind.BLOCKED,Component.translatable("exile_core.frame.drive_plan"));
        if (!MachineSettings.running(m)) return MachineSettings.stopped(m);
        var stock = stock(m);
        if (m.data().contains(StrokeCatch.PENDING) && !stock.table().isEmpty())
            return MachinePanel.State.of(MachinePanel.Kind.BLOCKED, Component.translatable(KEY + "chute"));
        if (progress(m) >= 1 && stock.count() > 0 && cut(m, stock.kind()) == null)
            return MachinePanel.State.of(MachinePanel.Kind.BLOCKED, Component.translatable(KEY + "reclaim"));
        return shown(m, stock).status(m, stock);
    }

    private MachinePanel.State status(FormedMachine m, FormedStock stock) {
        var stroke = Component.translatable(KEY + "stroke", cost, payment().getHoverName(), result.label());
        if (progress(m) < 1) return MachinePanel.State.of(MachinePanel.Kind.WORKING, stroke);
        if (!DressingFrames.wet(m)) return MachinePanel.State.of(MachinePanel.Kind.BLOCKED,
                Component.translatable("exile_core.rocker_box.flow"));
        if (stock.count() == 0) return MachinePanel.State.of(MachinePanel.Kind.IDLE, stroke);
        if (!stock.kind().is(input)) return MachinePanel.State.of(MachinePanel.Kind.BLOCKED, Component.translatable(KEY + "reclaim"));
        if (stock.count() < cost) return MachinePanel.State.of(MachinePanel.Kind.STARVED,
                Component.translatable(KEY + "short", cost - stock.count(), payment().getHoverName()))
                .pointing(m.controllerPos(), payment().copyWithCount(cost - stock.count()));
        if (m.data().contains(BLOCKED)) {
            var at = BlockPos.of(m.data().getLong(BLOCKED));
            if (!m.level().isLoaded(at) || !m.level().getBlockState(at).isAir())
                return MachinePanel.State.of(MachinePanel.Kind.BLOCKED, Component.translatable(KEY + "clear"))
                        .pointing(at, ItemStack.EMPTY);
        }
        if (result instanceof Treatment dose) {
            var pad = Fittings.fitted(m, "patient").orElse(null);
            if (pad == null) return Fittings.required(m, "patient", KEY + "plate");
            var patient = m.level() instanceof ServerLevel level ? Dispatch.patient(level, pad) : null;
            if (patient != null && patient.hasEffect(dose.effect()))
                return MachinePanel.State.of(MachinePanel.Kind.IDLE, Component.translatable(KEY + "active"));
            if (patient != null) return MachinePanel.State.of(MachinePanel.Kind.WORKING, stroke);
            return MachinePanel.State.of(MachinePanel.Kind.IDLE, Component.translatable(KEY + "patient", result.label()))
                    .pointing(pad.at(), ItemStack.EMPTY);
        }
        var socket = MachineSettings.ejects(m) ? Fittings.port(m, "deliver").orElse(null) : null;
        if (socket != null && !m.level().isLoaded(socket.at()))
            return MachinePanel.State.of(MachinePanel.Kind.BLOCKED, Component.translatable(KEY + "unloaded"));
        var outlet = Dispatch.chute(m).orElse(null);
        if (outlet != null && m.data().getBoolean(BACKED_UP))
            return MachinePanel.State.of(MachinePanel.Kind.BLOCKED, Component.translatable(KEY + "chute")).pointing(outlet.at(), ItemStack.EMPTY);
        if (!StrokeCatch.fits(stock, result.products()) || outlet != null && !stock.table().isEmpty())
            return MachinePanel.State.of(MachinePanel.Kind.BLOCKED, Component.translatable(KEY + "full"));
        if (manual(m)) return MachinePanel.State.of(MachinePanel.Kind.IDLE,
                Component.translatable("exile_core.frame.crank_ready"));
        return MachinePanel.State.of(MachinePanel.Kind.WORKING, stroke);
    }

    @Override public MachinePanel.Recipe recipe(FormedMachine m) {
        return shown(m).batch(m);
    }

    private MachinePanel.Recipe batch(FormedMachine m) {
        int ticks = progress(m) < 1 && m.data().getInt(PERIOD) > 0 ? m.data().getInt(PERIOD)
                : EscapementMill.previewTicks(m, DressingFrames.ticks(m, recovery), PanelReadings.stats(m));
        return StrokeTrace.recipe(m, this, ticks);
    }

    @Override public List<PanelSignals.Point> instruments(FormedMachine m) {
        if (m.layout().requiredAir().isEmpty()) return List.of();
        var free = obstruction(m)==null;
        return List.of(new PanelSignals.Point("gate.clearance",free?1:0,1,1,"","exile_core.machine.dial.clearance"));
    }
}
