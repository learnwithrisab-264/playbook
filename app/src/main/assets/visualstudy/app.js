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

// ---- Exams, subjects and topics (in study order), with what you have done ----
let currentExam = store.get("exam", "CAT");
function subjectOf(exam) { return store.get("subj:" + exam, window.EXAMS?.[exam]?.subjects?.[0]?.id); }
function doneKey(exam, subj) { return `done:${exam}:${subj}`; }

function renderExams() {
  if (!window.EXAMS) return;
  $("#exams").replaceChildren(...window.EXAM_ORDER.map((id) => {
    const b = document.createElement("button");
    b.type = "button"; b.role = "tab";
    b.className = "exam" + (id === currentExam ? " active" : "");
    b.textContent = window.EXAMS[id].name;
    b.onclick = () => { currentExam = id; store.set("exam", id); renderExams(); };
    return b;
  }));
  renderSubjects();
}

function renderSubjects() {
  const exam = window.EXAMS[currentExam];
  const sid = subjectOf(currentExam);
  const tabs = [...exam.subjects.map((s) => [s.id, s.name]), ["__visual", "🎬 Visual"], ["__guide", "📌 Exam guide"]];
  $("#subjects").replaceChildren(...tabs.map(([id, name]) => {
    const b = document.createElement("button");
    b.type = "button"; b.role = "tab";
    b.className = "subject" + (id === sid ? " active" : "");
    b.textContent = name;
    b.onclick = () => { store.set("subj:" + currentExam, id); renderSubjects(); };
    return b;
  }));
  renderTopics();
}

// Exam guide: what every aspirant of this exam should watch, beyond the syllabus.
const GUIDE = [
  ["Exam pattern & syllabus", "exam pattern and syllabus explained"],
  ["Preparation strategy", "preparation strategy from zero"],
  ["Previous year papers", "previous year paper analysis solutions"],
  ["Toppers' approach", "topper strategy interview"],
  ["Mock tests & analysis", "how to analyse mock tests"],
  ["Time management", "time management strategy in exam"],
  ["Last month revision", "last month revision plan"],
];

function renderSpecial(exam, sid) {
  const out = [];
  const head = document.createElement("div"); head.className = "area";
  if (sid === "__guide") {
    $("#progress").innerHTML = `<span>${esc(exam.name)} · Exam guide</span>`;
    head.textContent = "Beyond the syllabus"; out.push(head);
    GUIDE.forEach(([title, q], i) => {
      const row = document.createElement("div"); row.className = "topic";
      row.innerHTML = `<span class="num">${i + 1}</span><span class="txt"><span class="tt">${esc(title)}</span></span>`;
      row.onclick = () => search(`${exam.name} ${q}`, { searchAs: `${exam.name} ${q}` });
      out.push(row);
    });
  } else {
    $("#progress").innerHTML = `<span>${esc(exam.name)} · Visual explanations</span><span>animated, every topic</span>`;
    exam.subjects.forEach((s) => {
      const h = document.createElement("div"); h.className = "area"; h.textContent = s.name; out.push(h);
      s.topics.forEach((t, i) => {
        const row = document.createElement("div"); row.className = "topic";
        row.innerHTML = `<span class="num">🎬</span><span class="txt"><span class="tt">${esc(t.t)}</span></span>`;
        row.onclick = () => search(t.t, { visual: true });
        out.push(row);
      });
    });
  }
  $("#topics").replaceChildren(...out);
}

