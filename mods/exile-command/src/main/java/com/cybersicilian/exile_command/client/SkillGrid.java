package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile_command.net.SkillNetwork;

/** Six fixed skill slots remain aligned with the group controls, selected work rate and final action. */
record SkillGrid(int width) {
    private int extra() { return Math.max(0, width - 298); }
    int left() { return 92 + extra() * 3 / 10; }
    int col() { return 23 + extra() / 13; }
    int start(int slot) { return left() + slot * col(); }
    int rate() { return start(SkillNetwork.WIDTH); }
    int action() { return width - 40 - extra() / 6; }
    int slot(int dx) { return dx < left() || dx >= rate() ? -1 : (dx - left()) / col(); }
    int turn(int dx) { return dx < (rate() + action()) / 2 ? -1 : 1; }
    int page(int dx) { return dx < (action() + width) / 2 ? -1 : 1; }
}
