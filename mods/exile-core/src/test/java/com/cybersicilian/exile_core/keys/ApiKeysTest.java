package com.cybersicilian.exile_core.keys;

import com.cybersicilian.exile_core.keys.KeyProbe.Result;
import com.cybersicilian.exile_core.keys.WorldKeys.Provider;
import com.cybersicilian.exile_core.keys.WorldKeys.Source;
import io.netty.buffer.Unpooled;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFileAttributeView;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

class ApiKeysTest {
    @TempDir Path root;

    private WorldKeys open(Path world) {
        return new WorldKeys(world, root.resolve("private"), Map.of("TYPESAFE_API_KEY", "fallback")::get);
    }

    @Test void liveRotationFallbackAndWorldIsolation() throws IOException {
        Path world = Files.createDirectory(root.resolve("world"));
        WorldKeys keys = open(world);
        Supplier<String> live = () -> keys.key(Provider.JEV);
        assertEquals("fallback", live.get());
        assertEquals(Source.ENVIRONMENT, keys.source(Provider.JEV));
        assertFalse(Files.exists(root.resolve("private")));
        keys.update(Provider.JEV, "override-one");
        assertEquals("override-one", live.get());
        keys.update(Provider.JEV, "override-two");
        assertEquals("override-two", live.get());
        assertEquals("override-two", open(world).key(Provider.JEV));
        Path marker = world.resolve("exile-key-id");
        assertFalse(Files.readString(marker).contains("override"));
        Path copy = Files.createDirectory(root.resolve("copy"));
        Files.copy(marker, copy.resolve("exile-key-id"));
        assertEquals("fallback", open(copy).key(Provider.JEV));
        keys.update(Provider.JEV, "");
        assertEquals("fallback", live.get());
        assertEquals("fallback", open(world).key(Provider.JEV));
        try (var files = Files.list(root.resolve("private"))) {
            Path file = files.findFirst().orElseThrow();
            assertFalse(Files.readString(file).contains("override"));
            if (Files.getFileAttributeView(file, PosixFileAttributeView.class) != null)
                assertEquals("rw-------", PosixFilePermissions.toString(Files.getPosixFilePermissions(file)));
        }
    }

    @Test void useDoesNotOverwriteAnotherProvider() throws IOException {
        Path world = Files.createDirectory(root.resolve("world"));
        WorldKeys keys = open(world);
        assertFalse(keys.selected());
        keys.update(Provider.OPENAI, "first");
        assertEquals(Provider.OPENAI, keys.writer());
        keys.update(Provider.CLAUDE, "second");
        assertEquals(Provider.CLAUDE, keys.writer());
        keys.update(Provider.OPENAI, null);
        assertEquals(Provider.OPENAI, open(world).writer());
        assertEquals("first", keys.key(Provider.OPENAI));
        assertEquals("second", keys.key(Provider.CLAUDE));
    }

    @Test void badInputAndFailedWritesCannotReplaceLiveKey() throws IOException {
        var keys = open(Files.createDirectory(root.resolve("world")));
        assertFalse(WorldKeys.valid(""));
        assertFalse(WorldKeys.valid("x".repeat(WorldKeys.LIMIT + 1)));
        assertThrows(IllegalArgumentException.class, () -> keys.update(Provider.JEV, "two\nlines"));
        Files.createFile(root.resolve("private"));
        assertThrows(IOException.class, () -> keys.update(Provider.JEV, "bad"));
        assertEquals("fallback", keys.key(Provider.JEV));
    }

    @Test void onlyLocalOwnerOrEncryptedExplicitOp() {
        assertEquals(Result.STATUS, KeyNet.permission(true, true, false, false));
        assertEquals(Result.DENIED, KeyNet.permission(false, true, false, true));
        assertEquals(Result.DENIED, KeyNet.permission(false, false, false, true));
        assertEquals(Result.INSECURE, KeyNet.permission(false, false, true, false));
        assertEquals(Result.STATUS, KeyNet.permission(false, false, true, true));
    }

    @Test void payloadDiagnosticsAndRepliesAreSecretFree() {
        var request = new KeyNet.Request(1, 4, Provider.OPENAI, KeyNet.Action.TEST, "dummy-secret");
        assertFalse(request.toString().contains("dummy-secret"));
        var buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            KeyNet.Request.CODEC.encode(buffer, request);
            assertEquals(request, KeyNet.Request.CODEC.decode(buffer));
            var reply = new KeyNet.Reply(1, 4, Result.REJECTED, Source.NONE, Source.SAVED, Source.ENVIRONMENT,
                    true, true, true, false);
            KeyNet.Reply.CODEC.encode(buffer, reply);
            assertEquals(reply, KeyNet.Reply.CODEC.decode(buffer));
            for (var field : KeyNet.Reply.class.getRecordComponents())
                assertTrue(field.getType().isEnum() || field.getType().isPrimitive());
        } finally {
            buffer.release();
        }
    }

    @Test void probesAreAuthenticatedReadsWithFixedDestinations() {
        for (Provider provider : Provider.values()) {
            var request = KeyProbe.request(provider, "model", "dummy-secret");
            assertEquals("GET", request.method());
            assertEquals("https", request.uri().getScheme());
            assertEquals(switch (provider) {
                case JEV -> "api.typesafe.ai/v1/models";
                case OPENAI -> "api.openai.com/v1/models/model";
                case CLAUDE -> "api.anthropic.com/v1/models/model";
            }, request.uri().getHost() + request.uri().getPath());
            assertTrue(request.timeout().isPresent());
            assertTrue(request.bodyPublisher().isEmpty());
            boolean claude = provider == Provider.CLAUDE;
            assertEquals(claude ? "dummy-secret" : "Bearer dummy-secret",
                    request.headers().firstValue(claude ? "x-api-key" : "Authorization").orElseThrow());
            for (int code : new int[]{401, 403})
                assertEquals(Result.REJECTED, KeyProbe.classify(provider, "model", code, "dummy-secret"));
            assertEquals(Result.LIMIT, KeyProbe.classify(provider, "model", 429, ""));
            assertEquals(Result.UNEXPECTED, KeyProbe.classify(provider, "model", 200, "<html>"));
        }
        assertThrows(IllegalArgumentException.class, () -> KeyProbe.request(Provider.OPENAI, "//other", "test"));
        String models = "{\"models\":[{\"name\":\"jev-latest\"}]}";
        assertEquals(Result.VALID, KeyProbe.classify(Provider.JEV, "jev-latest", 200, models));
        assertEquals(Result.MODEL, KeyProbe.classify(Provider.JEV, "other", 200, models));
        assertEquals(Result.VALID, KeyProbe.classify(Provider.OPENAI, "model", 200, "{\"id\":\"model\",\"object\":\"model\"}"));
        assertEquals(Result.VALID, KeyProbe.classify(Provider.CLAUDE, "model", 200, "{\"id\":\"model\",\"type\":\"model\"}"));
    }
}
