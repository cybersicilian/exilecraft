package com.cybersicilian.exile_wilderness.geo;

import com.cybersicilian.exile.rules.realm.world.Land;
import java.util.Optional;

/**
 * How one region meets a neighbour (RegionFeatures.links): the crossing (open ground, a ford, a bridge site, a pass, a
 * sea lane), where it is in blocks, and the index in {@code from}'s features of the feature it is at: the pass or ford
 * itself, the river a bridge spans, the harbour or coast a sea lane leaves from; empty for open ground. It maps one to
 * one onto the realm rules' {@code Land.Link}.
 */
public record RegionLink(Region.Key from, Region.Key to, Land.Crossing crossing, int x, int z,
                         Optional<Integer> feature) {
}
