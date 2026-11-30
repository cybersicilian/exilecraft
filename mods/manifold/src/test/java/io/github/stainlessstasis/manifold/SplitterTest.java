package io.github.stainlessstasis.manifold;

import io.github.stainlessstasis.manifold.factory_component.Payload;
import io.github.stainlessstasis.manifold.factory_component.Port;
import io.github.stainlessstasis.manifold.factory_component.splitter.Splitter;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SplitterTest {
    private static final Payload ITEM = new Payload(ResourceLocation.withDefaultNamespace("iron_ingot"));

    /** A port that takes everything (or nothing while closed) and records what it took. */
    static final class Sink implements Port {
        final List<Payload> received = new ArrayList<>();
        boolean open = true;
        @Override public boolean canAccept(Payload payload) { return open; }
        @Override public void accept(Payload payload) { received.add(payload); }
    }

    @Test
    void alternatesBetweenTwoOutputs() {
        Splitter splitter = new Splitter();
        Sink left = new Sink(), right = new Sink();
        splitter.setOutput(0, left);
        splitter.setOutput(2, right); // slot 1 empty: skipped

        List<Sink> order = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            int beforeLeft = left.received.size();
            splitter.inputPort.accept(ITEM);
            order.add(left.received.size() > beforeLeft ? left : right);
        }

        assertEquals(List.of(left, right, left, right, left, right), order);
    }

    @Test
    void roundRobinsAcrossThreeOutputs() {
        Splitter splitter = new Splitter();
        Sink a = new Sink(), b = new Sink(), c = new Sink();
        splitter.setOutput(0, a);
        splitter.setOutput(1, b);
        splitter.setOutput(2, c);
        for (int i = 0; i < 9; i++) splitter.inputPort.accept(ITEM);
        assertEquals(3, a.received.size());
        assertEquals(3, b.received.size());
        assertEquals(3, c.received.size());
    }

    @Test
    void skipsABlockedOutputAndJamsWhenAllAreBlocked() {
        Splitter splitter = new Splitter();
        Sink a = new Sink(), b = new Sink();
        splitter.setOutput(0, a);
        splitter.setOutput(1, b);
        b.open = false;
        for (int i = 0; i < 4; i++) splitter.inputPort.accept(ITEM);
        assertEquals(4, a.received.size());

        a.open = false;
        assertFalse(splitter.inputPort.canAccept(ITEM));
        assertThrows(IllegalStateException.class, () -> splitter.inputPort.accept(ITEM));
    }
}
