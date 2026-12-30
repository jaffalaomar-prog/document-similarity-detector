"use strict";

const $ = id => document.getElementById(id);
const darkMode = matchMedia("(prefers-color-scheme: dark)");
// One hue. The stronger the color, the more similar the pair
const RAMPS = {
  light: ["#eceef6", "#c3cdf6", "#94a6f0", "#6580e6", "#3f5bd8", "#2743c9", "#162a8c"],
  dark: ["#2a2d36", "#323b66", "#3b4b96", "#4a60c6", "#6f86ec", "#9db0ff", "#d3dcff"],
};
const MAX_ROWS = 500;

let uploads = null;   // the chosen files as [name, text], or null while showing the samples
let analysis = null;
let selected = null;  // the open pair, as [a, b]
let passing = [];     // pairs that pass the threshold, highest first
let step = -1;        // the shared passage in focus, counted in the first document
let scrolling = null; // the paper the reader is scrolling
let loadNumber = 0;
let listNumber = 0;
let compareNumber = 0;

// ---- Server ---------------------------------------------------------------

async function api(path, options) {
  let response;
  try {
    response = await fetch("/api/" + path, options);
  } catch {
    throw new Error(window.demo ? "The demo could not load. Refresh the page to try again."
      : "The app is not responding. Check that it is still running in your terminal.");
  }
  const data = await response.json();
  if (!response.ok) throw new Error(data.error);
  return data;
}

function showError(message) {
  $("error").textContent = message || "";
  $("error").hidden = !message;
}

async function run(task) {
  try {
    await task();
  } catch (e) {
    showError(e.message);
  }
}

// ---- Loading documents ----------------------------------------------------

async function analyze(files) {
  const request = ++loadNumber;
  const k = $("k").value;
  $("status").textContent = "Comparing documents…";
  let result;
  try {
    if (files) {
      const form = new URLSearchParams({ k });
      for (const [name, text] of files) {
        form.append("name", name);
        form.append("text", text);
      }
      result = await api("analyze", { method: "POST", body: form });
    } else {
      result = await api("samples?k=" + k);
    }
  } catch (e) {
    if (request !== loadNumber) return;
    if (analysis) showStatus();
    else $("status").textContent = "Nothing to show yet.";
    throw e;
  }
  if (request !== loadNumber) return;

  const sameFiles = analysis && files === uploads;
  if (!sameFiles) {
    selected = null;
    $("find").value = "";
  }
  uploads = files;
  analysis = result;
  showStatus();
  $("samples").hidden = !uploads;
  $("results").hidden = false;
  drawMap();
  await drawList();
  // For the samples, open on a reworded copy: it shows more than an exact one
  const top = (!uploads && analysis.pairs.find(p => p.score < 1)) || analysis.pairs[0];
  await select(...(sameFiles && selected ? selected : [top.a, top.b]));
}

function showStatus() {
  const count = analysis.documents.length;
  const empty = analysis.documents.filter(d => d.phrases === 0).map(d => title(d));
  $("status").textContent = (uploads ? `Comparing your ${count} documents.`
    : window.demo ? `Online demo with ${count} sample documents. The full app also compares your own .txt files.`
    : `Showing ${count} sample documents. Drop your own .txt files anywhere to compare them.`)
    + (empty.length ? ` Too short to compare: ${empty.join(", ")}.` : "");
}

async function addFiles(fileList) {
  showError();
  const files = [...fileList].filter(f => f.name.toLowerCase().endsWith(".txt"));
  if (files.length < 2) throw new Error("Add at least two .txt files to compare.");
  files.sort((a, b) => a.name.localeCompare(b.name, undefined, { numeric: true }));
  await analyze(await Promise.all(files.map(async f => [f.name, await f.text()])));
}

// ---- Names and colors -----------------------------------------------------

