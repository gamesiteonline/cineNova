import { z } from "zod";

export const id = z.string().regex(/^[A-Za-z0-9_-]{1,90}$/);
const label = z.string().trim().min(1).max(160);
const labels = z.array(label).max(80).default([]);
const https = z.url({ protocol: /^https$/ }).refine((raw) => {
  const url = new URL(raw);
  return !url.username && !url.password && !url.port && !url.hash;
});
const title = z.object({
  id,
  type: z.enum(["movie", "series", "episode"]),
  title: label,
  original: label.optional(),
  year: z.number().int().min(1870).max(2200).optional(),
  rating: z.number().min(0).max(10).optional(),
  poster: https.optional(),
  backdrop: https.optional(),
  overview: z.string().max(6000).default(""),
  cast: labels,
  genres: labels,
  audio: labels,
  subtitles: labels,
  categories: labels,
  aliases: labels,
  director: label.optional(),
  country: label.optional(),
  age: label.optional(),
  date: label.optional(),
  runtime: z.number().int().positive().optional(),
  season: z.number().int().nonnegative().optional(),
  episode: z.number().int().positive().optional(),
  seriesId: id.optional(),
  popularity: z.number().finite().default(0),
  stream: z.boolean().default(false),
  downloads: z.array(z.number().int().min(144).max(4320)).max(12).default([]),
});
export const selection = z.strictObject({
  id,
  quality: z.number().int().positive().optional(),
});
const session = z.object({
  id,
  kind: z.enum(["playback", "download"]),
  permitted: z.literal(true),
  region: z.string().length(2),
  expires: z.number().int().positive(),
  url: https,
  format: z.enum(["mp4", "hls", "dash"]),
  quality: z.number().int().positive().optional(),
  bytes: z.number().int().positive().safe().optional(),
  sha256: z
    .string()
    .regex(/^[a-f0-9]{64}$/)
    .optional(),
  protection: z.literal("clear"),
  audio: label.optional(),
  offlineUntil: z.number().int().positive().optional(),
});
export function failure(status, code) {
  throw Object.assign(new Error(code), { status, code });
}
function check(schema, input) {
  const result = schema.safeParse(input);
  if (!result.success) failure(502, "provider_response_invalid");
  return result.data;
}
function permittedHost(url, env) {
  if (!env.MEDIA_HOSTS?.split(",").includes(new URL(url).hostname))
    failure(502, "invalid_media");
}
export function normalize(data, env, controls) {
  const items = check(z.array(title).max(60), data);
  const seen = new Set();
  return items.filter((t) => {
    if (
      seen.has(t.id) ||
      controls.blocked.includes(t.id) ||
      controls.blocked.includes(t.seriesId)
    )
      return false;
    seen.add(t.id);
    for (const url of [t.poster, t.backdrop].filter(Boolean))
      permittedHost(url, env);
    t.stream =
      t.stream && env.STREAM_RIGHTS === "confirmed" && t.type !== "series";
    if (env.DOWNLOAD_RIGHTS !== "confirmed" || t.type === "series")
      t.downloads = [];
    t.categories = t.categories.filter(
      (name) => !controls.hidden.includes(name),
    );
    return true;
  });
}
export function authorize(data, kind, input, country, env, now = Date.now()) {
  const s = check(session, data);
  if (
    s.id !== input.id ||
    s.kind !== kind ||
    s.region !== country ||
    s.expires <= now ||
    s.expires > now + 3600000
  )
    failure(403, "session_denied");
  permittedHost(s.url, env);
  if (
    kind === "download" &&
    (env.DOWNLOAD_RIGHTS !== "confirmed" ||
      s.format !== "mp4" ||
      !s.bytes ||
      !s.sha256 ||
      !input.quality ||
      input.quality !== s.quality ||
      !s.offlineUntil ||
      s.offlineUntil <= now)
  )
    failure(403, "download_denied");
  if (kind === "playback" && env.STREAM_RIGHTS !== "confirmed")
    failure(403, "playback_denied");
  return s;
}

// Interface for a contracted adapter. Never forward arbitrary paths, headers or credentials.
export async function upstream(env, path, region, body) {
  if (!env.PROVIDER_ORIGIN || !env.PROVIDER_TOKEN || !env.MEDIA_HOSTS)
    failure(503, "provider_unavailable");
  const base = check(https, env.PROVIDER_ORIGIN);
  if (
    new URL(base).origin !== base ||
    !/^[A-Z]{2}$/.test(region) ||
    region === "XX"
  )
    failure(403, "region_unavailable");
  for (let attempt = 0; attempt < 2; attempt++) {
    try {
      const response = await fetch(base + path, {
        method: body ? "POST" : "GET",
        redirect: "error",
        signal: AbortSignal.timeout(5500),
        headers: {
          Authorization: "Bearer " + env.PROVIDER_TOKEN,
          "Content-Type": "application/json",
          "X-Region": region,
        },
        body: body ? JSON.stringify(body) : undefined,
      });
      if (response.status === 403) failure(403, "region_unavailable");
      if (response.status === 404) failure(404, "title_unavailable");
      if (response.status === 410) failure(410, "session_expired");
      if (!response.ok) {
        if (!body && attempt === 0 && response.status >= 500) continue;
        failure(503, "provider_unavailable");
      }
      const reader = response.body.getReader();
      let total = 0,
        chunks = [];
      while (true) {
        const { done, value } = await reader.read();
        if (done) break;
        if ((total += value.length) > 2000000) {
          await reader.cancel();
          failure(502, "provider_response_invalid");
        }
        chunks.push(value);
      }
      return JSON.parse(await new Blob(chunks).text());
    } catch (e) {
      if (e.status) throw e;
      if (body || attempt) failure(503, "provider_unavailable");
    }
  }
}
