const $ = (s) => document.querySelector(s);
const store = {
  get(k, d) { try { return JSON.parse(localStorage.getItem(k)) ?? d; } catch { return d; } },
  set(k, v) { try { localStorage.setItem(k, JSON.stringify(v)); } catch {} },
};

const SUGGESTIONS = [
  "How gravitation works", "Photosynthesis", "Electromagnetic induction", "DNA replication",
  "How a transistor works", "Fourier transform", "Black holes", "Krebs cycle",
  "Special relativity", "How the heart pumps blood", "Derivatives in calculus", "Chemical bonding",
  "If z is a complex number such that |z − 1| = |z + 1|, find the locus of z",
  "A ball is projected at 30° with speed 20 m/s. Find the maximum height reached",
  "What is the hybridisation and shape of XeF4?",
];

let state = { query: "", results: [], index: 0 };

function fmtTime(s) {
  if (!s) return "";
  const h = Math.floor(s / 3600), m = Math.floor((s % 3600) / 60), sec = s % 60;
  return (h ? `${h}:${String(m).padStart(2, "0")}` : m) + ":" + String(sec).padStart(2, "0");
}
function fmtViews(n) {
  if (!n) return "";
  return Intl.NumberFormat("en", { notation: "compact" }).format(n) + " views";
}
function esc(s) {
  return String(s).replace(/[&<>"']/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" })[c]);
}

function chip(text, onClick) {
  const b = document.createElement("button");
  b.className = "chip"; b.type = "button"; b.textContent = text; b.onclick = onClick;
  return b;
}

function renderHome() {
  $("#chips").replaceChildren(...SUGGESTIONS.map((s) => chip(s, () => search(s))));
  const recent = store.get("recent", []);
  $("#recentWrap").hidden = !recent.length;
  $("#recent").replaceChildren(...recent.map((s) => chip(s, () => search(s))));
  const saved = store.get("saved", []);
  $("#savedWrap").hidden = !saved.length;
  $("#saved").replaceChildren(...saved.map((v) => {
    const d = document.createElement("div");
    d.className = "card";
    d.innerHTML = `<img src="${esc(v.thumb)}" alt=""><div><strong>${esc(v.title)}</strong><br><span style="color:var(--muted)">${esc(v.topic)}</span></div>`;
    d.onclick = () => { state = { query: v.topic, results: [v], index: 0 }; showWatch(); };
    return d;
  }));
}

function setStatus(html, isError = false) {
  const el = $("#status");
  el.hidden = !html; el.innerHTML = html || ""; el.classList.toggle("error", isError);
}

async function search(q) {
  q = q.trim();
  if (!q) return;
  $("#q").value = q;
  $("#q").blur(); // close the phone keyboard so the video is visible
  const length = document.querySelector("input[name=length]:checked").value;
  history.replaceState(null, "", `?q=${encodeURIComponent(q)}&length=${length}`);

  $("#home").hidden = true; $("#watch").hidden = true;
  inWatch(true);
  const isQ = window.VisualEngine.looksLikeQuestion(q);
  setStatus(`<div class="spinner"></div>${isQ
    ? "Working out the concept behind your question and finding visual explanations…"
    : `Finding the best visual explanation of <strong>${esc(q)}</strong>…`}`);

  try {
    const t0 = performance.now();
    const res = await window.VisualEngine.find(q, length);
    if (!res.groups.length) throw new Error("No videos found — try rephrasing your doubt.");
    state = { query: q, groups: res.groups, concept: res.concept, subject: res.subject, g: 0, results: res.groups[0].results, index: 0 };
    $("#timing").textContent = `· found in ${((performance.now() - t0) / 1000).toFixed(1)}s`;
    store.set("recent", [q, ...store.get("recent", []).filter((r) => r.toLowerCase() !== q.toLowerCase())].slice(0, 10));
    setStatus("");
    showWatch();
  } catch (e) {
    setStatus(esc(e.message), true);
  }
}

function showWatch() {
  $("#home").hidden = true; $("#watch").hidden = false; setStatus("");
  inWatch(true);
  renderConcept();
  renderTabs();
  play(state.index);
}

// Banner explaining which concept the pasted question is really about.
function renderConcept() {
  const c = state.concept;
  const box = $("#conceptBox");
  box.hidden = !c;
  if (c) box.innerHTML = `<div class="k">${esc(c.subject || "")} · concept behind this question</div><div class="n">${esc(c.name)}</div><div class="h">${esc(c.hint)}</div>`;
}