const title = doc => doc.name.replace(/\.txt$/i, "");
const percent = score => (score < 1 ? Math.min(99, Math.round(score * 100)) : 100) + "%";
const textOn = score => (darkMode.matches ? score < .6 : score >= .5) ? "#fff" : "#15171c";
const pairOf = target => target.dataset?.pair?.split("-").map(Number);

function color(score) {
  const ramp = RAMPS[darkMode.matches ? "dark" : "light"];
  const x = Math.min(score, 1) * (ramp.length - 1);
  const i = Math.min(Math.floor(x), ramp.length - 2);
  const channel = n => {
    const from = parseInt(ramp[i].slice(n, n + 2), 16);
    const to = parseInt(ramp[i + 1].slice(n, n + 2), 16);
    return Math.round(from + (to - from) * (x - i));
  };
  return `rgb(${channel(1)} ${channel(3)} ${channel(5)})`;
}

function svg(tag, attributes) {
  const element = document.createElementNS("http://www.w3.org/2000/svg", tag);
  for (const [name, value] of Object.entries(attributes)) element.setAttribute(name, value);
  return element;
}

// ---- Overview: grid or links ----------------------------------------------

const showingLinks = () => $("view-links").checked;

function drawMap() {
  const links = showingLinks();
  $("map-scroll").hidden = links;
  $("links").hidden = !links;
  $("map-hint").textContent = links
    ? "A line joins two documents that pass the threshold. Thicker means more similar. Select one to read the pair."
    : "Each square compares two documents. Select one to read the pair.";
  const ramp = RAMPS[darkMode.matches ? "dark" : "light"];
  $("ramp").style.background = `linear-gradient(90deg, ${ramp.join(",")})`;
  if (links) drawLinks();
  else drawGrid();
}

function drawGrid() {
  const docs = analysis.documents;
  const room = $("map-scroll").clientWidth - 150;
  const cell = Math.max(9, Math.min(42, Math.floor(room / docs.length) - 3));
  const map = $("map");
  map.replaceChildren();
  map.classList.toggle("small", cell < 16);
  map.style.gridTemplate = `repeat(${docs.length}, ${cell}px) / repeat(${docs.length - 1}, ${cell}px) max-content`;

  docs.forEach((doc, i) => {
    const name = document.createElement("span");
    name.className = "name";
    name.textContent = cell >= 14 ? title(doc) : "";
    name.dataset.doc = i;
    name.style.gridArea = `${i + 1} / ${i + 1} / auto / -1`;
    map.append(name);
  });
  for (const { a, b, score } of analysis.pairs) {
    const square = document.createElement("button");
    square.tabIndex = -1; // the ranked list gives keyboard users the same pairs
    square.dataset.pair = a + "-" + b;
    square.dataset.score = score;
    square.setAttribute("aria-label", `${title(docs[a])} and ${title(docs[b])}, ${percent(score)}`);
    square.style.gridArea = `${b + 1} / ${a + 1}`;
    square.style.background = color(score);
    square.style.color = textOn(score);
    map.append(square);
  }
  labelSquares();
}

/** Writes the score inside squares that pass the threshold, when they are big enough. */
function labelSquares() {
  for (const square of $("map").querySelectorAll("button")) {
    const show = square.offsetWidth >= 26 && square.dataset.score * 100 >= $("min").value;
    square.textContent = show ? parseInt(percent(+square.dataset.score)) : "";
  }
}

