package com.cybersicilian.exile.rules.work;

/** A projected output's limiting factor. The subject is an input, room or trade id, never a client order. */
public enum SupplyCause { NONE, INPUT, ROOM, STAFF, CLOSED, PHYSICAL, BUSY }
