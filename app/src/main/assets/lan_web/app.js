(() => {
  "use strict";

  const $ = (selector) => document.querySelector(selector);
  const main = $("#main");
  let csrf = "";
  let home = null;

  async function api(path, options = {}) {
    const response = await fetch(path, {
      credentials: "same-origin",
      ...options,
      headers: {
        "Content-Type": "application/json",
        ...(options.headers || {})
      }
    });
    const payload = await response.json();
    if (!response.ok || payload.ok === false) {
      throw new Error(payload.error || `HTTP ${response.status}`);
    }
    return payload.data;
  }

  function esc(value) {
    return String(value ?? "").replace(/[&<>"']/g, (character) => ({
      "&": "&amp;",
      "<": "&lt;",
      ">": "&gt;",
      "\"": "&quot;",
      "'": "&#39;"
    }[character]));
  }

  function image(url) {
    return url
      ? `<img src="${esc(url)}" loading="lazy" referrerpolicy="no-referrer">`
      : '<div class="meta">暂无封面</div>';
  }

  function media(item) {
    return `<button class="media" data-id="${esc(item.id)}">${image(item.coverUrl)}<strong>${esc(item.title)}</strong><span class="meta">${item.episodes ? `${item.episodes}集` : ""}</span></button>`;
  }

  function row(item) {
    return `<button class="row" data-id="${esc(item.id)}">${image(item.coverUrl)}<span class="grow"><strong>${esc(item.title)}</strong><br><span class="meta">${esc(item.synopsis || "")}</span></span></button>`;
  }

  function activate(page) {
    document.querySelectorAll("[data-page]").forEach((element) => {
      element.classList.toggle("active", element.dataset.page === page);
    });
  }

  async function init() {
    try {
      csrf = (await api("/api/v1/session")).csrfToken;
      await showHome();
    } catch (error) {
      main.innerHTML = `<div class="error">${esc(error.message)}<br><small>请在 App 内重新生成配对 URL 后访问</small></div>`;
    }
  }

  async function showHome() {
    activate("home");
    try {
      home = home || await api("/api/v1/home");
      const banners = Array.isArray(home.banners) ? home.banners : [];
      const notices = Array.isArray(home.notices) ? home.notices : [];
      const columns = Array.isArray(home.columns) ? home.columns : [];
      const banner = banners[0];
      const bannerHtml = banner
        ? `<button class="banner" data-id="${esc(banner.actionValue || "")}">${image(banner.imageUrl)}</button>`
        : "";
      const noticeHtml = notices.length ? `<div class="notice">📢 ${esc(notices[0])}</div>` : "";
      const quickHtml = `<div class="quick"><button data-page="search"><b>⌕</b>发现剧集</button><button data-page="home"><b>↻</b>今日更新</button><button data-page="chase"><b>⇩</b>下载管理</button><button data-page="chase"><b>◷</b>观看记录</button></div>`;
      const sectionsHtml = columns.map((column) => {
        const items = Array.isArray(column.items) ? column.items : [];
        const layout = String(column.layout || "");
        const className = layout.includes("grid") || layout === "ranking" ? "grid" : "rail";
        return `<section class="section"><h2>${esc(column.title)}</h2><div class="${className}">${items.map(media).join("")}</div></section>`;
      }).join("");
      main.innerHTML = bannerHtml + noticeHtml + quickHtml + sectionsHtml || '<div class="empty">首页暂无真实内容</div>';
    } catch (error) {
      main.innerHTML = `<div class="error">${esc(error.message)}</div>`;
    }
  }

  async function showSearch() {
    activate("search");
    const hotSearch = Array.isArray(home?.hotSearch) ? home.hotSearch : [];
    const words = hotSearch.length
      ? `<p class="meta">热搜：${hotSearch.map((word) => `<button data-q="${esc(word)}">${esc(word)}</button>`).join(" · ")}</p>`
      : "";
    main.innerHTML = `<div class="searchbar"><input id="q" placeholder="搜索广播剧"><button id="go">搜索</button></div>${words}<div id="results"></div>`;
    $("#go").onclick = () => doSearch($("#q").value);
    $("#q").onkeydown = (event) => event.key === "Enter" && doSearch(event.target.value);
    document.querySelectorAll("[data-q]").forEach((element) => {
      element.onclick = () => doSearch(element.dataset.q);
    });
  }

  async function doSearch(query) {
    if (!query.trim()) return;
    $("#results").innerHTML = '<div class="loading">搜索中…</div>';
    try {
      const result = await api(`/api/v1/search?q=${encodeURIComponent(query)}`);
      const items = Array.isArray(result.items) ? result.items : [];
      $("#results").innerHTML = `<p class="meta">共 ${result.total} 条</p><div class="list">${items.map(row).join("")}</div>`;
    } catch (error) {
      $("#results").innerHTML = `<div class="error">${esc(error.message)}</div>`;
    }
  }

  async function showDetail(id) {
    main.innerHTML = '<div class="loading">加载详情…</div>';
    try {
      const detail = await api(`/api/v1/detail?id=${encodeURIComponent(id)}`);
      const labels = Array.isArray(detail.labels) ? detail.labels : [];
      const series = Array.isArray(detail.series) ? detail.series : [];
      main.innerHTML = `<article class="detail">${image(detail.coverUrl)}<h1>${esc(detail.title)}</h1><p class="meta">${esc(detail.author || "")} · ${detail.episodes}集 · 播放 ${detail.playCount}</p><div class="chips">${labels.map((label) => `<span>${esc(label)}</span>`).join("")}</div><p>${esc(detail.synopsis || "暂无简介")}</p><h2>分集列表</h2><div class="episodes">${series.map((episode, index) => `<button data-episode="${esc(episode.id)}" data-drama="${esc(detail.id)}">${episode.index || index + 1}. ${esc(episode.title)}${episode.playable ? "" : "（不可用）"}</button>`).join("")}</div></article>`;
    } catch (error) {
      main.innerHTML = `<div class="error">${esc(error.message)}</div>`;
    }
  }

  async function showChase() {
    activate("chase");
    try {
      const library = await api("/api/v1/library");
      const favorites = Array.isArray(library.favorites) ? library.favorites : [];
      const history = Array.isArray(library.history) ? library.history : [];
      main.innerHTML = `<h2>追剧</h2><section class="section"><h2>收藏</h2><div class="grid">${favorites.map(media).join("") || '<div class="empty">暂无本地收藏</div>'}</div></section><section class="section"><h2>播放历史</h2><div class="list">${history.map(row).join("") || '<div class="empty">暂无本地历史</div>'}</div></section>`;
    } catch (error) {
      main.innerHTML = `<div class="error">${esc(error.message)}</div>`;
    }
  }

  async function showPlayer() {
    activate("player");
    try {
      const state = await api("/api/v1/state");
      const currentIndex = Number.isFinite(state.index) ? state.index + 1 : "-";
      main.innerHTML = `<section class="player">${state.coverUrl ? `<img class="cover" src="${esc(state.coverUrl)}">` : ""}<h1>${esc(state.title || "暂无播放")}</h1><p class="meta">${esc(state.dramaId || "")} · ${currentIndex}/${state.playlistSize || 0}</p><input class="seek" id="seek" type="range" min="0" max="${state.durationMs || 1}" value="${state.positionMs || 0}"><div class="controls"><button data-cmd="previous">上一集</button><button data-cmd="toggle">${state.playing ? "暂停" : "播放"}</button><button data-cmd="next">下一集</button></div><p class="meta">${esc(state.subtitle || "")}</p></section>`;
    } catch (error) {
      main.innerHTML = `<div class="error">${esc(error.message)}</div>`;
    }
  }

  async function command(commandName, body = {}) {
    try {
      await api(`/api/v1/control/${commandName}`, {
        method: "POST",
        headers: { "X-CSRF-Token": csrf },
        body: JSON.stringify(body)
      });
      await showPlayer();
    } catch (error) {
      alert(error.message);
    }
  }

  document.addEventListener("click", (event) => {
    const page = event.target.closest("[data-page]");
    const id = event.target.closest("[data-id]");
    const episode = event.target.closest("[data-episode]");
    const commandButton = event.target.closest("[data-cmd]");

    if (page) {
      event.preventDefault();
      if (page.dataset.page === "home") showHome();
      else if (page.dataset.page === "search") showSearch();
      else if (page.dataset.page === "chase") showChase();
      else if (page.dataset.page === "player") showPlayer();
      else main.innerHTML = '<div class="empty">第一阶段尚未开放</div>';
    }
    if (id && id.dataset.id) showDetail(id.dataset.id);
    if (episode) command("play-episode", { dramaId: episode.dataset.drama, seriesId: episode.dataset.episode });
    if (commandButton) command(commandButton.dataset.cmd);
  });

  const searchTop = $("#searchTop");
  if (searchTop) searchTop.onclick = showSearch;
  const refresh = $("#refresh");
  if (refresh) refresh.onclick = () => { home = null; showHome(); };
  main.addEventListener("change", (event) => {
    if (event.target.id === "seek") command("seek", { positionMs: Number(event.target.value) });
  });

  init();
})();