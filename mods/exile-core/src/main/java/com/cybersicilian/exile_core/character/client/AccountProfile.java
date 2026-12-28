package com.cybersicilian.exile_core.character.client;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.yggdrasil.ProfileResult;
import java.util.UUID;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import org.jetbrains.annotations.Nullable;

/** The already-requested Minecraft profile, only once ready and only for the signed-in account. */
final class AccountProfile {
    private AccountProfile() {}

    static @Nullable GameProfile ready(CompletableFuture<ProfileResult> future, UUID account) {
        try {
            ProfileResult result = future.getNow(null);
            GameProfile profile = result == null ? null : result.profile();
            return profile != null && account.equals(profile.getId()) ? profile : null;
        } catch (CompletionException | CancellationException ignored) {
            return null;
        }
    }
}
