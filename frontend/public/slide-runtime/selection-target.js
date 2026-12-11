(() => {
  const styleKeys = [
    'display', 'position', 'top', 'right', 'bottom', 'left', 'width', 'height',
    'min-width', 'min-height', 'max-width', 'max-height', 'box-sizing',
    'overflow', 'overflow-x', 'overflow-y', 'flex', 'flex-direction', 'flex-wrap',
    'align-items', 'align-content', 'justify-content', 'justify-items', 'gap',
    'row-gap', 'column-gap', 'grid-template-columns', 'grid-template-rows',
    'grid-column', 'grid-row', 'font-family', 'font-size', 'font-weight',
    'font-style', 'line-height', 'letter-spacing', 'text-align', 'text-transform',
    'color', 'background', 'background-color', 'border', 'border-radius',
    'opacity', 'transform', 'transform-origin', 'clip-path', 'z-index',
  ];

  function clip(value, max) {
    return String(value || '').slice(0, max);
  }

  function safeValue(value) {
    const text = String(value || '');
    const scheme = text.trim().match(/^(data|blob|javascript):/i);
    return scheme ? `[${scheme[1].toLowerCase()}-url-removed]` : clip(text, 512);
  }

  function safeClone(element) {
    const clone = element.cloneNode(true);
    clone.querySelectorAll('script,style,noscript,template').forEach((node) => node.remove());
    [clone, ...clone.querySelectorAll('*')].forEach((node) => {
      [...node.attributes].forEach((attribute) => {
        const name = attribute.name.toLowerCase();
        if (name.startsWith('on') || name === 'srcdoc' || name === 'value' || name === 'checked' || name === 'selected') node.removeAttribute(attribute.name);
        else node.setAttribute(attribute.name, safeValue(attribute.value));
      });
      if (node.tagName === 'INPUT' || node.tagName === 'TEXTAREA' || node.tagName === 'SELECT') node.textContent = '';
    });
    let html = clone.outerHTML;
    const encoder = new TextEncoder();
    const truncated = encoder.encode(html).byteLength > 16384;
    if (truncated) {
      let low = 0;
      let high = html.length;
      while (low < high) {
        const middle = Math.ceil((low + high) / 2);
        if (encoder.encode(html.slice(0, middle)).byteLength <= 16384) low = middle;
        else high = middle - 1;
      }
      html = html.slice(0, low);
    }
    return { html, truncated };
  }

  function siblingIndex(element) {
    if (!element.parentElement) return 0;
    return [...element.parentElement.children].filter((node) => node.tagName === element.tagName).indexOf(element);
  }

  function ancestorSummary(element) {
    const out = [];
    let current = element.parentElement;
    while (current && out.length < 8 && current !== document.body) {
      out.push({ tag: current.tagName.toLowerCase(), stable_id: clip(current.id, 128), class_summary: clip(current.className, 256), sibling_index: siblingIndex(current) });
      current = current.parentElement;
    }
    return out;
  }

  function hashText(value) {
    let hash = 2166136261;
    for (let index = 0; index < value.length; index += 1) hash = Math.imul(hash ^ value.charCodeAt(index), 16777619);
    return `fnv1a:${(hash >>> 0).toString(16)}`;
  }

  function selectors(element) {
    const out = [];
    if (element.id) out.push(`#${CSS.escape(element.id)}`);
    const classes = [...element.classList].slice(0, 3).map((name) => `.${CSS.escape(name)}`).join('');
    if (classes) out.push(`${element.tagName.toLowerCase()}${classes}`);
    out.push(`${element.tagName.toLowerCase()}:nth-of-type(${siblingIndex(element) + 1})`);
    return out.slice(0, 3);
  }

  function edges(style, prefix, suffix) {
    const number = (key) => Number.parseFloat(style.getPropertyValue(key)) || 0;
    return {
      top: number(`${prefix}-top${suffix}`), right: number(`${prefix}-right${suffix}`),
      bottom: number(`${prefix}-bottom${suffix}`), left: number(`${prefix}-left${suffix}`),
    };
  }

  function targetSnapshot(element, rect) {
    const style = getComputedStyle(element);
    const padding = edges(style, 'padding', '');
    const border = edges(style, 'border', '-width');
    const margin = edges(style, 'margin', '');
    const isFormControl = ['INPUT', 'TEXTAREA', 'SELECT'].includes(element.tagName);
    const textSummary = isFormControl ? '' : clip(element.textContent?.replace(/\s+/g, ' ').trim(), 1000);
    const ancestors = ancestorSummary(element);
    const classes = [...element.classList].sort().slice(0, 16);
    const attributes = {};
    [...element.attributes].forEach((attribute) => {
      const name = attribute.name.toLowerCase();
      if (name.startsWith('on') || ['srcdoc', 'value', 'checked', 'selected'].includes(name)) return;
      if (['id', 'class', 'role', 'title', 'alt', 'href', 'src'].includes(name) || name.startsWith('aria-') || name.startsWith('data-')) attributes[name] = safeValue(attribute.value);
    });
    const keyAttributes = Object.keys(attributes).sort().map((key) => `${key}=${attributes[key]}`).slice(0, 16);
    const fingerprint = {
      tag: element.tagName.toLowerCase(), stable_id: clip(element.id, 128), classes,
      key_attributes: keyAttributes, sibling_index: siblingIndex(element),
      text_summary_hash: hashText(textSummary), ancestors,
    };
    const computedStyle = {};
    styleKeys.forEach((key) => { const value = style.getPropertyValue(key); if (value) computedStyle[key] = clip(value, 512); });
    const safe = safeClone(element);
    return {
      target_id: `target_${hashText(JSON.stringify(fingerprint)).slice(6)}`,
      fingerprint, candidate_selectors: selectors(element), tag: element.tagName.toLowerCase(),
      attributes, text_summary: textSummary, outer_html: safe.html, outer_html_truncated: safe.truncated,
      ancestors, rect, status: 'active',
      box_model: {
        content: {
          x: rect.x + border.left + padding.left, y: rect.y + border.top + padding.top,
          width: Math.max(0, rect.width - border.left - border.right - padding.left - padding.right),
          height: Math.max(0, rect.height - border.top - border.bottom - padding.top - padding.bottom),
        },
        padding, border, margin,
      },
      computed_style: computedStyle,
    };
  }

  window.PPTSelectionTarget = { targetSnapshot, hashText, clip };
})();