function renderTopics() {
  const exam = window.EXAMS[currentExam];
  const sid = subjectOf(currentExam);
  if (sid === "__visual" || sid === "__guide") { renderSpecial(exam, sid); return; }
  const subj = exam.subjects.find((s) => s.id === subjectOf(currentExam)) || exam.subjects[0];
  const done = new Set(store.get(doneKey(currentExam, subj.id), []));
  const n = subj.topics.length, d = subj.topics.filter((t) => done.has(t.t)).length;
  $("#progress").innerHTML = `<span>${esc(exam.name)} · ${esc(subj.name)}</span><span>${d}/${n} done</span>
    <div class="bar"><i style="width:${n ? Math.round(d * 100 / n) : 0}%"></i></div>`;
  const out = [];
  let area = null, i = 0;
  for (const t of subj.topics) {
    i++;
    if (t.a !== area) {
      area = t.a;
      const h = document.createElement("div"); h.className = "area"; h.textContent = area; out.push(h);
    }
    const row = document.createElement("div");
    row.className = "topic" + (done.has(t.t) ? " done" : "");
    row.innerHTML = `<span class="num">${i}</span>
      <span class="txt"><span class="tt">${esc(t.t)}</span>${t.s ? `<span class="ts">${esc(t.s)}</span>` : ""}</span>
      ${t.w ? `<span class="wk">Wk ${esc(t.w)}</span>` : ""}
      <button type="button" class="tick" aria-label="Mark ${esc(t.t)} as done">${done.has(t.t) ? "✓" : ""}</button>`;
    row.onclick = (e) => {
      if (e.target.closest(".tick")) {
        const set = new Set(store.get(doneKey(currentExam, subj.id), []));
        set.has(t.t) ? set.delete(t.t) : set.add(t.t);
        store.set(doneKey(currentExam, subj.id), [...set]);
        renderTopics();
        return;
      }
      const exam = window.EXAMS[currentExam];
      // CAT: the lessons for this topic from your planner's playlists, then a search.
      const curated = (t.v || []).map(([id, title, channel, seconds]) => ({
        id, title, channel, seconds, views: 0, thumb: `https://i.ytimg.com/vi/${id}/mqdefault.jpg`, reasons: ["From your planner"],
      }));
      search(t.t, { curated, searchAs: curated.length ? `${t.t} ${exam.name}` : undefined });
    };
    out.push(row);
  }
  $("#topics").replaceChildren(...out);
}

