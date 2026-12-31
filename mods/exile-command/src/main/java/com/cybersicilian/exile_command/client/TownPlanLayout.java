package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile_command.client.TownPlan.Choice;
import static com.cybersicilian.exile_command.client.TownPlan.*;

/** Fixed tool positions. Live counts, estimates and advice cannot move a brush under the cursor. */
record TownPlanLayout(int width, int height) {
    static final int NORTH = 19, TH = 18, BH = 33;
    int x() { return (width - span()) / 2; }
    int span() { return Math.min(width - 12, 640); }
    int bottom() { return height - BH - 4; }
    int hint() { return bottom() - 16; }
    int top(int i) { return x() + 2 + i * (span() - 4) / TOP.size(); }
    boolean small() { return span() < 502; }
    private int more() { return small() ? 17 : 22; }
    private int confirm() { return small() ? 48 : 66; }
    int col(int i) {
        int mini = (i > 4 ? 1 : 0) + (i > 8 ? 1 : 0);
        int ordinary = Math.min(BRUSHES.size(), i - mini);
        int space = span() - 4 - 2 * more() - confirm();
        return x() + 2 + ordinary * space / BRUSHES.size() + mini * more() + (i > 9 ? confirm() : 0);
    }

    boolean within(double mx, double my) {
        return mx >= x() && mx < x() + span() &&
                (my >= NORTH && my < NORTH + TH || my >= hint() && my < bottom() + BH);
    }

    Choice at(double mx, double my) {
        if (!within(mx, my) || mx < x() + 2 || mx >= x() + span() - 2) return null;
        if (my < NORTH + TH) {
            for (int i = 0; i < TOP.size(); i++) if (mx < top(i + 1)) return TOP.get(i);
        } else if (my >= bottom()) {
            for (int i = 0; i < BOTTOM.size(); i++) if (mx < col(i + 1)) return BOTTOM.get(i);
        }
        return null;
    }
}
