package io.github.stainlessstasis.manifold.factory_component.machine;

import io.github.stainlessstasis.manifold.util.Scheduler;
import io.github.stainlessstasis.manifold.factory_power.PowerConsumingFactoryComponent;
import io.github.stainlessstasis.manifold.factory_component.Payload;
import io.github.stainlessstasis.manifold.factory_component.Port;
import io.github.stainlessstasis.manifold.factory_component.Steppable;
import io.github.stainlessstasis.manifold.rules.ClockSettings;
import io.github.stainlessstasis.manifold.factory_component.RunMeter;
import io.github.stainlessstasis.manifold.recipe.MachineRecipe;
import io.github.stainlessstasis.manifold.recipe.ManifoldMachineRecipes;
import io.github.stainlessstasis.manifold.recipe.RecipeIngredient;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.*;

public class Machine implements PowerConsumingFactoryComponent, Steppable {
    private MachineRecipe recipe;
    private boolean handed, waiting, unidentified;
    private final Scheduler scheduler;
    private final int bufferMultiplier; // how many recipe batches worth of input/output each slot can hold at once
    private int[] inputCounts;
    private int[] outputCounts;

    private final List<Port> outputPorts = new ArrayList<>();
    private final Map<Direction, Integer> inputFaces = new EnumMap<>(Direction.class);
    private final Map<Direction, Integer> outputFaces = new EnumMap<>(Direction.class);

    private boolean crafting = false;
    private boolean stalled = false; // craft finished, waiting for room in output slots
    private long craftCompletionTick = -1;
    private Scheduler.@Nullable ScheduledTask craftTask;

    private boolean powered = true;
    private long pausedRemainingTicks = -1; // -1 = not paused
    private int measuredWindow = 0; // ticks between steps while measured, 0 while live
    private RunMeter meter = RunMeter.NONE;
    private double pace = 0; // how much faster than the recipe's time it runs (MachinePace), 0 at the recipe's time
    private double sitePace = 0; // from what stands against it (MachinePace.site); not saved, re-read on load

    public Machine(MachineRecipe recipe, Scheduler scheduler, List<Port> initialOutputPorts) {
        this(recipe, scheduler, initialOutputPorts, 8);
    }

    public Machine(MachineRecipe recipe, Scheduler scheduler, List<Port> initialOutputPorts, int bufferMultiplier) {
        if (initialOutputPorts.size() != recipe.outputCount()) {
            throw new IllegalArgumentException("Expected " + recipe.outputCount() + " output ports, got " + initialOutputPorts.size());
        }
        this.recipe = recipe;
        this.scheduler = scheduler;
        this.bufferMultiplier = bufferMultiplier;
        this.inputCounts = new int[recipe.inputCount()];
        this.outputCounts = new int[recipe.outputCount()];
        this.outputPorts.addAll(initialOutputPorts);
    }

    public long getPausedRemainingTicks() {
        return pausedRemainingTicks;
    }

    public static Machine restore(
            MachineRecipe recipe, Scheduler scheduler, List<Port> outputPorts,
            int bufferMultiplier, boolean crafting, boolean stalled, long craftCompletionTick,
            int[] inputCounts, int[] outputCounts,
            Map<Direction, Integer> inputFaces, Map<Direction, Integer> outputFaces,
            boolean powered, long pausedRemainingTicks
    ) {
        Machine machine = new Machine(recipe, scheduler, outputPorts, bufferMultiplier);
        machine.crafting = crafting;
        machine.stalled = stalled;
        machine.craftCompletionTick = craftCompletionTick;
        machine.inputCounts = inputCounts.clone();
        machine.outputCounts = outputCounts.clone();
        machine.powered = powered;
        machine.pausedRemainingTicks = pausedRemainingTicks;

        for (var entry : inputFaces.entrySet()) machine.assignInputFace(entry.getKey(), entry.getValue());
        for (var entry : outputFaces.entrySet()) machine.assignOutputFace(entry.getKey(), entry.getValue());

        if (crafting && !stalled && powered && pausedRemainingTicks < 0) {
            machine.craftTask = scheduler.schedule(craftCompletionTick, machine::finishCrafting);
        }
        return machine;
    }

    /** Told the craft's time each time a craft completes, under the recipe's machine type (its kind). */
    public void setRunMeter(RunMeter meter) {
        this.meter = meter;
    }

    /** Its builder's pace ({@link MachinePace}); takes effect from the next craft. */
    public void setPace(double pace) {
        this.pace = Math.max(0, pace);
    }

    public double getPace() {
        return pace;
    }

