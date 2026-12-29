package com.cybersicilian.exile_core.cue;

import static org.junit.jupiter.api.Assertions.*;

import io.netty.buffer.Unpooled;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class TellsTest {
    @BeforeAll static void items() {
        if (net.neoforged.fml.loading.LoadingModList.get() == null)
            net.neoforged.fml.loading.LoadingModList.of(List.of(), List.of(), List.of(), List.of(), java.util.Map.of());
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
    }

    private static Tells.Show reading(float share, ItemStack stack) {
        return new Tells.Show(new BlockPos(-4, 20, 1), true, true, 0xabcdef, share, List.of(stack),
                (byte) 1, (byte) -1, List.of(new ItemStack(Items.STICK)), "load:fuel", List.of());
    }

    @Test void freshStacksMatchButNewComponentsAndProgressDoNot() {
        var stack = new ItemStack(Items.COAL);
        var first = reading(0.25f, stack.copy());
        assertTrue(first.sameReading(reading(0.25f, stack)));
        assertFalse(first.sameReading(reading(0.5f, stack)));
        stack.set(DataComponents.CUSTOM_NAME, Component.literal("Other"));
        assertFalse(first.sameReading(reading(0.25f, stack)));
    }

    @Test void viewerPermissionsAndSlipContentInvalidateRefresh() {
        var base = reading(0, ItemStack.EMPTY);
        var known = base.withSlip(List.of(new Tells.Slip(new ItemStack(Items.COAL), Component.literal("10"), "")));
        assertTrue(known.sameReading(base.withSlip(List.of(new Tells.Slip(new ItemStack(Items.COAL), Component.literal("10"), "")))));
        assertFalse(known.sameReading(base));
        assertFalse(known.sameReading(base.withSlip(List.of(new Tells.Slip(new ItemStack(Items.COAL), Component.empty(), "smithing")))));
        assertFalse(known.sameReading(base.withSlip(List.of(new Tells.Slip(new ItemStack(Items.COAL), Component.literal("11"), "")))));
        assertFalse(known.sameReading(base.withSlip(List.of(new Tells.Slip(new ItemStack(Items.STICK), Component.literal("10"), "")))));
    }

    @Test void refreshOnlyCarriesThePosition() {
        // Plain JUnit has no negotiated item registry. Use a waiting dial with no stacks for
        // the wire comparison and test stack contents separately above.
        var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
        try {
            var show = new Tells.Show(new BlockPos(-4, 20, 1), true, true, 0xabcdef, 0.25f,
                    List.of(), (byte) Verb.WAIT.ordinal(), (byte) -1, List.of(), "wait", List.of());
            Tells.Show.CODEC.encode(buf, show);
            int full = buf.readableBytes();
            assertTrue(show.sameReading(Tells.Show.CODEC.decode(buf)));
            assertFalse(buf.isReadable());
            Tells.Refresh.CODEC.encode(buf, new Tells.Refresh(show.pos()));
            assertEquals(8, buf.readableBytes());
            assertEquals(28, full);
            assertEquals(show.pos(), Tells.Refresh.CODEC.decode(buf).pos());
            assertFalse(buf.isReadable());
        } finally {
            buf.release();
        }
    }
}
