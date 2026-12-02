package com.cybersicilian.exile_wilderness.world.landmark;

/** A sign's four lines from a name and a last line, the name wrapped at a space over two lines when it is long. */
public final class SignLines {
    /** About what fits on a sign's face, in characters. */
    public static final int WIDTH = 15;

    private SignLines() {
    }

    /** The name over one or two lines, then the last line (a summit's height, say). */
    public static String[] of(String name, String last) {
        if (name.length() <= WIDTH) {
            return new String[] {name, "", last, ""};
        }
        int cut = name.lastIndexOf(' ', WIDTH);
        if (cut <= 0) {
            return new String[] {name.substring(0, WIDTH), "", last, ""};
        }
        return new String[] {name.substring(0, cut), name.substring(cut + 1), "", last};
    }
}