function drawLinks() {
  const docs = analysis.documents;
  const width = $("links").clientWidth;
  const named = docs.length <= 40;
  const margin = named ? Math.min(165, width * .27) : 16;
  const radius = Math.max(60, Math.min(width / 2 - margin, 230));
  const height = 2 * radius + (named ? 60 : 32);
  const point = (i, r) => {
    const angle = 2 * Math.PI * i / docs.length - Math.PI / 2;
    return [width / 2 + r * Math.cos(angle), height / 2 + r * Math.sin(angle)];
  };
  const picture = svg("svg", { viewBox: `0 0 ${width} ${height}`, height });

  // Weakest first, so the strongest lines end up on top
  for (const { a, b, score } of passing.slice(0, MAX_ROWS).reverse()) {
    if (score === 0) continue;
    const line = svg("path", {
      d: `M${point(a, radius)} Q${width / 2},${height / 2} ${point(b, radius)}`,
      stroke: color(score), "stroke-width": 1.5 + score * 11,
    });
    line.dataset.pair = a + "-" + b;
    line.dataset.score = score;
    picture.append(line);
  }
  const longest = Math.max(6, Math.floor((margin - 16) / 7));
  docs.forEach((doc, i) => {
    const [x, y] = point(i, radius);
    picture.append(svg("circle", { cx: x, cy: y, r: named ? 6 : 3 }));
    if (!named) return;
    const [tx, ty] = point(i, radius + 15);
    const side = Math.abs(tx - width / 2) < 8 ? "middle" : tx > width / 2 ? "start" : "end";
    const name = svg("text", { x: tx, y: ty, "text-anchor": side, "dominant-baseline": "middle" });
    const full = title(doc);
    name.textContent = full.length > longest ? full.slice(0, longest - 1) + "…" : full;
    name.dataset.doc = i;
    picture.append(name);
  });
  $("links").replaceChildren(picture);
}

function markNames(pair) {
  for (const name of document.querySelectorAll("#map .name, #links text")) {
    name.classList.toggle("on", !!pair && pair.includes(+name.dataset.doc));
  }
}

function placeTip(e, text) {
  $("tip").textContent = text;
  $("tip").style.left = Math.min(e.clientX + 14, innerWidth - $("tip").offsetWidth - 8) + "px";
  $("tip").style.top = Math.min(e.clientY + 18, innerHeight - $("tip").offsetHeight - 8) + "px";
}

for (const id of ["map", "links"]) {
  $(id).addEventListener("click", e => {
    const pair = pairOf(e.target);
    if (pair) run(() => select(...pair));
  });
  $(id).addEventListener("mousemove", e => {
    const pair = pairOf(e.target);
    $("tip").hidden = !pair;
    markNames(pair || selected);
    if (!pair) return;
    const [a, b] = pair.map(i => title(analysis.documents[i]));
    placeTip(e, `${a} and ${b}: ${percent(+e.target.dataset.score)} similar`);
  });
  $(id).addEventListener("mouseleave", () => {
    $("tip").hidden = true;
    markNames(selected);
  });
}

// ---- Ranked list ----------------------------------------------------------

async function drawList() {
  const request = ++listNumber;
  const min = $("min").value;
  $("min-value").textContent = min + "%";
  $("min").style.setProperty("--at", min + "%");
  labelSquares();
  const pairs = await api(`pairs?id=${analysis.id}&min=${min / 100}`);
  if (request !== listNumber) return;
  passing = pairs;
  if (showingLinks()) drawLinks();
  showRows();
}

/** The pairs that pass the threshold and the search box. */
function visiblePairs() {
  const wanted = $("find").value.trim().toLowerCase();
  if (!wanted) return passing;
  const matches = analysis.documents.map(d => title(d).toLowerCase().includes(wanted));
  return passing.filter(p => matches[p.a] || matches[p.b]);
}

/** A document name that moves to the next line whole instead of splitting at a hyphen. */
function wholeName(i) {
  const name = document.createElement("span");
  name.textContent = title(analysis.documents[i]);
  return name;
}

