const find = (id) => document.getElementById(id);
const form = find("form");
const status = find("status");
async function request(value) {
  const r = await fetch(
    "/admin/data",
    value
      ? {
          method: "POST",
          headers: { "Content-Type": "application/json" },
          body: JSON.stringify(value),
        }
      : {},
  );
  if (!r.ok) throw Error("Access denied or request failed");
  return r.json();
}
async function load() {
  const start = performance.now();
  const data = await request();
  status.textContent = [
    data.write ? "Administrator" : "Viewer",
    data.configured ? "Provider configured" : "Provider configuration missing",
    Math.round(performance.now() - start) + " ms to load",
  ].join(" • ");
  form.hidden = false;
  find("monitor").hidden = !data.configured;
  form.querySelector("fieldset").disabled = !data.write;
  for (const [name, value] of Object.entries(data.controls)) {
    const field = form.elements.namedItem(name);
    if (name === "maintenance") field.checked = value;
    else field.value = Array.isArray(value) ? value.join(", ") : value;
  }
  for (const key of ["reports", "audit"]) {
    const list = find(key);
    list.replaceChildren();
    if (!data[key].length) list.textContent = "No entries";
    for (const row of data[key]) {
      const entry = document.createElement("article");
      entry.textContent =
        new Date(row.created).toLocaleString() +
        "  ·  " +
        (row.kind || row.actor) +
        "\n" +
        (row.change ||
          [row.status, row.title, row.message].filter(Boolean).join(" · "));
      if (row.status === "open" && data.write) {
        const b = document.createElement("button");
        b.textContent = "Resolve";
        b.onclick = () => save({ resolve: row.id });
        entry.append(b);
      }
      list.append(entry);
    }
  }
}
function failed() {
  status.textContent =
    "Request failed. Check your access and inputs, then refresh.";
}
async function save(value) {
  if (!confirm("Apply this change to CineNova?")) return;
  try {
    await request(value);
    await load();
  } catch {
    failed();
  }
}
form.onsubmit = (e) => {
  e.preventDefault();
  const data = Object.fromEntries(new FormData(form));
  data.maintenance = form.elements.maintenance.checked;
  for (const key of ["blocked", "featured", "hidden"])
    data[key] = data[key]
      .split(",")
      .map((x) => x.trim())
      .filter(Boolean);
  save(data);
};
find("monitor").onclick = async () => {
  const health = find("health");
  find("monitor").disabled = true;
  health.textContent = "Checking the first catalogue page for your region…";
  try {
    const response = await fetch("/admin/monitor");
    if (!response.ok) throw Error();
    const page = await response.json();
    health.textContent = [
      page.latency + " ms",
      page.count + " visible titles on the first page",
      page.streaming + " streamable",
      page.downloads + " downloadable",
    ].join(" · ");
  } catch {
    health.textContent = "Catalogue check failed. Verify access and provider health.";
  } finally {
    find("monitor").disabled = false;
  }
};
load().catch(failed);
