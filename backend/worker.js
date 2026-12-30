import { z } from "zod";
import { createRemoteJWKSet, jwtVerify } from "jose";
import {
  id,
  normalize,
  authorize,
  upstream,
  selection,
  failure,
} from "./provider.js";
const controls = z.strictObject({
  maintenance: z.boolean().default(false),
  announcement: z.string().max(500).default(""),
  blocked: z.array(id).max(500).default([]),
  featured: z.array(id).max(12).default([]),
  hidden: z.array(z.string().min(1).max(80)).max(50).default([]),
  version: z
    .string()
    .regex(/^\d+\.\d+\.\d+$/)
    .default("1.0.0"),
});
const report = z.strictObject({
  kind: z.enum(["content", "download", "takedown", "app"]),
  title: id.optional(),
  message: z.string().trim().min(3).max(1200),
});
const headers = {
  "Cache-Control": "no-store",
  "X-Content-Type-Options": "nosniff",
  "Referrer-Policy": "no-referrer",
  "Content-Security-Policy":
    "default-src 'self'; base-uri 'none'; frame-ancestors 'none'; form-action 'self'",
};
const json = (body, status = 200) => Response.json(body, { status, headers });
async function input(req, schema) {
  if (
    !req.headers.get("content-type")?.startsWith("application/json") ||
    Number(req.headers.get("content-length") ?? Infinity) > 65536
  )
    failure(413, "invalid_body");
  const value = schema.safeParse(await req.json().catch(() => null));
  if (!value.success) failure(400, "invalid_request");
  return value.data;
}
let keys;
async function admin(req, env, url) {
  const token = req.headers.get("CF-Access-Jwt-Assertion");
  if (!token || !env.ACCESS_AUD || !env.ACCESS_ISSUER || !env.ADMINS)
    failure(403, "forbidden");
  keys ??= createRemoteJWKSet(
    new URL("/cdn-cgi/access/certs", env.ACCESS_ISSUER),
  );
  const { payload } = await jwtVerify(token, keys, {
    issuer: env.ACCESS_ISSUER,
    audience: env.ACCESS_AUD,
    algorithms: ["RS256"],
    requiredClaims: ["exp", "email", "sub"],
  }).catch(() => failure(403, "forbidden"));
  const write = env.ADMINS.split(",").includes(payload.email);
  if (!write && !env.VIEWERS?.split(",").includes(payload.email))
    failure(403, "forbidden");
  if (req.method === "GET") {
    if (url.pathname === "/admin/monitor") {
      const start = Date.now();
      const feed = await upstream(env, "/home?page=1", req.cf?.country || "XX");
      const titles = normalize(feed?.items, env, await config(env));
      return json({
        latency: Date.now() - start,
        count: titles.length,
        streaming: titles.filter((t) => t.stream).length,
        downloads: titles.filter((t) => t.downloads.length > 0).length,
      });
    }
    if (url.pathname === "/admin/data") {
      const [reports, audit] = await env.DB.batch(
        ["reports", "audit"].map((t) =>
          env.DB.prepare(
            "SELECT * FROM " + t + " ORDER BY created DESC LIMIT 100",
          ),
        ),
      );
      return json({
        controls: await config(env),
        reports: reports.results,
        audit: audit.results,
        write,
        configured: ready(env),
      });
    }
    const file = {
      "/admin": "index.html",
      "/admin/app.js": "app.js",
      "/admin/style.css": "style.css",
    }[url.pathname];
    if (!file) failure(404, "missing");
    const r = await env.ASSETS.fetch(
      new URL(file === "index.html" ? "/" : "/" + file, url.origin),
    );
    return new Response(r.body, {
      status: r.status,
      headers: { "Content-Type": r.headers.get("content-type"), ...headers },
    });
  }
  if (
    !write ||
    req.headers.get("Origin") !== url.origin ||
    req.method !== "POST" ||
    url.pathname !== "/admin/data"
  )
    failure(403, "forbidden");
  const value = await input(
    req,
    z.union([controls.required(), z.strictObject({ resolve: z.uuid() })]),
  );
  const op = value.resolve
    ? env.DB.prepare("UPDATE reports SET status='resolved' WHERE id=?").bind(
        value.resolve,
      )
    : env.DB.prepare("INSERT OR REPLACE INTO controls VALUES (1,?)").bind(
        JSON.stringify(value),
      );
  await env.DB.batch([
    op,
    env.DB.prepare("INSERT INTO audit VALUES (?,?,?,?)").bind(
      crypto.randomUUID(),
      Date.now(),
      payload.sub,
      JSON.stringify(value),
    ),
  ]);
  return json({ ok: true });
}
const ready = (env) =>
  Boolean(env.PROVIDER_TOKEN && env.PROVIDER_ORIGIN && env.MEDIA_HOSTS);
