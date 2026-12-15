export interface InlineReference {
  type: 'skill' | 'component' | 'slide';
  id: string;
}

// 和 UserInstruction.toPromptText 保持一致。只有编辑器里的引用节点会写出未转义的标记。
export function escapeInstructionText(text: string): string {
  return text.replace(/[\\「]/g, '\\$&');
}

export function parseInstruction(text: string): (string | InlineReference)[] {
  const parts: (string | InlineReference)[] = [];
  let cursor = 0;
  for (const match of text.matchAll(/\\([\\「])|「(skill|component|slide):([A-Za-z0-9_-]+)」/g)) {
    const index = match.index!;
    if (index > cursor) parts.push(text.slice(cursor, index));
    if (match[1] !== undefined) parts.push(match[1]);
    else parts.push({ type: match[2] as InlineReference['type'], id: match[3] });
    cursor = index + match[0].length;
  }
  if (cursor < text.length) parts.push(text.slice(cursor));
  return parts;
}

export function displayInstruction(text: string, labels: ReadonlyMap<string, string>, markdown = false): string {
  return parseInstruction(text).map(part => {
    if (typeof part === 'string') return part;
    const label = labels.get(part.type + ':' + part.id) ?? part.id;
    return markdown ? label.replace(/[\\`*_{}[\]()<>#+.!|~-]/g, '\\$&') : label;
  }).join('');
}