function showRows() {
  const pairs = visiblePairs();
  const total = analysis.pairs.length;
  $("count").textContent = pairs.length > MAX_ROWS ? `First ${MAX_ROWS} of ${pairs.length} pairs`
    : pairs.length ? `${pairs.length} of ${total} pairs`
    : passing.length ? "No listed pair has a document with that name."
    : `None of the ${total} pairs score that high. Lower the slider to see more.`;
  $("export").disabled = !pairs.length;
  $("list").replaceChildren(...pairs.slice(0, MAX_ROWS).map(({ a, b, score, label }) => {
    const button = document.createElement("button");
    button.dataset.pair = a + "-" + b;
    const value = document.createElement("b");
    value.textContent = percent(score);
    value.style.background = color(score);
    value.style.color = textOn(score);
    const names = document.createElement("span");
    names.className = "pair";
    names.append(wholeName(a), " and ", wholeName(b));
    const level = document.createElement("small");
    level.textContent = label;
    button.append(value, names, level);
    button.addEventListener("click", () => run(() => select(a, b)));
    const item = document.createElement("li");
    item.append(button);
    return item;
  }));
  markSelected();
}

function markSelected() {
  const key = selected && selected.join("-");
  for (const b of $("list").querySelectorAll("button")) b.setAttribute("aria-pressed", b.dataset.pair === key);
  for (const b of $("map").querySelectorAll("button")) b.classList.toggle("selected", b.dataset.pair === key);
  $("links").querySelector(".halo")?.remove();
  const line = key && $("links").querySelector(`path[data-pair="${key}"]`);
  if (line) {
    const halo = svg("path", { d: line.getAttribute("d"), class: "halo", "stroke-width": +line.getAttribute("stroke-width") + 9 });
    line.parentNode.insertBefore(halo, line);
  }
  markNames(selected);
}

function exportCsv() {
  // A leading quote stops spreadsheets from running a file name as a formula
  const cell = text => `"${(/^[=+\-@\t\r]/.test(text) ? "'" + text : text).replaceAll('"', '""')}"`;
  const rows = visiblePairs().map(({ a, b, score, label }) =>
    [cell(analysis.documents[a].name), cell(analysis.documents[b].name), (score * 100).toFixed(1), cell(label)].join(","));
  const csv = "﻿" + ["First document,Second document,Similarity (%),Level", ...rows].join("\r\n");
  const link = document.createElement("a");
  link.href = URL.createObjectURL(new Blob([csv], { type: "text/csv" }));
  link.download = "similar-pairs.csv";
  link.click();
  setTimeout(() => URL.revokeObjectURL(link.href), 1000);
}

// ---- Side by side ---------------------------------------------------------

async function select(a, b) {
  const request = ++compareNumber;
  const result = await api(`compare?id=${analysis.id}&a=${a}&b=${b}`);
  if (request !== compareNumber) return;
  showError();
  selected = [a, b];
  markSelected();

  showPrints(result, selected);
  $("compare-title").textContent = `${title(result.a)} and ${title(result.b)}`;
  $("compare-summary").textContent = result.shared
    ? "Select a highlighted passage to find it in the other document."
    : "They have no phrases in common.";
  scrolling = null;
  for (const [side, doc] of [["a", result.a], ["b", result.b]]) {
    $("name-" + side).textContent = title(doc);
    $("cover-" + side).textContent = doc.phrases
      ? `${percent(result.shared / doc.phrases)} of its phrases match` : "Too short to compare";
    drawPaper($("paper-" + side), doc);
  }
  step = -1;
  $("stepper").hidden = !result.a.passages.length;
  showStep();
  $("compare").hidden = false;
  drawRibbons();
}

function drawPaper(paper, doc) {
  paper.replaceChildren();
  paper.scrollTop = 0;
  paper.setAttribute("aria-label", "Text of " + title(doc));
  let position = 0;
  for (const [start, end, matchStart] of doc.passages) {
    const mark = document.createElement("mark");
    mark.textContent = doc.text.slice(start, end);
    mark.dataset.start = start;
    mark.dataset.end = end;
    mark.dataset.match = matchStart;
    mark.tabIndex = 0;
    mark.setAttribute("role", "button");
    paper.append(doc.text.slice(position, start), mark);
    position = end;
  }
  paper.append(doc.text.slice(position));
}

const papers = [$("paper-a"), $("paper-b")];
const otherPaper = paper => papers[paper === papers[0] ? 1 : 0];
const marksIn = paper => [...paper.querySelectorAll("mark")];

