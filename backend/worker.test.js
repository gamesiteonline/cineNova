import test from "node:test";
import assert from "node:assert/strict";
import worker from "./worker.js";
import { authorize, normalize } from "./provider.js";
const env = {
  MEDIA_HOSTS: "media.invalid",
  STREAM_RIGHTS: "confirmed",
  DOWNLOAD_RIGHTS: "confirmed",
  LIMIT: { limit: async () => ({ success: true }) },
  DB: { prepare: () => ({ first: async () => null }) },
};
const record = {
  type: "movie",
  id: "a",
  title: "unit",
  stream: true,
  downloads: [720],
  token: "private",
};
const config = { blocked: [], hidden: [] };
const permit = {
  id: "a",
  kind: "download",
  permitted: true,
  region: "TZ",
  expires: 200,
  url: "https://media.invalid/test",
  quality: 720,
  format: "mp4",
  sha256: "0".repeat(64),
  bytes: 42,
  protection: "clear",
  offlineUntil: 400,
};
const grant = (data) =>
  authorize(data, "download", { id: "a", quality: 720 }, "TZ", env, 100);
test("only whitelisted fields and unique IDs", () => {
  const out = normalize([record, record], env, config);
  assert.equal(out.length, 1);
  assert.equal(out[0].token, undefined);
  assert.deepEqual(out[0].downloads, [720]);
});
test("rights default to denied", () => {
  const [t] = normalize([record], {}, config);
  assert.deepEqual(t.downloads, []);
  assert.equal(t.stream, false);
});
test("block includes episodes", () =>
  assert.equal(
    normalize([{ ...record, seriesId: "b" }], env, {
      ...config,
      blocked: ["b"],
    }).length,
    0,
  ));
test("positive contract fixture", () =>
  assert.deepEqual(grant(permit), permit));
for (const change of [
  { kind: "playback" },
  { region: "KE" },
  { expires: 99 },
  { id: "b" },
  { permitted: false },
  { url: "https://media.invalid.example/test" },
  { url: "http://media.invalid/test" },
  { quality: 360 },
  { bytes: 0 },
  { offlineUntil: 100 },
  { protection: "drm" },
  { sha256: null },
]) {
  test("reject " + JSON.stringify(change), () =>
    assert.throws(() => grant({ ...permit, ...change })),
  );
}
for (const [path, status] of [
  ["/admin", 403],
  ["/admin/data", 403],
  ["/index.html", 404],
  ["/v1/home", 503],
  ["/v1/search?page=-3", 400],
  ["/v1/config", 200],
]) {
  test(path, async () =>
    assert.equal(
      (await worker.fetch(new Request("https://unit.invalid" + path), env))
        .status,
      status,
    ),
  );
}
test("rate limits", async () =>
  assert.equal(
    (
      await worker.fetch(new Request("https://unit.invalid/health"), {
        LIMIT: { limit: () => ({ success: false }) },
      })
    ).status,
    429,
  ));
