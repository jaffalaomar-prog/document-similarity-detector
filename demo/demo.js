"use strict";

// The online demo has no Java server. This file answers the page's requests from
// data.json, which DemoBuilder saved from the real app.
window.demo = true;
{
  const realFetch = window.fetch.bind(window);
  const loaded = realFetch("data.json").then(response => {
    if (!response.ok) throw new Error("data.json is missing");
    return response.json();
  });

  window.fetch = async (url, options) => {
    if (!String(url).startsWith("/api/")) return realFetch(url, options);
    const { pathname, searchParams: query } = new URL(url, location.origin);
    const data = await loaded;
    const answer = {
      "/api/samples": () => data.samples,
      "/api/pairs": () => data.samples.pairs.filter(p => p.score >= +query.get("min")),
      "/api/compare": () => data.compare[query.get("a") + "-" + query.get("b")],
    }[pathname]?.();
    return answer ? Response.json(answer) : Response.json({ error: "The demo cannot do that." }, { status: 404 });
  };

  // Comparing new files and changing the phrase length need the Java app
  document.getElementById("choose").hidden = true;
  document.querySelector("label[for=k]").hidden = true;
  for (const type of ["dragover", "drop"]) addEventListener(type, e => e.preventDefault());

  // On GitHub Pages the address gives the repository: owner.github.io/repository
  const owner = location.hostname.match(/^([\w-]+)\.github\.io$/)?.[1];
  const repository = location.pathname.split("/")[1];
  if (owner && repository) {
    const link = document.createElement("a");
    link.className = "link primary";
    link.href = `https://github.com/${owner}/${repository}`;
    link.textContent = "Get the full app";
    document.querySelector(".actions").append(link);
  }
}