/** The passage in the other document that this one matches. */
const matchOf = (mark, others) =>
  others.find(m => +m.dataset.start <= +mark.dataset.match && +mark.dataset.match < +m.dataset.end);

function scrollToMark(mark) {
  const paper = mark.closest(".paper");
  paper.scrollTo({
    top: mark.offsetTop - paper.clientHeight / 3,
    behavior: matchMedia("(prefers-reduced-motion: reduce)").matches ? "auto" : "smooth",
  });
}

function focusPassage(mark) {
  const target = matchOf(mark, marksIn(otherPaper(mark.closest(".paper"))));
  for (const old of document.querySelectorAll("mark.found")) old.classList.remove("found");
  mark.classList.add("found");
  target?.classList.add("found");
  markPrints(passagesInFocus());
  const first = [mark, target].find(m => m && papers[0].contains(m));
  step = marksIn(papers[0]).indexOf(first);
  showStep();
  drawRibbons();
  return target;
}

function showStep() {
  const total = marksIn(papers[0]).length;
  $("step").textContent = step < 0 ? `${total} ${total === 1 ? "passage" : "passages"}` : `Passage ${step + 1} of ${total}`;
}

function move(by) {
  const marks = marksIn(papers[0]);
  if (!marks.length) return;
  const mark = marks[step < 0 ? (by > 0 ? 0 : marks.length - 1) : (step + by + marks.length) % marks.length];
  scrolling = null;
  const target = focusPassage(mark);
  scrollToMark(mark);
  if (target) scrollToMark(target);
}

/** Joins each visible passage to its match, across the gap between the papers. */
function drawRibbons() {
  const picture = $("ribbons");
  const width = picture.clientWidth, height = picture.clientHeight;
  picture.replaceChildren();
  if (!width || !height) return;
  const others = marksIn(papers[1]);
  const span = mark => {
    const top = mark.offsetTop - mark.closest(".paper").scrollTop;
    return [top, top + mark.offsetHeight];
  };
  const inside = ([top, bottom]) => bottom > 0 && top < height;
  const clamp = y => Math.max(0, Math.min(height, y));
  const ribbons = [];
  for (const mark of marksIn(papers[0])) {
    const left = span(mark);
    const target = matchOf(mark, others);
    if (!target) continue;
    const right = span(target);
    if (!inside(left) || !inside(right)) continue;
    const [l1, l2, r1, r2] = [...left, ...right].map(clamp);
    const mid = width / 2;
    const ribbon = svg("path", {
      d: `M0,${l1 + 1}C${mid},${l1 + 1} ${mid},${r1 + 1} ${width},${r1 + 1}V${r2 - 1}C${mid},${r2 - 1} ${mid},${l2 - 1} 0,${l2 - 1}Z`,
    });
    const found = mark.classList.contains("found");
    ribbon.classList.toggle("found", found);
    if (found) ribbons.push(ribbon);
    else ribbons.unshift(ribbon);
  }
  picture.append(...ribbons);
}

function showCompare() {
  $("compare").scrollIntoView({ behavior: matchMedia("(prefers-reduced-motion: reduce)").matches ? "auto" : "smooth" });
}

let ribbonFrame = 0;
function redrawRibbons() {
  cancelAnimationFrame(ribbonFrame);
  ribbonFrame = requestAnimationFrame(drawRibbons);
}

for (const paper of papers) {
  const open = mark => {
    scrolling = null;
    const target = focusPassage(mark);
    if (target) scrollToMark(target);
  };
  paper.addEventListener("click", e => { if (e.target.matches("mark")) open(e.target); });
  paper.addEventListener("keydown", e => {
    scrolling = paper;
    if (!e.target.matches("mark") || (e.key !== "Enter" && e.key !== " ")) return;
    e.preventDefault();
    open(e.target);
  });
  for (const type of ["wheel", "touchstart", "pointerdown"]) {
    paper.addEventListener(type, () => { scrolling = paper; }, { passive: true });
  }
  paper.addEventListener("scroll", () => {
    if ($("sync").checked && scrolling === paper) {
      const other = otherPaper(paper);
      const share = paper.scrollTop / Math.max(1, paper.scrollHeight - paper.clientHeight);
      other.scrollTop = share * (other.scrollHeight - other.clientHeight);
    }
    redrawRibbons();
  });
}

