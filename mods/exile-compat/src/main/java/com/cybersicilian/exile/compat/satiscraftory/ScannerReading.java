package com.cybersicilian.exile.compat.satiscraftory;

import com.cybersicilian.exile.rules.Scaling;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.skills.ExileSkills;
import io.github.stainlessstasis.satiscraftory.resource_scan.ScanReading;

/**
 * The resource scanner's richness read is Act 6's prospecting (#2370; docs/progression/signatures.md, the ore-cue
 * ladder). Below it the scanner (Act 1) says only which kinds lie under each chunk; from Mining 45, the skill level
 * that stands at the start of Act 6's band, it reads how much, the same level at which the prospector's pick reads a
 * vein's size. A skill level, not an unlock flag: the gate is soft and moves with the player (rule: soft gates).
 */
public final class ScannerReading {
    static final int ACT = 6;
    static final int LEVEL = Scaling.ACT_BANDS[ACT][0] / Scaling.SKILL_SCALE;

    private ScannerReading() {}

    public static void install() {
        ScanReading.install(p -> ExileSkills.level(p, Skill.MINING) >= LEVEL);
    }
}
