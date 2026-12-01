package net.saksolm.monsterexpansion.entity.animations.hitbox;

import org.joml.Vector3f;

public record Keyframe(float timestamp, Vector3f target, AnimationChannel.Interpolations interpolations) {
}
