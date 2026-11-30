package com.cybersicilian.exile.rules.implant;

import com.cybersicilian.exile.rules.body.BodyPart;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * The kinds of implant and the body parts that take them (Design tab: Body, movement and implants): optics sit in the
 * head, a core in the torso, servos in the arms and legs. A definition may name its own part kinds instead.
 */
public enum ImplantKind {
    OPTIC(BodyPart.Kind.HEAD),
    CORE(BodyPart.Kind.TORSO),
    SERVO(BodyPart.Kind.ARM, BodyPart.Kind.LEG);

    private final Set<BodyPart.Kind> parts;

    ImplantKind(BodyPart.Kind first, BodyPart.Kind... rest) { parts = EnumSet.of(first, rest); }

    /** The part kinds this kind of implant fits. */
    public Set<BodyPart.Kind> parts() { return EnumSet.copyOf(parts); }

    public String id() { return name().toLowerCase(Locale.ROOT); }

    public static Optional<ImplantKind> byId(String id) {
        try {
            return Optional.of(valueOf(id.trim().toUpperCase(Locale.ROOT)));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