function renderHome() {
  renderExams();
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

async function search(q, opts = {}) {
  q = q.trim();
  if (!q) return;
  $("#q").value = q;
  $("#q").blur(); // close the phone keyboard so the video is visible
  const length = "medium";
  history.replaceState(null, "", `?q=${encodeURIComponent(q)}&length=${length}`);

  $("#home").hidden = true; $("#watch").hidden = true;
  inWatch(true);
  const isQ = window.VisualEngine.looksLikeQuestion(q);
  setStatus(`<div class="spinner"></div>${isQ
    ? "Working out the concept behind your question and finding visual explanations…"
    : `Finding the best visual explanation of <strong>${esc(q)}</strong>…`}`);

  try {
    const t0 = performance.now();
    // The exam you study: CAT, NEET, GATE and UPSC search their own way; JEE keeps the visual search.
    // Visual explanations (any exam) use the animated search; JEE keeps it too.
    const exam = (opts.visual || currentExam === "JEE") ? null : window.EXAMS?.[currentExam];
    const res = await window.VisualEngine.find(opts.searchAs || q, length, exam)
      .catch((e) => { if (opts.curated?.length) return { groups: [] }; throw e; });
    if (opts.curated?.length) {
      // Lessons from your planner's playlists come first; the search is the second tab.
      if (res.groups[0]) res.groups[0].label = `More ${window.EXAMS?.[currentExam]?.name || ""} explanations`.replace("  ", " ");
      res.groups.unshift({ key: "curated", label: "Planner playlists", results: opts.curated });
    }
    if (!res.groups.length) throw new Error("No videos found — try rephrasing your doubt.");
    if (window.Learn) res.groups.forEach((g) => { g.results = window.Learn.personalise(g.results); });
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
  renderLearn();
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

// "What you need first" and "Try it yourself" for this concept.
function renderLearn() {
  const box = $("#learnBox");
  if (!window.Learn) { box.hidden = true; return; }
  const topic = state.query, concept = state.concept;
  const needs = window.Learn.prereqsFor(topic, concept);
  const sim = window.Learn.simFor(topic, concept);
  box.hidden = !needs.length && !sim;
  box.replaceChildren();
  if (needs.length) {
    const row = document.createElement("div");
    row.className = "needs";
    row.innerHTML = `<span class="k">What you need first</span>`;
    needs.forEach((n) => row.appendChild(chip(n + " →", () => search(n))));
    box.appendChild(row);
  }
  if (sim) {
    const b = document.createElement("button");
    b.type = "button"; b.className = "sim-card";
    b.innerHTML = `<span class="ico">🧪</span><span><strong>Try it yourself</strong><br><span class="s">${esc(sim.title)} · interactive simulation</span></span><span class="go">Open</span>`;
    b.onclick = () => openSim(sim);
    box.appendChild(b);
  }
}

function openSim(sim) {
  $("#simTitle").textContent = sim.title;
  $("#simFrame").src = sim.url;
  $("#simLayer").hidden = false;
  try { window.PlayBook?.simOpen(true); } catch {}
}
function closeSim() {
  if ($("#simLayer").hidden) return false;
  $("#simLayer").hidden = true;
  $("#simFrame").src = "about:blank";
  try { window.PlayBook?.simOpen(false); } catch {}
  return true;
}
$("#simClose").onclick = closeSim;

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
  $("#listTitle").textContent = !g ? "More explanations"
    : g.key === "solution" ? "Solutions to this question"
    : g.key === "curated" ? "Lessons from your planner"
    : "More explanations";
}

// fromTap: you chose this video (list, Play, Show another). Inside PlayBook a video never opens
// by itself: results show first, and the video opens only when you tap.
function play(i, fromTap = false) {
  state.index = i;
  const v = state.results[i];
  if (!v) return;
  if (window.PlayBook) {
    // PlayBook plays it in its own player; here a picture of it, tap to play it again.
    $("#player").innerHTML = `<button type="button" class="pb-card" id="pbAgain">
      <img src="${esc(v.thumb)}" alt=""><span class="pb-play">▶ Play</span></button>`;
    $("#pbAgain").onclick = () => sendToPlayBook(v);
    if (fromTap) sendToPlayBook(v);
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
  $("#chapters").hidden = true;
  const topic = state.concept?.name || state.query || "";
  try { window.PlayBook.play(v.id, v.title || "", v.channel || "", v.thumb || "", v.seconds || 0, v.views || 0, topic); } catch {}
}

// Called by PlayBook once the video's chapters are known. `jumped` is the chapter it started at (or -1).
function pbChapters(id, list, jumped) {
  const v = state.results?.[state.index];
  if (!v || v.id !== id || !list.length) return;
  const box = $("#chapters");
  box.hidden = false;
  box.replaceChildren();
  const head = document.createElement("div");
  head.className = "k";
  head.textContent = jumped >= 0 ? `Started at the part about your topic: “${list[jumped].title}”` : "Chapters";
  box.appendChild(head);
  list.forEach((c, i) => {
    const b = document.createElement("button");
    b.type = "button";
    b.className = "chapter" + (i === jumped ? " active" : "");
    b.innerHTML = `<span class="t">${fmtTime(c.t) || "0:00"}</span> ${esc(c.title)}`;
    b.onclick = () => { try { window.PlayBook.seek(id, c.t * 1000); } catch {} };
    box.appendChild(b);
  });
}

// Called by PlayBook when you have watched most of a video: its channel counts as one you finish.
function pbFinished(channel) { window.Learn?.finished(channel); }

// PlayBook's Back button: from a result back to the start page.
function pbBack() {
  if (closeSim()) return true;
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

// ---- Photo of a question (inside PlayBook) ----
// The text read from the photo: keep the question, drop headers, answer options and stray labels.
function cleanOcr(text) {
  const lines = String(text || "").split(/\n+/).map((l) => l.trim()).filter(Boolean);
  const out = [];
  for (const l of lines) {
    if (/^\(?[A-Da-d1-4][.)]\s*/.test(l) && out.length) break;           // first answer option: stop
    if (/^(question|q\.?\s*\d*|solution|answer)\s*[:.]?$/i.test(l)) continue; // "Question" header
    if (l.length <= 2) continue;                                            // stray labels from the figure
    out.push(l);
  }
  return out.join(" ")
    .replace(/\*/g, "x")          // the reader often sees an italic x as "*"
    .replace(/\s+/g, " ").replace(/\s+([,.?])/g, "$1").trim().slice(0, 400);
}
function pbPhotoText(text) {
  const q = cleanOcr(text);
  if (!q) { setStatus("No question text found in that photo. Try a sharper, closer photo.", true); return; }
  $("#q").value = q;
  search(q);
}
function pbPhotoStatus(msg, isError) {
  $("#home").hidden = true; $("#watch").hidden = true; inWatch(true);
  setStatus(isError ? esc(msg) : `<div class="spinner"></div>${esc(msg)}`, isError);
}
if (window.PlayBook) {
  $("#photo").hidden = false;
  $("#photo").onclick = () => { try { window.PlayBook.photo(); } catch {} };
}

function renderList() {
  $("#list").replaceChildren(...state.results.map((v, i) => {
    const li = document.createElement("li");
    if (i === state.index) li.className = "active";
    li.innerHTML = `<div class="thumb"><img loading="lazy" src="${esc(v.thumb)}" alt=""><span>${fmtTime(v.seconds)}</span></div>
      <div><div class="t">${esc(v.title)}</div><div class="c">${esc(v.channel)}</div></div>`;
    li.onclick = () => play(i, true);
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
$("#next").onclick = () => {
  window.Learn?.skipped(state.results[state.index]?.channel);
  play((state.index + 1) % state.results.length, true);
};
$("#search").onsubmit = (e) => { e.preventDefault(); search($("#q").value); };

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