function renderTabs() {
  const groups = state.groups || [];
  $("#tabs").hidden = groups.length < 2;
  $("#tabs").replaceChildren(...groups.map((g, i) => {
    const b = document.createElement("button");
    b.type = "button";
    b.className = "tab" + (i === state.g ? " active" : "");
    b.innerHTML = `${g.key === "solution" ? "✏️" : "🎬"} ${esc(g.label)}`;
    b.onclick = () => { state.g = i; state.results = g.results; state.index = 0; renderTabs(); play(0); };
    return b;
  }));
  const g = groups[state.g];
  $("#listTitle").textContent = g ? (g.key === "solution" ? "Solutions to this question" : "More visual explanations") : "More visual explanations";
}

function play(i) {
  state.index = i;
  const v = state.results[i];
  if (!v) return;
  if (window.PlayBook) {
    // PlayBook plays it in its own player; here a picture of it, tap to play it again.
    $("#player").innerHTML = `<button type="button" class="pb-card" id="pbAgain">
      <img src="${esc(v.thumb)}" alt=""><span class="pb-play">▶ Play</span></button>`;
    $("#pbAgain").onclick = () => sendToPlayBook(v);
    sendToPlayBook(v);
  } else {
    $("#player").innerHTML = `<iframe src="https://www.youtube-nocookie.com/embed/${encodeURIComponent(v.id)}?autoplay=1&rel=0&modestbranding=1"
      title="${esc(v.title)}" allow="autoplay; encrypted-media; picture-in-picture; fullscreen" allowfullscreen></iframe>`;
  }
  $("#vTitle").textContent = v.title;
  $("#vMeta").textContent = [v.channel, fmtTime(v.seconds), fmtViews(v.views)].filter(Boolean).join(" · ");
  $("#vBadges").replaceChildren(...(v.reasons || []).map((r) => {
    const s = document.createElement("span"); s.className = "badge"; s.textContent = r; return s;
  }));
  $("#yt").href = `https://www.youtube.com/watch?v=${encodeURIComponent(v.id)}`;
  $("#next").disabled = state.results.length < 2;
  updateSaveBtn();
  renderList();
  window.scrollTo({ top: 0, behavior: "smooth" });
}

function sendToPlayBook(v) {
  try { window.PlayBook.play(v.id, v.title || "", v.channel || "", v.thumb || "", v.seconds || 0, v.views || 0); } catch {}
}

// PlayBook's Back button: from a result back to the start page.
function pbBack() {
  if ($("#home").hidden) {
    $("#watch").hidden = true; setStatus(""); $("#home").hidden = false;
    $("#q").value = ""; history.replaceState(null, "", "/index.html");
    renderHome(); window.scrollTo({ top: 0 });
    inWatch(false);
    return true;
  }
  return false;
}
function inWatch(on) { try { window.PlayBook && window.PlayBook.inWatch(on); } catch {} }

function renderList() {
  $("#list").replaceChildren(...state.results.map((v, i) => {
    const li = document.createElement("li");
    if (i === state.index) li.className = "active";
    li.innerHTML = `<div class="thumb"><img loading="lazy" src="${esc(v.thumb)}" alt=""><span>${fmtTime(v.seconds)}</span></div>
      <div><div class="t">${esc(v.title)}</div><div class="c">${esc(v.channel)}</div></div>`;
    li.onclick = () => play(i);
    return li;
  }));
}

function updateSaveBtn() {
  const v = state.results[state.index];
  const saved = store.get("saved", []).some((s) => s.id === v.id);
  $("#save").textContent = saved ? "★ Saved" : "☆ Save";
}

$("#save").onclick = () => {
  const v = state.results[state.index];
  let saved = store.get("saved", []);
  saved = saved.some((s) => s.id === v.id) ? saved.filter((s) => s.id !== v.id) : [{ ...v, topic: state.query }, ...saved].slice(0, 50);
  store.set("saved", saved);
  updateSaveBtn();
};
$("#next").onclick = () => play((state.index + 1) % state.results.length);
$("#search").onsubmit = (e) => { e.preventDefault(); search($("#q").value); };
document.querySelectorAll("input[name=length]").forEach((r) => r.onchange = () => { if (state.query) search(state.query); });
document.addEventListener("keydown", (e) => {
  if (e.key === "/" && document.activeElement !== $("#q")) { e.preventDefault(); $("#q").focus(); $("#q").select(); }
});

// Deep link: /?q=gravitation&length=short
const params = new URLSearchParams(location.search);
renderHome();
if (params.get("length")) {
  const r = document.querySelector(`input[name=length][value="${CSS.escape(params.get("length"))}"]`);
  if (r) r.checked = true;
}
if (params.get("q")) search(params.get("q"));