// ---- Fingerprints ---------------------------------------------------------

const PRINT = { width: 280, height: 320, turns: 12, points: 3000 };

/**
 * One line, winding from the first word at the center to the last word at the edge.
 * The letters in the text bend it, so similar texts get similar prints.
 */
function ridge(text) {
  const share = letter => (text.toLowerCase().split(letter).length - 1) / Math.max(1, text.length);
  const [e, t, a, o, s] = [..."etaos"].map(letter => share(letter) * 40);
  const points = [];
  let length = 0;
  for (let i = 0; i <= PRINT.points; i++) {
    const out = Math.sqrt(i / PRINT.points);
    const angle = 2 * Math.PI * PRINT.turns * out + e;
    const radius = 4 + 132 * out;
    let x = radius * Math.cos(angle) * .8, y = radius * Math.sin(angle) * 1.06;
    x += 9 * Math.sin(y / 40 + t) + 3 * Math.sin(y / 15 + a);
    y += 9 * Math.sin(x / 36 + o) + 2 * Math.sin(x / 13 + s);
    x += PRINT.width / 2;
    y += PRINT.height / 2;
    if (i) length += Math.hypot(x - points[i - 1].x, y - points[i - 1].y);
    points.push({ x, y, at: length });
  }
  // The part of the line between two shares of the text, less a small gap at the end
  return (from, to, gap = 0) => {
    const start = from * length, end = Math.max(start + 1, to * length - gap);
    const part = points.filter(p => p.at >= start && p.at <= end);
    if (part.length < 2) {
      const next = Math.max(1, points.findIndex(p => p.at >= start));
      return line([points[next - 1], points[next]]);
    }
    return line(part);
  };
}

const line = points => "M" + points.map(p => `${p.x.toFixed(1)} ${p.y.toFixed(1)}`).join("L");

function drawPrint(side, doc) {
  const picture = svg("svg", { viewBox: `0 0 ${PRINT.width} ${PRINT.height}`, role: "img" });
  picture.setAttribute("aria-label", `Fingerprint of ${title(doc)}. ${doc.passages.length} shared passages are highlighted.`);
  const size = Math.max(1, doc.text.length);
  const part = ridge(doc.text);
  doc.passages.forEach(([start, end], i) => {
    const match = svg("path", { class: "match", d: part(start / size, end / size) });
    match.dataset.passage = i;
    picture.append(match);
  });
  // The ink breaks where a sentence ends
  let from = 0;
  for (const stop of [...doc.text.matchAll(/[.!?]+\s+|\n+/g)].map(m => m.index + m[0].length).concat(doc.text.length)) {
    if (stop > from) picture.append(svg("path", { class: "ink", d: part(from / size, stop / size, 5) }));
    from = stop;
  }
  const holder = $("print-" + side);
  holder.replaceChildren(picture);
}

function showPrints(result, pair) {
  const label = analysis.pairs.find(p => p.a === pair[0] && p.b === pair[1])?.label;
  const verdict = !result.shared ? " have no phrases in common"
    : label === "Near duplicate" ? " are near duplicates"
    : label === "High" ? " share most of their phrases"
    : label === "Moderate" ? " share many of their phrases"
    : result.score >= .1 ? " overlap in part"
    : " barely overlap";
  const bold = doc => {
    const b = document.createElement("b");
    b.textContent = title(doc);
    return b;
  };
  $("finding").replaceChildren(bold(result.a), " and ", bold(result.b), verdict);
  $("score").textContent = percent(result.score);
  $("shared").textContent = `${result.shared.toLocaleString("en")} shared ${result.shared === 1 ? "phrase" : "phrases"}`;
  for (const [side, doc, i] of [["a", result.a, pair[0]], ["b", result.b, pair[1]]]) {
    $("card-" + side).textContent = title(doc);
    $("size-" + side).textContent = `${analysis.documents[i].words.toLocaleString("en")} words, ${doc.phrases.toLocaleString("en")} different phrases`;
    drawPrint(side, doc);
  }
  $("prints").hidden = false;
}

