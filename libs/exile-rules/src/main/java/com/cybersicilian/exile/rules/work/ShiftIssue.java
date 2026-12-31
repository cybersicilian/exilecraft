package com.cybersicilian.exile.rules.work;

/** One observed reason a staffed shift could not start. The subject is a good or a room type. */
public record ShiftIssue(Kind kind, String subject) {
    public enum Kind { NO_INPUT, PROTECTED, NO_SEAT }

    public boolean room() { return kind==Kind.NO_SEAT; }
}
