import assert from "node:assert/strict";
import {timingSafeEqual, webcrypto} from "node:crypto";
import worker from "./worker.mjs";

if (!globalThis.crypto) globalThis.crypto = webcrypto;
crypto.subtle.timingSafeEqual ??= timingSafeEqual;
const token = "x".repeat(40);
const manifest = "a".repeat(64);
const version = "0.1.0-alpha.20270101.10.2";
let writes = 0;
const bucket = {
  get: async key => key === "manifests/" + manifest ? {json: async () => ({versionId: version})} : null,
  put: async () => { writes++; }
};
for (const versionId of [version, undefined, "0.1.0-alpha.20270101.10.1"]) {
  const body = JSON.stringify({manifest, expected: null, versionId});
  const request = new Request("https://example.invalid/v1/channels/nightly", {
    method: "PUT", body, headers: {Authorization: "Bearer " + token, "Content-Length": String(body.length)}
  });
  const response = await worker.fetch(request, {PUBLISH_TOKEN: token, PACK: bucket, SERVER_READ: "test"});
  assert.equal(response.status, 422);
}
assert.equal(writes, 0);
