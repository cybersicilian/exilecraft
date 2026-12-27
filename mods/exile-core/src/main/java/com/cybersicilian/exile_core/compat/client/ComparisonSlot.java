package com.cybersicilian.exile_core.compat.client;

import java.util.function.BooleanSupplier;

/** A missing Accessories mapping suppresses just that comparison, never equip validation. */
final class ComparisonSlot {
    private ComparisonSlot() {}

    static boolean accepts(String id, BooleanSupplier validator) {
        try {
            return validator.getAsBoolean();
        } catch (IllegalStateException error) {
            // Accessories Compat Layer 0.1.13 throws this instead of returning an absent slot.
            if (("Unable to get the slotType from slotReference or from converting the curios id to accessories! Id: "
                    + id).equals(error.getMessage())) return false;
            throw error;
        }
    }
}