/** Colors the passages in focus on both prints. */
function markPrints(marks) {
  papers.forEach((paper, i) => {
    const all = marksIn(paper);
    for (const path of $(i ? "print-b" : "print-a").querySelectorAll(".match")) {
      path.classList.toggle("found", marks.includes(all[path.dataset.passage]));
    }
  });
}

const passagesInFocus = () => [...document.querySelectorAll("mark.found")];

["a", "b"].forEach((side, i) => {
  const holder = $("print-" + side);
  const markAt = e => e.target.dataset?.passage && marksIn(papers[i])[e.target.dataset.passage];
  holder.addEventListener("mousemove", e => {
    const mark = markAt(e);
    $("tip").hidden = !mark;
    if (!mark) return markPrints(passagesInFocus());
    markPrints([mark, matchOf(mark, marksIn(papers[1 - i]))]);
    const text = mark.textContent.replace(/\s+/g, " ");
    placeTip(e, `“${text.length > 110 ? text.slice(0, 109).trimEnd() + "…" : text}”`);
  });
  holder.addEventListener("mouseleave", () => {
    $("tip").hidden = true;
    markPrints(passagesInFocus());
  });
  holder.addEventListener("click", e => {
    const mark = markAt(e);
    if (!mark) return;
    scrolling = null;
    const target = focusPassage(mark);
    mark.closest(".paper").scrollTop = mark.offsetTop - mark.closest(".paper").clientHeight / 3;
    if (target) target.closest(".paper").scrollTop = target.offsetTop - target.closest(".paper").clientHeight / 3;
    $("tip").hidden = true;
    showCompare();
  });
});

// ---- Controls -------------------------------------------------------------

$("choose").addEventListener("click", () => $("files").click());
$("files").addEventListener("change", e => {
  const files = [...e.target.files];
  e.target.value = "";
  if (files.length) run(() => addFiles(files));
});
$("samples").addEventListener("click", () => run(() => { showError(); return analyze(null); }));
$("read").addEventListener("click", showCompare);
$("k").addEventListener("change", () => run(() => analyze(uploads)));
$("min").addEventListener("input", () => run(drawList));
$("find").addEventListener("input", () => { if (analysis) showRows(); });
$("export").addEventListener("click", exportCsv);
$("prev").addEventListener("click", () => move(-1));
$("next").addEventListener("click", () => move(1));

function redraw() {
  if (!analysis) return;
  drawMap();
  showRows();
  drawRibbons();
}
for (const id of ["view-grid", "view-links"]) $(id).addEventListener("change", redraw);
darkMode.addEventListener("change", redraw);
document.fonts?.ready.then(redrawRibbons);

let resizeTimer;
addEventListener("resize", () => {
  clearTimeout(resizeTimer);
  resizeTimer = setTimeout(redraw, 150);
});

const hasFiles = e => !window.demo && e.dataTransfer?.types.includes("Files");
addEventListener("dragover", e => {
  if (!hasFiles(e)) return;
  e.preventDefault();
  $("drop").hidden = false;
});
addEventListener("dragleave", e => { if (!e.relatedTarget) $("drop").hidden = true; });
addEventListener("drop", e => {
  if (!hasFiles(e)) return;
  e.preventDefault();
  $("drop").hidden = true;
  const files = [...e.dataTransfer.files];
  run(() => addFiles(files));
});

run(() => analyze(null));