    /** Its site pace ({@link MachinePace#site}): what stands against it now; replaces the last, takes effect from the next craft. */
    public void setSitePace(double sitePace) {
        this.sitePace = Math.max(0, sitePace);
    }

    /** One craft's time at this machine's pace and site pace. */
    public long durationTicks() {
        return MachinePace.ticks(recipe.durationTicks(), pace + sitePace);
    }

    public void assignInputFace(Direction face, int slotIndex) {
        if (slotIndex < 0 || slotIndex >= recipe.inputCount()) {
            throw new IllegalArgumentException("Invalid input slot " + slotIndex);
        }
        inputFaces.put(face, slotIndex);
    }

    public void assignOutputFace(Direction face, int slotIndex) {
        if (slotIndex < 0 || slotIndex >= recipe.outputCount()) {
            throw new IllegalArgumentException("Invalid output slot " + slotIndex);
        }
        outputFaces.put(face, slotIndex);
    }

    public void clearFaceAssignment(Direction face) {
        inputFaces.remove(face);
        outputFaces.remove(face);
    }

    public @Nullable Port inputPortForFace(Direction face) {
        Integer slot = inputFaces.get(face);
        return slot != null ? inputPort(slot) : null;
    }

    public Integer outputSlotForFace(Direction face) {
        return outputFaces.get(face);
    }

    public Map<Direction, Integer> getInputFaceAssignments() { return Map.copyOf(inputFaces); }
    public Map<Direction, Integer> getOutputFaceAssignments() { return Map.copyOf(outputFaces); }

    public Port inputPort(int index) {
        return new InputSlotPort(index);
    }

    @Override
    public void setOutputPort(int index, Port port) {
        outputPorts.set(index, port);
    }

    public int inputSlotCount() { return recipe.inputCount(); }

    @Override
    public int outputSlotCount() { return recipe.outputCount(); }

    public void tick(long currentTick) {
        step(currentTick, 1);
    }

    /** Flushes outputs as {@code dt} ticks would; crafting itself runs on the scheduler at its exact ticks. */
    @Override
    public void step(long currentTick, int dt) {
        if (handed || !available()) return;
        tryFlushOutputs(dt);
        if (stalled && tryDepositOutputs()) {
            stalled = false;
            crafting = false;
            tryFlushOutputs(dt);
            tryStartCrafting();
        }
    }

    public int measuredWindow() { return measuredWindow; }

    @Override
    public void setMeasuredWindow(int ticks) {
        if (handed) return;
        this.measuredWindow = Math.max(ticks, 0);
    }

    /** Batches a measured machine's buffers hold beyond {@link #bufferMultiplier}: one window of crafting. */
    private int stretchBatches() {
        return ClockSettings.perWindow(measuredWindow, durationTicks());
    }

    public void setPowered(boolean powered) {
        boolean changed = this.powered != powered;
        this.powered = powered;

        if (!powered) {
            if (changed) pauseForPowerLoss();
            return;
        }

        if (changed) resumeFromPowerLoss();
        tryStartCrafting(); // in case the machine was idle when power came back
    }

    /** Hold all access while another clock owns this job, even if a cable or power grid wakes up. */
    public void handOver() {
        pauseForPowerLoss();
        handed = true;
    }

    public void takeBack() {
        handed = false;
        resumeFromPowerLoss();
        tryStartCrafting();
    }

    public void waitForRecipe(long remaining, boolean unidentified) {
        cancelScheduledTask();
        this.unidentified = unidentified;
        waiting = true;
        if (crafting && !stalled) pausedRemainingTicks = Math.max(1, remaining);
    }

    public boolean available() {
        if (waiting && !unidentified && recipe.equals(ManifoldMachineRecipes.get(recipe.id()))) {
            waiting = false;
            resumeFromPowerLoss();
            tryStartCrafting();
        }
        return !waiting;
    }

    public boolean isPowered() {
        return powered;
    }

    public void pauseForPowerLoss() {
        if (craftTask == null) return;
        pausedRemainingTicks = craftCompletionTick - scheduler.getCurrentTick();
        craftTask.cancel();
        craftTask = null;
    }

    public void resumeFromPowerLoss() {
        if (pausedRemainingTicks < 0 || !powered || handed || waiting) return;
        craftCompletionTick = scheduler.getCurrentTick() + pausedRemainingTicks;
        craftTask = scheduler.schedule(craftCompletionTick, this::finishCrafting);
        pausedRemainingTicks = -1;
    }

    @Override
    public boolean isActivelyWorking() {
        return crafting && !stalled && !handed && !waiting;
    }

