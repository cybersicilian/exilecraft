package com.cybersicilian.exile_core.matter;

import com.cybersicilian.exile.rules.matter.Discovery;
import com.cybersicilian.exile.rules.matter.WorldWeights;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import net.minecraft.nbt.CompoundTag;

/** Offline archive fixture. Run against the current archive and Minecraft NBT classes. */
public final class MaterialArchiveRoundTrip {
    public static void main(String[] args) {
        var accepted = trial(20);
        var rejected = trial(21);
        var initial = new Discovery(() -> {});
        initial.observe(accepted, true, (q,s,m) -> CompletableFuture.completedFuture(
                Optional.of(Map.of("response", "COUPLE"))), Runnable::run);
        initial.observe(rejected, true, (q,s,m) -> CompletableFuture.completedFuture(
                Optional.of(Map.of("response", "UNSUPPORTED"))), Runnable::run);
        var old = new CompoundTag();
        old.putByteArray("weights", initial.weights());
        old.putByteArray("journal", initial.journal());
        var notebooks = new CompoundTag();
        var alice = new CompoundTag();
        alice.putString("0", "private observation");
        notebooks.put("alice", alice);
        var bob = new CompoundTag();
        bob.putString("0", "another observation");
        notebooks.put("bob", bob);
        old.put("notebooks", notebooks);
        var legacy = new CompoundTag();
        legacy.putString("opaque", "old sharing record");
        old.put("reports", legacy);
        // This fixture predates specimens; no player or server data is involved.
        var first = new MaterialArchive(old.copy());
        var saved = first.save(new CompoundTag(), null);
        var second = new MaterialArchive(saved.copy());
        var twice = second.save(new CompoundTag(), null);
        check(second.research() != null, "research loads twice");
        check(second.research().revision() == 1, "evidence count");
        check(second.research().read(accepted).result() == WorldWeights.Response.COUPLE, "evidence");
        check(second.research().read(rejected).status() == Discovery.Status.REVIEW, "rejected trial");
        check(twice.getCompound("notebooks").equals(notebooks), "private notebooks");
        check(twice.getCompound("reports").equals(legacy), "legacy sharing data");
        check(old.getCompound("notebooks").equals(notebooks), "original fixture unchanged");
        System.out.println("Material archive second-load regression passed");
    }

    private static Discovery.Trial trial(int degree) {
        return new Discovery.Trial(Discovery.Process.CONTACT,
                new WorldWeights.Input("v1/CONTACT/old-world", degree, 40));
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
