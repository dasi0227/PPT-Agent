(() => {
  const interactionTokens = document.createElement('link');
  interactionTokens.rel = 'stylesheet';
  interactionTokens.href = '/interaction-tokens.css';
  interactionTokens.dataset.domSelectionBridge = 'true';
  document.head.appendChild(interactionTokens);
  const slideID = document.currentScript?.dataset.slideId || '';
  const blocked = new Set(['HTML', 'BODY', 'HEAD', 'SCRIPT', 'STYLE', 'NOSCRIPT', 'TEMPLATE']);
  const { targetSnapshot, hashText, clip } = window.PPTSelectionTarget;
  let mode = 'none';
  let sessionID = '';
  let htmlHash = '';
  let start = null;

  const layer = document.createElement('div');
  layer.dataset.domSelectionBridge = 'true';
  Object.assign(layer.style, {
    position: 'fixed',
    inset: '0',
    pointerEvents: 'none',
    zIndex: '2147483646',
  });

  function mountLayer() {
    if (!layer.isConnected && document.body) document.body.appendChild(layer);
  }

  function makeBox(color, fill) {
    mountLayer();
    const box = document.createElement('div');
    box.dataset.domSelectionBridge = 'true';
    Object.assign(box.style, {
      position: 'absolute', border: `2px solid ${color}`, background: fill,
      boxSizing: 'border-box', pointerEvents: 'none',
    });
    layer.appendChild(box);
    return box;
  }

  function draw(box, rect) {
    box.style.left = `${rect.x}px`;
    box.style.top = `${rect.y}px`;
    box.style.width = `${rect.width}px`;
    box.style.height = `${rect.height}px`;
  }

  function canvasRect(rect) {
    const x = Math.max(0, Math.min(1920, rect.left));
    const y = Math.max(0, Math.min(1080, rect.top));
    const right = Math.max(x, Math.min(1920, rect.right));
    const bottom = Math.max(y, Math.min(1080, rect.bottom));
    return { x, y, width: right - x, height: bottom - y };
  }

  function visibleRect(element) {
    let rect = canvasRect(element.getBoundingClientRect());
    let current = element.parentElement;
    while (current && rect.width > 0 && rect.height > 0) {
      const style = getComputedStyle(current);
      const clipX = ['hidden', 'clip', 'scroll', 'auto'].includes(style.overflowX);
      const clipY = ['hidden', 'clip', 'scroll', 'auto'].includes(style.overflowY);
      if (clipX || clipY) {
        const parent = canvasRect(current.getBoundingClientRect());
        const left = clipX ? Math.max(rect.x, parent.x) : rect.x;
        const top = clipY ? Math.max(rect.y, parent.y) : rect.y;
        const right = clipX ? Math.min(rect.x + rect.width, parent.x + parent.width) : rect.x + rect.width;
        const bottom = clipY ? Math.min(rect.y + rect.height, parent.y + parent.height) : rect.y + rect.height;
        rect = { x: left, y: top, width: Math.max(0, right - left), height: Math.max(0, bottom - top) };
      }
      current = current.parentElement;
    }
    return rect;
  }

  function visible(element) {
    if (!(element instanceof Element) || blocked.has(element.tagName) || element.closest('[data-dom-selection-bridge]')) return false;
    const style = getComputedStyle(element);
    if (style.display === 'none' || style.visibility === 'hidden' || Number(style.opacity) === 0) return false;
    const rect = visibleRect(element);
    return rect.width > 0 && rect.height > 0;
  }

  function send(type, detail = {}) {
    window.parent.postMessage({ bridge: 'ppt-dom-selection-v1', type, slide_id: slideID, session_id: sessionID, ...detail }, '*');
  }

  function selection(kind, rect, targets) {
    const fingerprints = targets.map((target) => JSON.stringify(target.fingerprint)).sort().join('|');
    const regionIdentity = kind === 'region' ? `|${Math.round(rect.x)},${Math.round(rect.y)},${Math.round(rect.width)},${Math.round(rect.height)}` : '';
    return {
      selection_id: '', marker_no: 0, kind, comment: '', slide_id: slideID,
      html_hash: htmlHash, canvas: { width: 1920, height: 1080 },
      rect, status: 'active', targets,
      dedupe_key: hashText(`${slideID}|${htmlHash}|${kind}${regionIdentity}|${fingerprints}`),
    };
  }

  function emitSelection(kind, rect, elements) {
    if (elements.length > 50) {
      send('innerSelectionRejected', { message: '选择内容过多，请缩小范围。' });
      return false;
    }
    const targets = elements.map((element) => targetSnapshot(element, visibleRect(element)));
    const ids = new Map(elements.map((element, index) => [element, targets[index].target_id]));
    elements.forEach((element, index) => {
      let parent = element.parentElement;
      while (parent && !ids.has(parent)) parent = parent.parentElement;
      if (parent) targets[index].parent_target_id = ids.get(parent);
    });
    const value = selection(kind, rect, targets);
    const bytes = new TextEncoder().encode(JSON.stringify(targets)).byteLength;
    if (bytes > 128 * 1024) {
      send('innerSelectionRejected', { message: '选择内容过大，请缩小范围。' });
      return false;
    }
    send('innerSelectionCreated', { selection: value });
    setMode('none');
    layer.replaceChildren();
    return true;
  }

  function point(event) {
    return { x: Math.max(0, Math.min(1920, event.clientX)), y: Math.max(0, Math.min(1080, event.clientY)) };
  }

  function elementAt(event) {
    layer.style.display = 'none';
    const element = document.elementFromPoint(event.clientX, event.clientY);
    layer.style.display = '';
    return visible(element) ? element : null;
  }

  function setMode(next) {
    mode = next;
    mountLayer();
    layer.style.pointerEvents = next === 'none' ? 'none' : 'auto';
    layer.style.cursor = next === 'none' ? '' : 'crosshair';
  }

  function stop(event) {
    event.preventDefault();
    event.stopImmediatePropagation();
  }

  document.addEventListener('pointermove', (event) => {
    if (mode === 'element') {
      layer.replaceChildren();
      const element = elementAt(event);
      if (element) draw(makeBox('rgb(var(--ui-accent))', 'var(--ui-selection-hover-fill)'), visibleRect(element));
    } else if (mode === 'region' && start) {
      const end = point(event);
      const rect = { x: Math.min(start.x, end.x), y: Math.min(start.y, end.y), width: Math.abs(end.x - start.x), height: Math.abs(end.y - start.y) };
      layer.replaceChildren();
      draw(makeBox('rgb(var(--ui-accent))', 'var(--ui-selection-fill)'), rect);
      stop(event);
    }
  }, true);

  document.addEventListener('click', (event) => {
    if (mode !== 'element') return;
    stop(event);
    const element = elementAt(event);
    if (!element) {
      send('innerSelectionEmpty', { message: '未选中有效元素，请重试。' });
      return;
    }
    emitSelection('element', visibleRect(element), [element]);
  }, true);

  document.addEventListener('pointerdown', (event) => {
    if (mode !== 'region' || event.button !== 0) return;
    start = point(event);
    stop(event);
  }, true);

  document.addEventListener('pointerup', (event) => {
    if (mode !== 'region' || !start) return;
    stop(event);
    const end = point(event);
    const rect = { x: Math.min(start.x, end.x), y: Math.min(start.y, end.y), width: Math.abs(end.x - start.x), height: Math.abs(end.y - start.y) };
    start = null;
    layer.replaceChildren();
    if (rect.width < 4 || rect.height < 4) {
      send('innerSelectionEmpty', { message: '未选中任何元素，请重新框选。' });
      return;
    }
    const elements = [...document.querySelectorAll('*')].filter((element) => {
      if (!visible(element)) return false;
      const item = visibleRect(element);
      return item.x >= rect.x && item.y >= rect.y && item.x + item.width <= rect.x + rect.width && item.y + item.height <= rect.y + rect.height;
    });
    emitSelection('region', rect, elements);
  }, true);

  function matchesFingerprint(element, fingerprint) {
    if (!element || !fingerprint || element.tagName.toLowerCase() !== fingerprint.tag) return false;
    if (fingerprint.stable_id && element.id !== fingerprint.stable_id) return false;
    if (Array.isArray(fingerprint.classes) && !fingerprint.classes.every((name) => element.classList.contains(name))) return false;
    const text = clip(element.textContent?.replace(/\s+/g, ' ').trim(), 1000);
    return !fingerprint.text_summary_hash || hashText(text) === fingerprint.text_summary_hash;
  }

  function targetPresence(target) {
    let resolvedSelector = false;
    for (const selector of target.candidate_selectors || []) {
      try {
        const matches = [...document.querySelectorAll(selector)].filter((element) => matchesFingerprint(element, target.fingerprint));
        resolvedSelector = true;
        if (matches.length === 1) return 'present';
        if (matches.length > 1) return 'unknown';
      } catch { /* invalid candidate remains unresolved */ }
    }
    return resolvedSelector ? 'missing' : 'unknown';
  }

  function refreshSelection(selection) {
    const targets = [];
    for (const target of selection.targets) {
      // The parent frame has already resolved elements in its own document.
      if (target.target_id.startsWith('frame:')) {
        if (target.status === 'content_deleted') return { selection_id: selection.selection_id, status: 'content_deleted', needs_reselect: true };
        targets.push(target);
        continue;
      }
      let found=null;
      for (const selector of target.candidate_selectors || []) {
        try {
          const matches=[...document.querySelectorAll(selector)].filter(element=>matchesFingerprint(element,target.fingerprint));
          if(matches.length===1 && visible(matches[0])) {found=matches[0];break;}
        } catch { /* Unresolvable selections require a new user selection. */ }
      }
      if(!found)return {selection_id:selection.selection_id,status:'content_deleted',needs_reselect:true};
      targets.push({...targetSnapshot(found, visibleRect(found)),target_id:target.target_id,parent_target_id:target.parent_target_id});
    }
    return {selection_id:selection.selection_id,status:'active',snapshot:{...selection,targets,status:'active'}};
  }

  window.addEventListener('message', (event) => {
    if (event.source !== window.parent || event.data?.bridge !== 'ppt-dom-selection-v1' || event.data?.slide_id !== slideID) return;
    if (event.data.type === 'innerProbeSelections' && event.data.session_id === sessionID && Array.isArray(event.data.selections)) {
      const statuses = event.data.selections.map((selection) => {
        if(event.data.refresh)return refreshSelection(selection);
        const targets = selection.targets.map((target) => {
          if (target.target_id.startsWith('frame:')) return target;
          const status = targetPresence(target) === 'missing' ? 'content_deleted' : 'active';
          return { target_id: target.target_id, status };
        });
        return { selection_id: selection.selection_id, status: targets.some((target) => target.status === 'active') ? 'active' : 'content_deleted', targets };
      });
      send('innerSelectionPresence', { statuses });
      return;
    }
    if (event.data.type !== 'innerSetSelectionMode') return;
    if (!['none', 'element', 'region'].includes(event.data.mode) || typeof event.data.session_id !== 'string') return;
    setMode(event.data.mode);
    sessionID = event.data.session_id;
    htmlHash = typeof event.data.html_hash === 'string' ? event.data.html_hash : '';
    start = null;
    layer.replaceChildren();
  });

  document.addEventListener('keydown', (event) => {
    if (event.key === 'Escape' && mode !== 'none') {
      setMode('none');
      start = null;
      layer.replaceChildren();
      send('innerSelectionCanceled');
    }
  }, true);
  // Forward only configured presentation actions; native text editing stays inside the slide.
  let shortcuts = { bindings: {} };
  window.addEventListener('message', (event) => {
    if (event.source !== window.parent || event.data?.bridge !== 'ppt-shortcuts-v1' || event.data?.type !== 'configure' || event.data?.slide_id !== slideID) return;
    shortcuts = { bindings: event.data.bindings || {} };
  });
  document.addEventListener('keydown', (event) => {
    if (event.isComposing || event.target?.closest?.('input, textarea, select, [contenteditable="true"]')) return;
    if (event.ctrlKey) return;
    for (const [id, binding] of Object.entries(shortcuts.bindings)) {
      if (!id.startsWith('deck.') || binding.code !== event.code || !!binding.primary !== event.metaKey
        || !!binding.alt !== event.altKey || !!binding.shift !== (event.code !== 'Equal' && event.shiftKey)) continue;
      event.preventDefault(); event.stopImmediatePropagation();
      if (!event.repeat) window.parent.postMessage({ bridge: 'ppt-shortcuts-v1', type: 'invoke', slide_id: slideID, id }, '*');
      break;
    }
  }, true);
  window.parent.postMessage({ bridge: 'ppt-shortcuts-v1', type: 'ready', slide_id: slideID }, '*');
})();