    private void tryStartCrafting() {
        if (crafting || stalled || !powered || handed || waiting) return;

        // check inputs are satisfied
        for (int i = 0; i < recipe.inputCount(); i++) {
            if (inputCounts[i] < recipe.inputs().get(i).amount()) return;
        }

        // consume inputs
        for (int i = 0; i < recipe.inputCount(); i++) {
            inputCounts[i] -= recipe.inputs().get(i).amount();
        }

        crafting = true;
        craftCompletionTick = scheduler.getCurrentTick() + durationTicks();
        craftTask = scheduler.schedule(craftCompletionTick, this::finishCrafting);
    }

    private void finishCrafting() {
        craftTask = null;
        meter.ran(recipe.machineType(), durationTicks());
        if (!tryDepositOutputs()) {
            stalled = true;
            return;
        }
        crafting = false;
        tryFlushOutputs(1);
        tryStartCrafting();
    }

    private boolean tryDepositOutputs() {
        for (int i = 0; i < recipe.outputCount(); i++) {
            RecipeIngredient out = recipe.outputs().get(i);
            if (out.amount() > getOutputCapacity(i) - outputCounts[i]) return false;
        }
        for (int i = 0; i < recipe.outputCount(); i++) {
            outputCounts[i] += recipe.outputs().get(i).amount();
        }
        return true;
    }

    /** Pushes buffered outputs while the ports take them; the kth item of a {@code dt}-tick step is that much older. */
    private void tryFlushOutputs(int dt) {
        boolean freedSpace = false;
        for (int i = 0; i < outputPorts.size(); i++) {
            Port port = outputPorts.get(i);
            ResourceLocation itemId = recipe.outputs().get(i).itemId();
            for (int handed = 0; outputCounts[i] > 0; handed++) {
                Payload single = new Payload(itemId, 1);
                if (!port.canAccept(single)) break;
                port.acceptAged(single, 0, Port.handOverAge(dt, handed));
                outputCounts[i]--;
                freedSpace = true;
            }
        }
        if (freedSpace) tryStartCrafting();
    }

    /** One pending payment, relative to this machine's scheduler even across power loss. */
    public long remainingWork() {
        if (stalled) return 0;
        if (!crafting) return -1;
        if (pausedRemainingTicks >= 0) return Math.max(1, pausedRemainingTicks);
        return Math.max(1, craftCompletionTick - scheduler.getCurrentTick());
    }

    /** The returned batch was paid before it left or in the simulator. Do not start it again. */
    public void restoreWork(int[] inputs, int[] outputs, long remaining) {
        if (remaining < -1 || remaining > Integer.MAX_VALUE
                || inputs.length != inputCounts.length || outputs.length != outputCounts.length)
            throw new IllegalArgumentException("Invalid craft handover");
        cancelScheduledTask();
        crafting = remaining >= 0;
        stalled = remaining == 0;
        craftCompletionTick = -1;
        pausedRemainingTicks = remaining > 0 ? remaining : -1;
        System.arraycopy(inputs, 0, inputCounts, 0, inputs.length);
        System.arraycopy(outputs, 0, outputCounts, 0, outputs.length);
        if (crafting) resumeFromPowerLoss();
        else tryStartCrafting();
    }

    /**
     * Sets the buffers to what a line replayed elsewhere left in them (#2215) and drops any craft under way (the
     * replay carried it), then starts the next craft if it can.
     */
    public void restoreBuffers(int[] inputs, int[] outputs) {
        cancelScheduledTask();
        crafting = false;
        stalled = false;
        pausedRemainingTicks = -1;
        for (int i = 0; i < inputCounts.length && i < inputs.length; i++) inputCounts[i] = Math.max(0, inputs[i]);
        for (int i = 0; i < outputCounts.length && i < outputs.length; i++) outputCounts[i] = Math.max(0, outputs[i]);
        tryStartCrafting();
    }

    public void cancelScheduledTask() {
        if (craftTask != null) {
            craftTask.cancel();
            craftTask = null;
        }
    }

    /**
     * Debug-only: abandon any in-progress craft and drain all buffers so setRecipe() can work.
     */
    public void forceClear() {
        if (handed || waiting) return;
        if (craftTask != null) {
            craftTask.cancel();
            craftTask = null;
        }
        crafting = false;
        stalled = false;
        craftCompletionTick = -1;
        pausedRemainingTicks = -1;
        Arrays.fill(inputCounts, 0);
        Arrays.fill(outputCounts, 0);
    }

    public int getInputAmount(int index) {
        return inputCounts[index];
    }

    public int getInputCapacity(int index) {
        return Math.multiplyExact(recipe.inputs().get(index).amount(), bufferMultiplier + stretchBatches());
    }

