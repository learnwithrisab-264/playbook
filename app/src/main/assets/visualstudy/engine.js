// Visual search engine — runs in the page (PC browser and the Android app).
// It only needs a `/yt?q=...` endpoint that returns YouTube's search results HTML:
//  - on PC, server.js provides it
//  - in the Android app, the native code intercepts it
(function () {
  // Channels known for animation / visual-first teaching (lowercase).
  const VISUAL_CHANNELS = [
    "3blue1brown", "kurzgesagt", "ted-ed", "veritasium", "fuseschool", "minutephysics",
    "minuteearth", "khan academy", "amoeba sisters", "crash course", "crashcourse",
    "the organic chemistry tutor", "physics girl", "steve mould", "real engineering",
    "sabine hossenfelder", "scishow", "nucleus medical media", "armando hasudungan", "osmosis",
    "it's ok to be smart", "smarter every day", "learn engineering", "jared owen",
    "branch education", "the efficient engineer", "zach star", "mathologer", "numberphile",
    "welch labs", "art of the problem", "domain of science", "science asylum",
    "eugene khutoryansky", "the action lab", "socratica", "professor dave explains",
    "bozeman science", "sabins", "scienceclic", "byju's", "magnet brains", "learnohub",
  ];
  const VISUAL_WORDS = [
    "animation", "animated", "visualiz", "visualis", "visually", "simulation", "3d",
    "explained", "explainer", "intuition", "intuitive", "in pictures", "diagram", "demo",
    "experiment", "how does", "how do", "how it works", "what is", "why",
  ];
  const BAD_WORDS = [
    "live", "one shot", "full chapter", "marathon", "lecture", "class 1", "#shorts",
    "reaction", "podcast", "mcq", "pyq", "revision", "compilation", "asmr", "song", "tiktok",
  ];

  // Words that mark exam-level content. When the student asks at JEE level these become
  // signals, not penalties, and beginner material gets pushed down.
  const LEVEL_RE = /\b(jee|iit|advanced?|mains?|olympiad|neet|jee main)\b/gi;
  const EXAM_WORDS = ["jee", "iit", "advanced", "pyq", "olympiad"];
  const BEGINNER_WORDS = ["intro", "for beginners", "basics", "ap calculus", "class 6", "class 7", "class 8", "class 9", "grade", "gcse", "kids"];
  const EXAM_CHANNELS = [
    "doubtnut", "vedantu", "physics wallah", "unacademy", "mohit tyagi", "nexttoppers", "aakash",
    "allen", "motion", "eduniti", "competishun", "jeevision", "mathongo", "jee wallah", "conceptx",
    "sri chaitanya", "khan academy india", "neha agrawal", "tick, boom",
  ];
  const STOP = new Set("the a an of to in is are be if then find value show that prove let for and or with such its on at by as which what where when from this these those it given equal equals number numbers".split(" "));

  function isJeeLevel(q) { return /\b(jee|iit|advanced|olympiad)\b/i.test(q); }

  // Long text or maths symbols → the student pasted an actual question.
  function looksLikeQuestion(q) {
    const words = q.trim().split(/\s+/).length;
    const symbols = /[=|^√∫∑≤≥<>]|\d\s*[a-z]\b|\bx\s*[\^²]|\(\s*[a-d]\s*\)/i.test(q);
    const starts = /^(if|let|find|prove|show|evaluate|the value|the number|the sum|solve|a |an |two |three |what is the|which|calculate|determine|arrange|identify|predict|how many|how much|compare|write|give|draw|name the|predict|complete)/i.test(q.trim());
    return (words >= 9 && (symbols || starts)) || (words >= 6 && starts) || (words >= 5 && symbols) || words >= 16;
  }

  function parseDuration(text) {
    if (!text) return 0;
    return text.split(":").reduce((acc, p) => acc * 60 + (parseInt(p, 10) || 0), 0);
  }
  function parseViews(text) {
    if (!text) return 0;
    const m = String(text).replace(/,/g, "").match(/([\d.]+)\s*([KMB])?/i);
    if (!m) return 0;
    const mult = { K: 1e3, M: 1e6, B: 1e9 }[(m[2] || "").toUpperCase()] || 1;
    return Math.round(parseFloat(m[1]) * mult);
  }

  // length: "short" (1–6 min), "medium" (3–15 min, default), "deep" (10–40 min)
  function scoreVideo(v, index, query, length) {
    const title = v.title.toLowerCase();
    const channel = v.channel.toLowerCase();
    const jee = isJeeLevel(query);
    let score = 0;
    const reasons = [];

    score += Math.max(0, 30 - index * 2); // trust YouTube's relevance order

    const qWords = query.replace(LEVEL_RE, " ").toLowerCase().split(/\s+/).filter((w) => w.length > 2);
    const hits = qWords.filter((w) => title.includes(w)).length;
    if (qWords.length) score += (hits / qWords.length) * 25;

    if (VISUAL_CHANNELS.some((c) => channel.includes(c))) { score += 30; reasons.push("Visual-first channel"); }
    const vw = VISUAL_WORDS.filter((w) => title.includes(w));
    if (vw.some((w) => /anim|visual|simulat|3d|diagram/.test(w))) { score += 14; reasons.push("Animated / visual"); }
    score += Math.min(vw.length, 3) * 6;
    const bad = jee ? BAD_WORDS.filter((w) => !["pyq", "revision", "class 1", "lecture"].includes(w)) : BAD_WORDS;
    if (bad.some((w) => title.includes(w))) score -= 35;
    if (/\bkids?\b|for children|nursery/.test(`${title} ${channel}`)) score -= 30;
    if (jee) {
      if (EXAM_WORDS.some((w) => title.includes(w))) { score += 14; reasons.push("JEE level"); }
      if (BEGINNER_WORDS.some((w) => title.includes(w))) score -= 15;
    }

    const d = v.seconds;
    const ranges = { short: [60, 360], medium: [180, 900], deep: [600, 2400] };
    const [lo, hi] = ranges[length] || ranges.medium;
    if (d === 0) score -= 10;
    else if (d < 50) score -= 40;
    else if (d >= lo && d <= hi) { score += 20; reasons.push(`${Math.round(d / 60)} min`); }
    else if (d > hi * 2) score -= 25;
    else score -= 5;

    if (v.views > 0) score += Math.min(15, Math.log10(v.views) * 2.2);
    return { ...v, score: Math.round(score), reasons };
  }

  async function searchYouTube(q) {
    let res = await fetch(`/yt?q=${encodeURIComponent(q)}`).catch(() => null);
    if (!res || !res.ok) { // YouTube occasionally hiccups — retry once
      await new Promise((r) => setTimeout(r, 600));
      res = await fetch(`/yt?q=${encodeURIComponent(q)}`);
    }
    if (!res.ok) throw new Error(`Search failed (${res.status}). Check your internet connection.`);
    const html = await res.text();
    const m = html.match(/var ytInitialData\s*=\s*(\{.+?\});\s*<\/script>/s);
    if (!m) throw new Error("Couldn't read YouTube results. Try again in a moment.");
    const out = [];
    (function walk(node) {
      if (!node || typeof node !== "object") return;
      if (node.videoRenderer && node.videoRenderer.videoId) {
        const r = node.videoRenderer;
        out.push({
          id: r.videoId,
          title: (r.title?.runs || []).map((x) => x.text).join(""),
          channel: r.ownerText?.runs?.[0]?.text || "",
          seconds: parseDuration(r.lengthText?.simpleText),
          views: parseViews(r.viewCountText?.simpleText),
          thumb: `https://i.ytimg.com/vi/${r.videoId}/mqdefault.jpg`,
        });
        return;
      }
      for (const k in node) walk(node[k]);
    })(JSON.parse(m[1]));
    return out;
  }

  // Ranks videos that solve a specific question: how closely the title matches the question
  // matters most; visuals are a bonus, exam channels and "solution" wording help.
  function scoreSolution(v, index, question) {
    const title = v.title.toLowerCase();
    const channel = v.channel.toLowerCase();
    const reasons = [];
    let score = Math.max(0, 40 - index * 2);

    const words = keyWords(question);
    const titleTokens = new Set(title.replace(/[^a-z0-9|+\-=^ ]/g, " ").split(/\s+/));
    const hits = words.filter((w) => titleTokens.has(w) || title.includes(w)).length;
    if (words.length) {
      const frac = hits / words.length;
      score += frac * 45;
      if (frac >= 0.5) reasons.push("Matches your question");
    }
    if (/solution|solved|solve|answer|pyq|jee|iit/.test(title)) score += 10;
    if (EXAM_CHANNELS.some((c) => channel.includes(c))) { score += 10; reasons.push("Exam-focused channel"); }
    if (/anim|visual|graph|geometr|3d/.test(title)) { score += 12; reasons.push("Visual"); }
    if (/one shot|marathon|full chapter|live/.test(title)) score -= 20;
    const d = v.seconds;
    if (d === 0) score -= 10;
    else if (d < 40) score -= 25;
    else if (d <= 1200) { score += 10; reasons.push(`${Math.max(1, Math.round(d / 60))} min`); }
    else if (d > 2700) score -= 25;
    return { ...v, score: Math.round(score), reasons };
  }

  function keyWords(q) {
    return q.toLowerCase().replace(LEVEL_RE, " ").replace(/[^a-z0-9|+\-=^ ]/g, " ")
      .split(/\s+/).filter((w) => w.length > 1 && !STOP.has(w)).slice(0, 25);
  }

  // Strips answer options "(A) ... (B) ..." and trims to something YouTube can search well.
  function cleanQuestion(q) {
    return q.replace(/\s*\(?\b[A-D]\)\s.*$/s, "").replace(/\s+/g, " ").trim().slice(0, 160);
  }

  async function findSolutions(question, examQ = "jee") {
    const key = `sol|${examQ}|${question.toLowerCase()}`;
    if (cache.has(key)) return cache.get(key);
    const q = cleanQuestion(question);
    const lists = await Promise.allSettled([searchYouTube(q), searchYouTube(`${q} ${examQ} solution`)]);
    const ok = lists.filter((l) => l.status === "fulfilled");
    if (!ok.length) throw lists[0].reason;
    const seen = new Map();
    for (const l of ok) {
      l.value.forEach((v, i) => {
        const s = scoreSolution(v, i, q);
        const prev = seen.get(v.id);
        if (!prev) seen.set(v.id, s);
        else prev.score = Math.max(prev.score, s.score) + 6;
      });
    }
    const results = [...seen.values()].sort((a, b) => b.score - a.score).slice(0, 10);
    cache.set(key, results);
    return results;
  }

  const cache = new Map();

  // ---- Exam topics (CAT, NEET, GATE, UPSC, and JEE topics from the list) ----
  // Teaching for these exams is mostly explained by teachers, not animations: the search asks for
  // the exam's own explanations and the channels students of that exam trust rank first.
  function scoreExam(v, index, topic, exam, length) {
    const title = v.title.toLowerCase(), channel = v.channel.toLowerCase();
    const reasons = [];
    let score = Math.max(0, 30 - index * 2);
    const words = keyWords(topic);
    const hits = words.filter((w) => title.includes(w)).length;
    if (words.length) score += (hits / words.length) * 30;
    if ((exam.channels || []).some((c) => channel.includes(c))) { score += 30; reasons.push(`Top ${exam.name} channel`); }
    if (title.includes(exam.q.toLowerCase())) { score += 12; reasons.push(`${exam.name} level`); }
    if (/anim|visual|graph|diagram|trick|shortcut|concept/.test(title)) score += 8;
    if (/#shorts|reaction|podcast|vlog|motivation|result|topper interview/.test(title)) score -= 35;
    const d = v.seconds;
    const ranges = { short: [120, 600], medium: [300, 1800], deep: [900, 5400] };
    const [lo, hi] = ranges[length] || ranges.medium;
    if (d === 0) score -= 10; else if (d < 60) score -= 40;
    else if (d >= lo && d <= hi) { score += 16; reasons.push(`${Math.round(d / 60)} min`); }
    else if (d > hi * 2) score -= 15;
    if (v.views > 0) score += Math.min(15, Math.log10(v.views) * 2.2);
    return { ...v, score: Math.round(score), reasons };
  }

  async function findExamTopic(topic, exam, length) {
    const key = `exam|${exam.q}|${topic.toLowerCase()}|${length}`;
    if (cache.has(key)) return cache.get(key);
    const queries = [`${topic} ${exam.q} concept explained`, `${topic} ${exam.q} tricks`];
    const lists = await Promise.allSettled(queries.map(searchYouTube));
    const ok = lists.filter((l) => l.status === "fulfilled");
    if (!ok.length) throw lists[0].reason;
    const seen = new Map();
    for (const l of ok) l.value.forEach((v, i) => {
      const s = scoreExam(v, i, topic, exam, length);
      const prev = seen.get(v.id);
      if (!prev) seen.set(v.id, s); else prev.score = Math.max(prev.score, s.score) + 8;
    });
    const results = [...seen.values()].sort((a, b) => b.score - a.score).slice(0, 12);
    cache.set(key, results);
    return results;
  }

  // Main entry. Returns { mode, concept?, groups: [{ key, label, sub?, results }] }
  // exam: an entry of window.EXAMS, or null for the classic JEE visual search.
  async function find(query, length, exam) {
    if (exam && exam.q !== "JEE") {
      if (!looksLikeQuestion(query)) {
        const results = await findExamTopic(query, exam, length);
        return { mode: "topic", groups: [{ key: "visual", label: `${exam.name} explanations`, results }] };
      }
      // A pasted or photographed question: solutions to it, and the idea behind it.
      const [sol, idea] = await Promise.allSettled([
        findSolutions(query, exam.q),
        findExamTopic(keyWords(query).slice(0, 6).join(" "), exam, length),
      ]);
      if (sol.status === "rejected" && idea.status === "rejected") throw sol.reason;
      return {
        mode: "question", subject: exam.name, concept: null,
        groups: [
          { key: "solution", label: "See it solved", results: sol.value || [] },
          { key: "concept", label: "Learn the method", results: idea.value || [] },
        ].filter((g) => g.results.length),
      };
    }
    if (!looksLikeQuestion(query)) {
      const results = await findVisual(query, length);
      return { mode: "topic", groups: [{ key: "visual", label: "Visual explanations", results }] };
    }
    const detected = window.Concepts?.detectConcept(query) || {};
    const subject = detected.subject || "";
    const concept = detected.name ? detected : null;
    // No rule matched → fall back to the question's key words (plus subject) as the concept search.
    const conceptQuery = concept
      ? `${concept.query} jee`
      : `${subject.toLowerCase()} ${keyWords(query).slice(0, 6).join(" ")} concept explained`;
    const [conceptRes, solutionRes] = await Promise.allSettled([
      findVisual(conceptQuery, length),
      findSolutions(query),
    ]);
    if (conceptRes.status === "rejected" && solutionRes.status === "rejected") throw conceptRes.reason;
    return {
      mode: "question",
      subject,
      concept,
      groups: [
        { key: "concept", label: "See the concept", sub: concept?.name, results: conceptRes.value || [] },
        { key: "solution", label: "See it solved", results: solutionRes.value || [] },
      ].filter((g) => g.results.length),
    };
  }

  async function findVisual(topic, length) {
    const key = `${topic.toLowerCase()}|${length}`;
    if (cache.has(key)) return cache.get(key);

    // Steer the search toward visual explanations; two phrasings in parallel.
    const queries = [`${topic} explained animation`, `${topic} visualized how it works`];
    const lists = await Promise.allSettled(queries.map(searchYouTube));
    const ok = lists.filter((l) => l.status === "fulfilled");
    if (!ok.length) throw lists[0].reason;

    const seen = new Map();
    for (const l of ok) {
      l.value.forEach((v, i) => {
        const s = scoreVideo(v, i, topic, length);
        const prev = seen.get(v.id);
        if (!prev) seen.set(v.id, s);
        else prev.score = Math.max(prev.score, s.score) + 8; // found by both phrasings
      });
    }
    const results = [...seen.values()].sort((a, b) => b.score - a.score).slice(0, 12);
    cache.set(key, results);
    return results;
  }

  window.VisualEngine = { find, looksLikeQuestion };
})();