async function config(env) {
  const row = await env.DB.prepare(
    "SELECT value FROM controls WHERE id=1",
  ).first();
  return controls.parse(row ? JSON.parse(row.value) : {});
}
export async function route(req, env, region) {
  const url = new URL(req.url),
    path = url.pathname;
  if (url.protocol !== "https:") failure(400, "https_required");
  if (
    !(
      await env.LIMIT.limit({
        key: req.headers.get("CF-Connecting-IP") || "unknown",
      })
    ).success
  )
    failure(429, "rate_limited");
  if (path.startsWith("/admin")) return admin(req, env, url);
  if (path === "/health")
    return json({ gateway: "online", providerConfigured: ready(env) });
  const c = await config(env);
  if (req.method === "GET" && path === "/v1/config")
    return json({
      maintenance: c.maintenance,
      announcement: c.announcement,
      version: c.version,
    });
  if (req.method === "POST" && path === "/v1/reports") {
    const r = await input(req, report);
    await env.DB.prepare(
      "INSERT INTO reports(id,created,kind,title,message) VALUES (?,?,?,?,?)",
    )
      .bind(crypto.randomUUID(), Date.now(), r.kind, r.title ?? null, r.message)
      .run();
    return json({ ok: true }, 201);
  }
  if (c.maintenance) failure(503, "maintenance");
  const kind = path.match(/^\/v1\/(playback|download)\/session$/)?.[1];
  if (req.method === "POST" && kind) {
    const selected = await input(req, selection);
    if (
      c.blocked.includes(selected.id) ||
      (kind === "playback" ? env.STREAM_RIGHTS : env.DOWNLOAD_RIGHTS) !==
        "confirmed"
    )
      failure(403, "unavailable");
    const items = normalize(
      [await upstream(env, "/titles/" + selected.id, region)],
      env,
      c,
    );
    const t = items[0];
    if (
      !t ||
      t.id !== selected.id ||
      !(kind === "playback" ? t.stream : t.downloads.includes(selected.quality))
    )
      failure(403, "unavailable");
    return json(
      authorize(
        await upstream(env, "/" + kind + "/session", region, selected),
        kind,
        selected,
        region,
        env,
      ),
    );
  }
  if (
    req.method !== "GET" ||
    !/^\/v1\/(home|trending|movies|series|search|series\/[\w-]{1,90}\/episodes)$/.test(
      path,
    )
  )
    failure(404, "missing");
  const query = z
    .strictObject({
      page: z.coerce.number().int().min(1).max(10000).default(1),
      q: z.string().trim().max(120).optional(),
    })
    .safeParse(Object.fromEntries(url.searchParams));
  if (!query.success) failure(400, "invalid_request");
  const out = await upstream(
    env,
    path.slice(3) + "?" + new URLSearchParams(query.data),
    region,
  );
  const items = normalize(out?.items, env, c);
  if (path === "/v1/home")
    items.sort(
      (a, b) =>
        Number(c.featured.includes(b.id)) - Number(c.featured.includes(a.id)),
    );
  return json({ items, more: out?.more === true });
}
export default {
  async fetch(req, env) {
    try {
      return await route(req, env, req.cf?.country || "XX");
    } catch (e) {
      return json(
        {
          error:
            e instanceof Error && e.status && /^[a-z_]+$/.test(e.code)
              ? e.code
              : "internal_error",
        },
        [400, 403, 404, 410, 413, 429, 502, 503].includes(e.status)
          ? e.status
          : 500,
      );
    }
  },
};
