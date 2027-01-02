package com.cybersicilian.exile.rules.multiblock.form;

import com.cybersicilian.exile.rules.multiblock.form.InterfacePlan.Mount;
import com.cybersicilian.exile.rules.multiblock.form.InterfacePlan.Offset;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Show an optional control wire in the second example when the machine admits
 * one. Keep the original arrangement authoritative for assembly. No change to
 * saved structures, eligibility, the first kit, or the machine's materials.
 */
public final class FittingExamples {
    private FittingExamples() {}

    private static final List<Offset> DIRECTIONS = List.of(
            new Offset(0,0,-1), new Offset(-1,0,0), new Offset(1,0,0), new Offset(0,0,1));

    public static List<List<Mount>> forPlan(InterfacePlan plan) {
        var examples = plan.arrangements();
        if (examples.size() != 2 || examples.get(1).size() >= 16 || !plan.controls().contains("signal")
                || examples.stream().flatMap(List::stream).anyMatch(m -> m.role().equals("signal")))
            return examples;
        var corridor = new HashSet<Offset>();
        var occupied = new HashSet<Offset>();
        var origin = plan.origin();
        for (var part : examples.get(1)) {
            var pos = part.at(0);
            occupied.add(pos);
            boolean aisle = part.role().equals("panel") || part.role().equals("crank");
            int low = aisle ? -origin.y() : pos.y();
            int high = aisle ? Math.max(pos.y(), low + 1) : pos.y();
            for (int h = low; h <= high; h++) {
                var at = new Offset(pos.x(), h, pos.z());
                for (int n = 1; n <= 2; n++) corridor.add(step(at, part.normal(0), n));
            }
        }
        // Prefer an unused block. A second clear side of a paid frame is also legal.
        for (int pass = 0; pass <= 1; pass++) {
            for (int y = 0; y < plan.layers().size(); y++) {
                var layer = plan.layers().get(y);
                for (int z = 0; z < layer.size(); z++) {
                    var row = layer.get(z);
                    for (int x = 0; x < row.length(); x++) {
                        if (row.charAt(x) != plan.frame().charAt(0)) continue;
                        var at = new Offset(x-origin.x(), y-origin.y(), z-origin.z());
                        if (occupied.contains(at) != (pass == 1)) continue;
                        for (var normal : DIRECTIONS) {
                            if (!free(plan, at, normal, corridor)) continue;
                            var wired = new ArrayList<>(examples.get(1));
                            wired.add(new Mount("signal", List.of(at.x(), at.y(), at.z()),
                                    List.of(normal.x(), normal.z())));
                            return List.of(examples.getFirst(), List.copyOf(wired));
                        }
                    }
                }
            }
        }
        return examples;
    }

    private static Offset step(Offset at, Offset vector, int length) {
        return new Offset(at.x()+vector.x()*length, at.y(), at.z()+vector.z()*length);
    }

    private static boolean free(InterfacePlan plan, Offset at, Offset normal, Set<Offset> used) {
        return plan.allows(at,0,"signal",normal.x(),normal.z()) &&
                !used.contains(step(at,normal,1)) && !used.contains(step(at,normal,2));
    }
}
