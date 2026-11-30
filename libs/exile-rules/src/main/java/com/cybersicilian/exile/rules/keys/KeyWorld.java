package com.cybersicilian.exile.rules.keys;

/**
 * What a key condition may ask about the player at this moment. The client answers it from the game; tests answer it
 * from a record. Every question is cheap, because the arbiter asks each binding's condition once per tick.
 */
public interface KeyWorld {
    enum Hand { MAIN, OFF, EITHER }

    enum Slot { HEAD, CHEST, LEGS, FEET, ANY }

    boolean holding(Hand hand, IdPattern items);

    boolean wearing(Slot slot, IdPattern items);

    /** Riding a vehicle whose entity type matches ({@link IdPattern#ANY} for any vehicle). */
    boolean riding(IdPattern vehicles);

    /** Off the ground, not swimming or climbing. */
    boolean airborne();

    /** Airborne and moving down. */
    boolean falling();

    /** A screen (inventory, machine, chat) is open. */
    boolean inScreen();

    /** The keys bound to another binding are physically held down (for chords such as "arrows while mining"). */
    boolean held(String binding);
}
