(() => {
  let wsPort = window.WEBTABLE_WS_PORT || 8766;
  const els = {
    lobby: document.getElementById("lobby"),
    table: document.getElementById("table"),
    humanDeck: document.getElementById("human-deck"),
    aiDeck: document.getElementById("ai-deck"),
    startBtn: document.getElementById("start-btn"),
    lobbyStatus: document.getElementById("lobby-status"),
    phasePill: document.getElementById("phase-pill"),
    oppZone: document.getElementById("opp-zone"),
    youZone: document.getElementById("you-zone"),
    hand: document.getElementById("hand"),
    stack: document.getElementById("stack"),
    promptText: document.getElementById("prompt-text"),
    promptActions: document.getElementById("prompt-actions"),
    actionLog: document.getElementById("action-log"),
    zoom: document.getElementById("zoom"),
    zoomImg: document.getElementById("zoom-img"),
    zoomName: document.getElementById("zoom-name"),
  };

  let seatToken = null;
  let ws = null;
  let state = null;
  let selectedChoiceIndices = new Set();

  function cardImageUrl(card) {
    const params = new URLSearchParams();
    if (card.imageKey) params.set("key", card.imageKey);
    if (card.name) params.set("name", card.name);
    return `/api/card-image?${params.toString()}`;
  }

  function showZoom(card) {
    els.zoom.classList.remove("hidden");
    els.zoomImg.src = cardImageUrl(card);
    els.zoomName.textContent = card.name || "";
  }

  function hideZoom() {
    els.zoom.classList.add("hidden");
  }

  function renderCard(card, opts = {}) {
    const el = document.createElement("button");
    el.type = "button";
    el.className = "card";
    if (card.tapped) el.classList.add("tapped");
    if (card.playable || opts.forcePlayable) el.classList.add("playable");
    if (card.selectable || card.highlighted) el.classList.add("selectable");
    if (card.attacking) el.classList.add("attacking");
    const img = document.createElement("img");
    img.alt = card.name || "";
    img.loading = "lazy";
    img.src = cardImageUrl(card);
    img.onerror = () => {
      img.onerror = null;
      img.src = `https://api.scryfall.com/cards/named?exact=${encodeURIComponent(card.name || "")}&format=image&version=normal`;
    };
    el.appendChild(img);
    if (card.isCreature && card.power != null) {
      const pt = document.createElement("span");
      pt.className = "pt";
      pt.textContent = `${card.power}/${card.toughness}`;
      el.appendChild(pt);
    }
    el.title = card.name || "";
    el.addEventListener("mouseenter", () => showZoom(card));
    el.addEventListener("mouseleave", hideZoom);
    el.addEventListener("click", () => {
      if (opts.onClick) opts.onClick(card);
      else sendAction({ type: "action", action: "selectCard", cardId: card.id });
    });
    return el;
  }

  function row(label, cards, onClick) {
    const wrap = document.createElement("div");
    if (label) {
      const lab = document.createElement("div");
      lab.className = "row-label";
      lab.textContent = label;
      wrap.appendChild(lab);
    }
    const rowEl = document.createElement("div");
    rowEl.className = "card-row";
    (cards || []).forEach((c) => rowEl.appendChild(renderCard(c, { onClick })));
    wrap.appendChild(rowEl);
    return wrap;
  }

  function playerBlock(p, isYou) {
    const root = document.createElement("div");
    const head = document.createElement("div");
    head.className = "player-head";
    head.innerHTML = `
      <span class="player-name">${escapeHtml(p.name)}${isYou ? " (you)" : ""}</span>
      <span class="life">${p.life}</span>
      <span class="stat">Hand ${p.handCount}</span>
      <span class="stat">Library ${p.libraryCount}</span>
      <span class="stat">GY ${p.graveyardCount}</span>
      <span class="stat">Exile ${p.exileCount}</span>
      <span class="stat">Mana ${escapeHtml(p.mana || "—")}</span>
    `;
    if (p.commanderDamage && Object.keys(p.commanderDamage).length) {
      const cd = document.createElement("span");
      cd.className = "stat";
      cd.textContent = "Cmd dmg " + Object.entries(p.commanderDamage).map(([k, v]) => `${v}`).join(", ");
      head.appendChild(cd);
    }
    root.appendChild(head);
    root.appendChild(row("Command zone", p.command));
    const bf = p.battlefield || { lands: [], permanents: [] };
    root.appendChild(row("Lands", bf.lands));
    root.appendChild(row("Permanents", bf.permanents));
    return root;
  }

  function renderState(s) {
    state = s;
    if (!s || !s.ready) {
      // Game view not open yet (pre-game): still show status and ANY pending prompt so it can't wedge.
      els.phasePill.textContent = "Setting up…";
      els.promptText.textContent = (s && s.status) || "Connecting to match…";
      if (s && s.pendingPrompt) {
        renderPromptActions(s);
      } else {
        els.promptActions.innerHTML = "";
      }
      if (s && s.actionLog) {
        els.actionLog.textContent = s.actionLog.join("\n");
      }
      return;
    }
    const phase = [s.phase, s.turn != null ? `Turn ${s.turn}` : null].filter(Boolean).join(" · ");
    els.phasePill.textContent = phase || "In game";

    const you = (s.players || []).find((p) => p.isViewer) || (s.players || [])[0];
    const opp = (s.players || []).find((p) => !p.isViewer) || (s.players || [])[1];

    els.oppZone.innerHTML = "";
    els.youZone.innerHTML = "";
    if (opp) els.oppZone.appendChild(playerBlock(opp, false));
    if (you) els.youZone.appendChild(playerBlock(you, true));

    els.hand.innerHTML = "";
    (you?.hand || []).forEach((c) => els.hand.appendChild(renderCard(c)));

    els.stack.innerHTML = "";
    if (!s.stack || !s.stack.length) {
      els.stack.textContent = "Stack empty";
    } else {
      s.stack.forEach((si) => {
        const d = document.createElement("div");
        d.className = "stack-item";
        d.textContent = si.text || si.sourceName || "Spell";
        els.stack.appendChild(d);
      });
    }

    els.promptText.textContent = s.promptMessage || "…";
    renderPromptActions(s);
    if (s.actionLog) {
      els.actionLog.textContent = s.actionLog.join("\n");
      els.actionLog.scrollTop = els.actionLog.scrollHeight;
    }
  }

  function renderPromptActions(s) {
    els.promptActions.innerHTML = "";
    selectedChoiceIndices = new Set();
    const pending = s.pendingPrompt;

    if (pending) {
      els.promptText.textContent = [pending.title, pending.message].filter(Boolean).join("\n") || els.promptText.textContent;
      if (pending.kind === "CONFIRM") {
        addBtn(pending.yesLabel || "Yes", true, () => respondPrompt(pending.id, { value: true }));
        addBtn(pending.noLabel || "No", false, () => respondPrompt(pending.id, { value: false }));
        return;
      }
      if (pending.kind === "OPTION" || pending.kind === "INPUT") {
        (pending.options || []).forEach((opt, i) => {
          addBtn(String(opt), i === (pending.defaultOption || 0), () => {
            if (pending.kind === "INPUT") respondPrompt(pending.id, { value: String(opt) });
            else respondPrompt(pending.id, { value: i });
          });
        });
        if (pending.kind === "INPUT" && !(pending.options || []).length) {
          addInlineInput(pending, pending.initial || "", pending.numeric, (v) => respondPrompt(pending.id, { value: v }));
        }
        return;
      }
      if ((pending.kind === "CHOICES" || pending.kind === "ENTITIES" || pending.kind === "ORDER")
          && (pending.max != null && pending.max <= 0)) {
        // Info-only (0..0 / reveal): nothing to pick, always give an OK button.
        const info = document.createElement("div");
        info.className = "choice-list";
        (pending.choices || []).forEach((c) => {
          const d = document.createElement("div");
          d.textContent = c.label;
          info.appendChild(d);
        });
        els.promptActions.appendChild(info);
        addBtn("OK", true, () => respondPrompt(pending.id, { indices: [] }));
        return;
      }
      if (pending.kind === "CHOICES" || pending.kind === "ENTITIES" || pending.kind === "ORDER") {
        const list = document.createElement("div");
        list.className = "choice-list";
        (pending.choices || []).forEach((c) => {
          const b = document.createElement("button");
          b.type = "button";
          b.textContent = c.label;
          b.addEventListener("click", () => {
            if (pending.max === 1) {
              selectedChoiceIndices = new Set([c.index]);
              respondPrompt(pending.id, { indices: [...selectedChoiceIndices] });
              return;
            }
            if (selectedChoiceIndices.has(c.index)) selectedChoiceIndices.delete(c.index);
            else selectedChoiceIndices.add(c.index);
            b.classList.toggle("primary", selectedChoiceIndices.has(c.index));
          });
          list.appendChild(b);
        });
        els.promptActions.appendChild(list);
        if ((pending.max || 0) !== 1) {
          addBtn("Confirm selection", true, () => respondPrompt(pending.id, { indices: [...selectedChoiceIndices] }));
          if ((pending.min || 0) <= 0) addBtn("Skip", false, () => respondPrompt(pending.id, { indices: [] }));
        }
        return;
      }
      if (pending.kind === "ENTITY" || pending.kind === "ABILITY") {
        (pending.choices || []).forEach((c) => {
          addBtn(c.label, false, () => respondPrompt(pending.id, { index: c.index }));
        });
        if (pending.optional || !(pending.choices || []).length) {
          addBtn(pending.optional ? "None" : "OK", false, () => respondPrompt(pending.id, { index: null }));
        }
        return;
      }
      if (pending.kind === "INTEGER") {
        addInlineInput(pending, String(pending.min ?? 0), true, (v) => {
          const n = parseInt(v, 10);
          respondPrompt(pending.id, { value: Number.isNaN(n) ? (pending.min ?? 0) : n });
        });
        return;
      }
      if (pending.kind === "ENTITY" || pending.kind === "ABILITY") {
        // handled above; falls through only if no choices were provided
      }
      // MESSAGE / INFO / DAMAGE_ASSIGN / GENERIC_AMOUNT / anything unknown: never leave without a button.
      const list = pending.choices || [];
      if (list.length) {
        list.forEach((c) => addBtn(c.label, false, () => respondPrompt(pending.id, { index: c.index, value: c.index, indices: [c.index] })));
      }
      addBtn("OK", true, () => respondPrompt(pending.id, { value: true, indices: [] }));
      return;
    }

    if (s.combatAttackers) {
      addBtn(s.button1 || "Confirm Attackers", s.button1Enabled, () => sendAction({ type: "action", action: "ok" }));
      addBtn(s.button2 || "Cancel", s.button2Enabled, () => sendAction({ type: "action", action: "cancel" }));
      return;
    }
    if (s.combatBlockers) {
      addBtn(s.button1 || "Confirm Blockers", s.button1Enabled, () => sendAction({ type: "action", action: "ok" }));
      addBtn(s.button2 || "Cancel", s.button2Enabled, () => sendAction({ type: "action", action: "cancel" }));
      return;
    }

    addBtn(s.button1 || "OK / Pass", !!s.button1Enabled, () => sendAction({ type: "action", action: "ok" }));
    addBtn(s.button2 || "Cancel", !!s.button2Enabled, () => sendAction({ type: "action", action: "cancel" }));
  }

  function addInlineInput(pending, initial, numeric, onSubmit) {
    const wrap = document.createElement("div");
    wrap.className = "choice-list";
    const input = document.createElement("input");
    input.type = numeric ? "number" : "text";
    input.value = initial;
    if (numeric && pending.min != null) input.min = pending.min;
    if (numeric && pending.max != null && pending.max < 1000000) input.max = pending.max;
    wrap.appendChild(input);
    els.promptActions.appendChild(wrap);
    addBtn("Submit", true, () => onSubmit(input.value));
  }

  function addBtn(label, primary, onClick) {
    const b = document.createElement("button");
    b.type = "button";
    b.textContent = label;
    if (primary) b.classList.add("primary");
    b.disabled = onClick == null;
    b.addEventListener("click", onClick);
    els.promptActions.appendChild(b);
  }

  function respondPrompt(promptId, extra) {
    sendAction({ type: "promptResponse", promptId, ...extra });
    if (state && state.pendingPrompt && state.pendingPrompt.id === promptId) {
      state.pendingPrompt = null;
      els.promptActions.innerHTML = "";
    }
    // Pull the next state/prompt promptly in case the engine does not push one right away.
    setTimeout(() => sendAction({ type: "requestState" }), 400);
  }

  function sendAction(obj) {
    if (!ws || ws.readyState !== WebSocket.OPEN) return;
    ws.send(JSON.stringify({ seatToken, ...obj }));
  }

  function escapeHtml(s) {
    return String(s ?? "").replace(/[&<>"']/g, (c) => ({
      "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;"
    })[c]);
  }

  function connectWs() {
    const proto = location.protocol === "https:" ? "wss" : "ws";
    const url = `${proto}://${location.hostname}:${wsPort}/ws?seat=${encodeURIComponent(seatToken || "")}`;
    ws = new WebSocket(url);
    ws.onopen = () => {
      els.lobbyStatus.textContent = "WebSocket connected";
      sendAction({ type: "requestState" });
    };
    ws.onmessage = (ev) => {
      let msg;
      try { msg = JSON.parse(ev.data); } catch { return; }
      if (msg.type === "hello" && msg.seatToken) seatToken = msg.seatToken;
      if (msg.type === "state" || msg.ready != null) renderState(msg);
      if (msg.type === "prompt") {
        // Never drop a prompt: pre-game prompts arrive before any game state exists.
        if (!state) state = { ready: false };
        state.pendingPrompt = msg;
        renderPromptActions(state);
        els.promptText.textContent = [msg.title, msg.message].filter(Boolean).join("\n");
      }
      if (msg.type === "hello" && msg.matchStarted === false) {
        els.promptText.textContent = "Match is not running — go back to the lobby.";
      }
      if (msg.type === "error") els.lobbyStatus.textContent = msg.error;
    };
    ws.onclose = () => {
      els.lobbyStatus.textContent = "WebSocket closed — retrying…";
      setTimeout(connectWs, 1500);
    };
  }

  async function loadDecks() {
    try {
      const status = await fetch("/api/status").then((r) => r.json());
      if (status.wsPort) wsPort = status.wsPort;
    } catch (_) { /* keep default */ }
    // Reconnect to an already-running match after a page reload instead of showing the lobby again.
    try {
      const status = await fetch("/api/status").then((r) => r.json());
      if (status.matchStarted && status.seatToken) {
        seatToken = status.seatToken;
        els.lobby.classList.add("hidden");
        els.table.classList.remove("hidden");
        els.phasePill.textContent = "Reconnecting…";
        els.promptText.textContent = "Reconnecting to running match…";
        connectWs();
      }
    } catch (_) { /* fall through to lobby */ }
    const res = await fetch("/api/decks");
    const data = await res.json();
    const decks = data.decks || [];
    els.humanDeck.innerHTML = "";
    els.aiDeck.innerHTML = "";
    decks.forEach((d, i) => {
      const opt1 = new Option(d.name || d.file, d.file);
      const opt2 = new Option(d.name || d.file, d.file);
      els.humanDeck.add(opt1);
      els.aiDeck.add(opt2);
      if (i === 1 && decks.length > 1) els.aiDeck.selectedIndex = 1;
    });
    if (!decks.length) {
      els.lobbyStatus.textContent = `No .dck files in ${data.dir}. Drop Commander decks there and refresh.`;
      els.startBtn.disabled = true;
    }
  }

  els.startBtn.addEventListener("click", async () => {
    els.startBtn.disabled = true;
    els.lobbyStatus.textContent = "Starting Commander match… (card DB already loaded; AI thinking begins soon)";
    try {
      const res = await fetch("/api/start", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          humanDeck: els.humanDeck.value,
          aiDeck: els.aiDeck.value,
        }),
      });
      const data = await res.json();
      if (!data.ok) throw new Error(data.error || "Start failed");
      seatToken = data.seatToken;
      els.lobby.classList.add("hidden");
      els.table.classList.remove("hidden");
      els.phasePill.textContent = "Match starting…";
      els.promptText.textContent = "Match starting — loading decks and dealing hands…";
      connectWs();
    } catch (e) {
      els.lobbyStatus.textContent = e.message || String(e);
      els.startBtn.disabled = false;
    }
  });

  loadDecks().catch((e) => {
    els.lobbyStatus.textContent = "Failed to list decks: " + e.message;
  });
})();
