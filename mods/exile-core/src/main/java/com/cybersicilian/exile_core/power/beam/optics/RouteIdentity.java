package com.cybersicilian.exile_core.power.beam.optics;

import java.util.List;

/** Stable, unambiguous identities for paths and unordered combiner inputs. */
final class RouteIdentity {
    private RouteIdentity() {}

    static String start(long source) { return "S" + source + ";"; }

    static String through(String route, long position, int face) {
        return route + "P" + position + "," + face + ";";
    }

    static String combine(List<String> inputs) {
        var result = new StringBuilder("C");
        inputs.stream().sorted().forEach(part -> result.append(part.length()).append(':').append(part));
        return result.toString();
    }
}
