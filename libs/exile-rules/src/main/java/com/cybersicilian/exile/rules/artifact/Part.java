package com.cybersicilian.exile.rules.artifact;

import java.util.Locale;

/**
 * A part of an artifact that one material fills (docs/realms.md R9). A material lists the parts it can fill
 * ({@link ArtifactMaterial#parts()}); a form lists the parts it is made of ({@link ArtifactForm#parts()}).
 */
public enum Part {
    /** A blade or axe head: the edge or the striking end. */
    HEAD(ArtSlot.HEAD),
    /** A haft, grip or pole. */
    HANDLE(ArtSlot.GRIP),
    /** A guard, wrap, cord or strap. */
    BINDING(ArtSlot.GRIP),
    /** Armour plate, or the carved body of an idol. */
    PLATE(ArtSlot.BODY),
    /** Worked metal that holds the rest: a band, a cup, a clasp, a crown's circlet. */
    SETTING(ArtSlot.BODY),
    /** A set stone or crystal. Optional on every form that takes one. */
    GEM(ArtSlot.GEM),
    /** Cloth, hide or a cover: a banner's field, a book's binding. */
    CLOTH(ArtSlot.BODY),
    /** A shaped wooden body: an instrument's. */
    FRAME(ArtSlot.BODY);

    /** The layer of the assembled sprite this part is drawn on. */
    public final ArtSlot art;

    Part(ArtSlot art) { this.art = art; }

    public String id() { return name().toLowerCase(Locale.ROOT); }
}
