import test from "node:test";
import { DatabaseSync } from "node:sqlite";
import { readFileSync } from "node:fs";
import assert from "node:assert/strict";
import worker from "./worker.js";
const db = new DatabaseSync(":memory:");
db.exec(readFileSync(new URL("./schema.sql", import.meta.url), "utf8"));
const env = {
  LIMIT: { limit: async () => ({ success: true }) },
  DB: {
    prepare(sql) {
      const stmt = db.prepare(sql);
      return {
        first: () => stmt.get(),
        bind: (...args) => ({ run: () => stmt.run(...args) }),
      };
    },
  },
};
async function request(path, body) {
  const raw = JSON.stringify(body);
  const req = new Request(
    "https://unit.invalid/v1/" + path,
    body
      ? {
          method: "POST",
          body: raw,
          headers: {
            "Content-Type": "application/json",
            "Content-Length": String(Buffer.byteLength(raw)),
          },
        }
      : {},
  );
  return worker.fetch(req, env);
}
test("reports use bound SQL and are never public", async () => {
  const message = "'; DROP TABLE reports; --";
  assert.equal(
    (await request("reports", { kind: "takedown", message })).status,
    201,
  );
  assert.equal(
    db.prepare("select message from reports").get().message,
    message,
  );
  assert.equal((await request("reports")).status, 404);
  assert.equal(
    (await request("reports", { kind: "app", message: " " })).status,
    400,
  );
});
test("maintenance overrides upstream availability and does not leak blocked ids", async () => {
  db.prepare("INSERT INTO controls VALUES (1,?)").run(
    JSON.stringify({ maintenance: true, blocked: ["blocked"] }),
  );
  assert.deepEqual(await (await request("home")).json(), {
    error: "maintenance",
  });
  assert.deepEqual(await (await request("config")).json(), {
    maintenance: true,
    version: "1.0.0",
    announcement: "",
  });
  assert.equal(
    (await request("reports", { kind: "download", message: "interrupted" }))
      .status,
    201,
  );
});
test("default deny before provider request", async () => {
  db.exec("DELETE FROM controls");
  for (const kind of ["download", "playback"]) {
    assert.equal(
      (await request(kind + "/session", { id: "unit" })).status,
      403,
    );
    assert.equal(
      (await request(kind + "/session", { id: "../bad" })).status,
      400,
    );
  }
});