    public void setInputAmountClientSide(int index, int amount) {
        inputCounts[index] = amount;
    }

    public int tryExtractInput(int index, int amount) {
        if (handed || waiting || amount <= 0) return 0;
        int taken = Math.min(amount, inputCounts[index]);
        inputCounts[index] -= taken;
        return taken;
    }

    public int getOutputAmount(int index) {
        return outputCounts[index];
    }

    public int getOutputCapacity(int index) {
        return Math.multiplyExact(recipe.outputs().get(index).amount(), bufferMultiplier + stretchBatches());
    }

    public int tryInsertOutput(int index, int amount) {
        if (handed || waiting || amount <= 0) return 0;
        int cap = getOutputCapacity(index);
        int room = Math.max(0, cap - outputCounts[index]);
        int inserted = Math.min(amount, room);
        outputCounts[index] += inserted;
        return inserted;
    }

    public int tryExtractOutput(int index, int amount) {
        if (handed || waiting || amount <= 0) return 0;
        int taken = Math.min(amount, outputCounts[index]);
        outputCounts[index] -= taken;
        return taken;
    }

    public void setOutputAmountClientSide(int index, int amount) {
        outputCounts[index] = amount;
    }

    public Map<ResourceLocation, Integer> setRecipeWithRefund(MachineRecipe newRecipe, List<Port> newOutputPorts) {
        if (newOutputPorts.size() != newRecipe.outputCount()) {
            throw new IllegalArgumentException("Expected " + newRecipe.outputCount() + " output ports, got " + newOutputPorts.size());
        }

        if (handed || waiting) return Map.of();
        Map<ResourceLocation, Integer> refund = new HashMap<>();

        for (int i = 0; i < inputCounts.length; i++) {
            int amount = inputCounts[i];
            if (crafting && !stalled) amount += recipe.inputs().get(i).amount(); // in-progress craft's already-consumed inputs
            if (amount > 0) refund.merge(recipe.inputs().get(i).itemId(), amount, Integer::sum);
        }
        for (int i = 0; i < outputCounts.length; i++) {
            int amount = outputCounts[i];
            if (stalled) amount += recipe.outputs().get(i).amount(); // finished craft stuck waiting for output room
            if (amount > 0) refund.merge(recipe.outputs().get(i).itemId(), amount, Integer::sum);
        }

        if (craftTask != null) {
            craftTask.cancel();
            craftTask = null;
        }
        crafting = false;
        stalled = false;
        craftCompletionTick = -1;
        pausedRemainingTicks = -1;

        recipe = newRecipe;
        inputCounts = new int[newRecipe.inputCount()];
        outputCounts = new int[newRecipe.outputCount()];
        outputPorts.clear();
        outputPorts.addAll(newOutputPorts);

        return refund;
    }

    public boolean setRecipe(MachineRecipe newRecipe, List<Port> newOutputPorts) {
        if (crafting || stalled || handed || waiting) return false;
        for (int count : inputCounts) if (count > 0) return false;
        for (int count : outputCounts) if (count > 0) return false;
        if (newOutputPorts.size() != newRecipe.outputCount()) {
            throw new IllegalArgumentException("Expected " + newRecipe.outputCount() + " output ports, got " + newOutputPorts.size());
        }
        this.recipe = newRecipe;
        this.inputCounts = new int[newRecipe.inputCount()];
        this.outputCounts = new int[newRecipe.outputCount()];
        outputPorts.clear();
        outputPorts.addAll(newOutputPorts);
        return true;
    }

    public MachineRecipe getRecipe() { return recipe; }
    public boolean isCrafting() { return crafting; }
    public boolean isStalled() { return stalled; }
    public long getCraftCompletionTick() { return craftCompletionTick; }
    public int[] getInputCounts() { return inputCounts.clone(); }
    public int[] getOutputCounts() { return outputCounts.clone(); }
    public int getBufferMultiplier() { return bufferMultiplier; }
    public List<Port> getOutputPorts() { return List.copyOf(outputPorts); }

    private final class InputSlotPort implements Port {
        private final int index;
        private InputSlotPort(int index) { this.index = index; }

        @Override
        public boolean canAccept(Payload payload) {
            RecipeIngredient ingredient = recipe.inputs().get(index);
            return !handed && !waiting && payload.itemId().equals(ingredient.itemId())
                    && payload.count() > 0 && payload.count() <= getInputCapacity(index) - inputCounts[index];
        }

        @Override
        public void accept(Payload payload) {
            if (!canAccept(payload))
                throw new IllegalStateException("Machine input slot " + index + " cannot accept this payload right now");
            inputCounts[index] += payload.count();
            tryStartCrafting();
        }
    }
}