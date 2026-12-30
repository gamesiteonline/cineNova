import { test } from "node:test";
import assert from "node:assert/strict";
import { generateKeyPair, exportJWK, SignJWT } from "jose";
import worker from "./worker.js";

const issuer = "https://access.invalid";
const origin = "https://unit.invalid";
const { privateKey, publicKey } = await generateKeyPair("RS256");
const jwk = await exportJWK(publicKey);
const batches = [];
const env = {
  ACCESS_AUD: "unit",
  ACCESS_ISSUER: issuer,
  ADMINS: "operator@unit.invalid",
  VIEWERS: "viewer@unit.invalid",
  LIMIT: { limit: () => ({ success: true }) },
  DB: {
    prepare(sql) {
      return {
        first: () => null,
        bind: (...params) => ({sql, params})
      };
    },
    batch(stmts) {
      batches.push(stmts);
      return [{results: []}, {results: []}];
    }
  }
};
const change = {
  maintenance: true, version: "1.0.0", featured: [], blocked: [],
  hidden: [], announcement: ""
};
async function call(role, body, source = origin, audience = "unit") {
  const token = await new SignJWT({email: role+"@unit.invalid"})
    .setProtectedHeader({alg: "RS256", kid:"unit"})
    .setIssuer(issuer).setAudience(audience).setSubject("operator-id")
    .setExpirationTime("5m").sign(privateKey);
  const text = JSON.stringify(body);
  return worker.fetch(new Request(origin+"/admin/data", {
    method: body?"POST":"GET",
    headers: {
      "Content-Type":"application/json", "Content-Length": String(text?.length??0),
      "CF-Access-Jwt-Assertion":token, Origin:source
    },
    body: text
  }),env);
}
test("Access assertion and role checks", async (t) => {
  t.mock.method(globalThis,"fetch", async (url) => {
    assert.equal(String(url),issuer+"/cdn-cgi/access/certs");
    return Response.json({keys:[{...jwk, kid:"unit"}]});
  });
  assert.equal((await call("operator",change,origin,"different")).status,403);
  assert.equal((await call("ordinary")).status,403);
  assert.equal((await call("viewer",change)).status,403);
  assert.equal((await call("operator",change,"https://other.invalid")).status,403);
  assert.equal((await call("operator",{})).status,400);
  assert.equal(batches.length,0);
  assert.equal((await (await call("viewer")).json()).write,false);
  assert.equal((await call("operator",change)).status,200);
  const [write,audit] = batches.at(-1);
  assert.match(write.sql,/controls/);
  assert.match(audit.sql,/audit/);
  assert.equal(audit.params[2],"operator-id");
});
