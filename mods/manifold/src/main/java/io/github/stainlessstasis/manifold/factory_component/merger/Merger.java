package io.github.stainlessstasis.manifold.factory_component.merger;

import io.github.stainlessstasis.manifold.factory_component.FactoryComponent;
import io.github.stainlessstasis.manifold.factory_component.Payload;
import io.github.stainlessstasis.manifold.factory_component.Port;
import io.github.stainlessstasis.manifold.factory_component.Steppable;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.*;

public class Merger implements FactoryComponent, Steppable {
    public static final int MAX_INPUTS = 3;

    /** Per input, oldest first. One item while live; a measured merger holds one step's worth more per input. */
    private final List<Deque<Payload>> buffer = new ArrayList<>(MAX_INPUTS);
    private final Map<Direction, Integer> inputFaces = new EnumMap<>(Direction.class);
    private @Nullable Port output;
    /** The index of which input the merger is accepting from. Mergers merge payloads as round-robin */
    private int nextInputIndex = 0;
    private int measuredWindow = 0;

    public Merger() {
        for (int i = 0; i < MAX_INPUTS; i++) buffer.add(new ArrayDeque<>(1));
    }

    public static Merger restore(int nextInputIndex, Map<Direction, Integer> inputFaces, List<List<ResourceLocation>> bufferedItemIds) {
        Merger merger = new Merger();
        merger.nextInputIndex = nextInputIndex;
        for (var entry : inputFaces.entrySet()) merger.assignInputFace(entry.getKey(), entry.getValue());
        for (int i = 0; i < MAX_INPUTS && i < bufferedItemIds.size(); i++) {
            for (ResourceLocation itemId : bufferedItemIds.get(i)) merger.buffer.get(i).add(new Payload(itemId));
        }
        return merger;
    }

    public void assignInputFace(Direction face, int slotIndex) {
        if (slotIndex < 0 || slotIndex >= MAX_INPUTS) throw new IllegalArgumentException("Invalid input slot " + slotIndex);
        inputFaces.put(face, slotIndex);
    }

    public void clearFaceAssignment(Direction face) {
        inputFaces.remove(face);
    }

    public @Nullable Port inputPortForFace(Direction face) {
        Integer slot = inputFaces.get(face);
        return slot != null ? getInputPort(slot) : null;
    }

    public Map<Direction, Integer> getInputFaceAssignments() { return Map.copyOf(inputFaces); }

    public void setOutput(@Nullable Port output) { this.output = output; }
    public @Nullable Port getOutput() { return output; }
    public int getNextInputIndex() { return nextInputIndex; }

    @Override
    public void setOutputPort(int slot, Port port) { setOutput(port); }

    @Override
    public int outputSlotCount() { return 1; }

    @Override
    public void setMeasuredWindow(int ticks) { this.measuredWindow = Math.max(ticks, 0); }

    /** The front item of each input, null where empty (what the block shows). */
    public ResourceLocation[] getBufferedItemIds() {
        ResourceLocation[] result = new ResourceLocation[MAX_INPUTS];
        for (int i = 0; i < MAX_INPUTS; i++) {
            Payload front = buffer.get(i).peekFirst();
            result[i] = front != null ? front.itemId() : null;
        }
        return result;
    }

    /** Every buffered item, per input, oldest first (for saving). */
    public List<List<ResourceLocation>> getAllBufferedItemIds() {
        List<List<ResourceLocation>> result = new ArrayList<>(MAX_INPUTS);
        for (Deque<Payload> queue : buffer) {
            List<ResourceLocation> ids = new ArrayList<>(queue.size());
            for (Payload payload : queue) ids.add(payload.itemId());
            result.add(ids);
        }
        return result;
    }

    public Port getInputPort(int index) {
        return new Port() {
            @Override
            public boolean canAccept(Payload payload) { return buffer.get(index).size() < 1 + measuredWindow; }

            @Override
            public void accept(Payload payload) { acceptWithOverflow(payload, 0); }

            @Override
            public void acceptWithOverflow(Payload payload, double overflowAmount) {
                if (!canAccept(payload)) throw new IllegalStateException("Merger input " + index + " is jammed at entry");
                buffer.get(index).add(payload);
            }
        };
    }

    public void tick(long currentTick) {
        step(currentTick, 1);
    }

    /** Hands one item per tick of {@code dt} to the output, taking inputs round-robin. */
    @Override
    public void step(long currentTick, int dt) {
        if (output == null) return;
        for (int handed = 0; handed < dt; handed++) {
            if (!handOverOne(Port.handOverAge(dt, handed))) return;
        }
    }

    private boolean handOverOne(int ageTicks) {
        for (int i = 0; i < MAX_INPUTS; i++) {
            int index = (nextInputIndex + i) % MAX_INPUTS;
            Payload payload = buffer.get(index).peekFirst();
            if (payload == null || !output.canAccept(payload)) continue;
            output.acceptAged(payload, 0, ageTicks);
            buffer.get(index).removeFirst();
            nextInputIndex = (index + 1) % MAX_INPUTS;
            return true;
        }
        return false;
    }
}
