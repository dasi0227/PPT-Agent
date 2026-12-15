import { useResourceTags } from '../../stores/tagStore';
import { useShortcutStore } from '../../stores/shortcutStore';
import { useAppearanceStore } from '../../stores/appearanceStore';
import { matchesShortcut } from '../../lib/shortcuts';
import {
  forwardRef,
  useCallback,
  useEffect,
  useImperativeHandle,
  useLayoutEffect,
  useRef,
  useState,
  type ClipboardEvent,
  type FormEvent,
  type KeyboardEvent,
  type ReactNode,
} from 'react';
import { createPortal } from 'react-dom';
import {
  Archive,
  ArrowLeft,
  BookOpenText,
  Component as ComponentIcon,
  Check,
  ChevronRight,
  ListChecks,
  Cpu,
  Crosshair,
  Download,
  GalleryThumbnails,
  Gauge,
  GitCommitHorizontal,
  Hammer,
  House,
  Handshake,
  Layers,
  MessageCircleQuestion,
  MessagesSquare,
  MonitorPlay,
  Moon,
  NotebookText,
  Paperclip,
  Palette,
  Settings,
  Signature,
  Lightbulb,
  Sparkles,
  Sun,
  type LucideIcon,
} from 'lucide-react';
import type { AssetDetail, AssetInfo } from '../../api/assets';
import { ModelProviderIcon } from '../../components/ui/ModelProviderIcon';
import { useComponentStore } from '../../stores/componentStore';
import { useSnippetStore } from '../../stores/snippetStore';
import {
  findComponentTrigger,
  findCommandTrigger,
  findPageTrigger,
  findSnippetTrigger,
  findSummaryTrigger,
  MAX_COMPONENT_MENTIONS,
  MAX_PAGE_MENTIONS,
  matchComponents,
  matchSlashCommands,
  matchPages,
  matchSnippets,
  pageDisplayName,
  navigateCommandMenu,
  type CommandMenuLevel,
  type PageMentionCandidate,
  type InputTrigger,
  type ResolvedSlashCommand,
  type SlashCommandId,
} from './promptMatching';
import { escapeInstructionText, parseInstruction, type InlineReference } from './inlineReferences';
import { showGlobalWarning } from '../../stores/toastStore';
import './promptComposer.css';
import { pendingStarterSlots } from './starterTemplates';

export interface PromptComposerEditorHandle {
  getPlainText: () => string;
  getSubmitText: () => string;
  toggleSkill: (id: string) => void;
  setInstruction: (value: string) => void;
  insertSuggestion: (value: string) => void;
  selectTemplatePlaceholder: (tokens: readonly string[], direction?: 'first' | 'next' | 'previous') => boolean;
  focusEnd: () => void;
}

type ComposerTrigger = InputTrigger & { kind: 'snippet' | 'component' | 'page' | 'summary' | 'command' };

export interface SlashMenuOption {
  id: string;
  label: string;
  description?: string;
  icon?: LucideIcon;
  provider?: string;
  selected?: boolean;
  disabled?: boolean;
}

const commandMenuRowClass = 'grid min-h-9 w-full grid-cols-[20px_minmax(0,1fr)_16px] items-center gap-1.5 rounded-md px-2 py-1 text-left';

const SUMMARY_COLUMNS = [
  { kind: 'page' as const, label: '页面' },
  { kind: 'component' as const, label: '组件' },
  { kind: 'snippet' as const, label: '短语' },
];

interface PromptComposerEditorProps {
  menuContainer?: HTMLDivElement | null;
  value: string;
  onChange: (value: string) => void;
  onKeyDown: (event: KeyboardEvent<HTMLDivElement>) => void;
  onCompositionChange: (composing: boolean) => void;
  placeholder: string;
  disabled: boolean;
  readOnly: boolean;
  placeholderContent?: ReactNode;
  templateTokens?: string[];
  pages?: PageMentionCandidate[];
  slashCommands?: ResolvedSlashCommand[];
  modeOptions?: SlashMenuOption[];
  modelOptions?: SlashMenuOption[];
  targetOptions?: SlashMenuOption[];
  skillOptions?: SlashMenuOption[];
  themeOptions?: SlashMenuOption[];
  themeEmptyText?: string;
  skillSelectionLimit?: number;
  onSlashCommand?: (command: SlashCommandId) => void;
  onModeOption?: (id: string) => void;
  onModelOption?: (id: string) => void;
  onTargetOption?: (id: string) => void;
  referenceLabels: ReadonlyMap<string, string>;
  allowInlineReferences: boolean;
  onThemeMenuOpen?: () => void;
  onThemeOption?: (id: string) => void;
	onFocusChange?: (focused: boolean) => void;
	onMenuOpenChange?: (open: boolean) => void;
	// File items share the paste gesture with plain text, but never enter the
	// contenteditable DOM. The parent uploads and renders them separately.
	onPasteFiles?: (files: File[]) => void;
}

function nodePlainText(node: Node, submit = false): string {
  if (submit && node instanceof HTMLElement && node.dataset.referenceType) {
    return '「' + node.dataset.referenceType + ':' + node.dataset.referenceId + '」';
  }
  if (node.nodeType === Node.TEXT_NODE) {
    const text = node.textContent ?? '';
    return submit ? escapeInstructionText(text) : text;
  }
  if (node instanceof HTMLBRElement) return '\n';
  let result = '';
  node.childNodes.forEach((child) => {
    const block = child instanceof HTMLDivElement || child instanceof HTMLParagraphElement;
    if (block && result && !result.endsWith('\n')) result += '\n';
    result += nodePlainText(child, submit);
  });
  return result;
}

function serializeComposerText(root: HTMLElement, submit = false): string {
  if (root.childNodes.length === 1 && root.firstChild instanceof HTMLBRElement) return '';
  return nodePlainText(root, submit);
}

function serializeSubmitText(root: HTMLElement): string {
  return serializeComposerText(root, true);
}

function updateReferenceLabel(fragment: HTMLElement, labels: ReadonlyMap<string, string>) {
  const { referenceType, referenceId } = fragment.dataset;
  const label = labels.get(referenceType + ':' + referenceId);
  fragment.classList.toggle('composer-reference-fragment-invalid', !label);
  const text = label ?? referenceId ?? '';
  if (fragment.textContent !== text) fragment.textContent = text;
}

function referenceNode(reference: InlineReference, labels: ReadonlyMap<string, string>) {
  const fragment = document.createElement('span');
  fragment.contentEditable = 'false';
  fragment.className = 'composer-reference-fragment';
  fragment.dataset.referenceType = reference.type;
  fragment.dataset.referenceId = reference.id;
  updateReferenceLabel(fragment, labels);
  return fragment;
}

function setInstructionContent(root: HTMLElement, value: string, labels: ReadonlyMap<string, string>) {
  root.replaceChildren(...parseInstruction(value).map(part => typeof part === 'string' ? part : referenceNode(part, labels)));
  root.dataset.empty = String(value.length === 0);
}

function pointAtOffset(root: HTMLElement, target: number): { node: Node; offset: number } {
  let remaining = Math.max(0, target);
  function visit(parent: Node): { node: Node; offset: number } | null {
    let text = '';
    for (const [index, node] of Array.from(parent.childNodes).entries()) {
      const childText = nodePlainText(node);
      const block = node instanceof HTMLDivElement || node instanceof HTMLParagraphElement;
      if (block && text && !text.endsWith('\n')) {
        if (remaining === 0) return { node: parent, offset: index };
        remaining -= 1;
        text += '\n';
      }
      if (node.nodeType === Node.TEXT_NODE) {
        if (remaining <= childText.length) return { node, offset: remaining };
        remaining -= childText.length;
      } else if (node instanceof HTMLBRElement) {
        if (remaining === 0) return { node: parent, offset: index };
        remaining -= 1;
      } else if (node instanceof HTMLElement && node.dataset.referenceType) {
        if (remaining <= childText.length) return { node: parent, offset: remaining === 0 ? index : index + 1 };
        remaining -= childText.length;
      } else if (remaining <= childText.length) {
        const point = visit(node);
        if (point) return point;
      } else remaining -= childText.length;
      text += childText;
    }
    return null;
  }
  return visit(root) ?? { node: root, offset: root.childNodes.length };
}

function selectTemplatePlaceholder(root: HTMLElement, tokens: readonly string[], direction: 'first' | 'next' | 'previous') {
  const slots = pendingStarterSlots(serializeComposerText(root), tokens);
  const selection = window.getSelection();
  if (!selection || slots.length === 0) return false;
  let slot = slots[0];
  if (direction !== 'first') {
    if (!selection.rangeCount) return false;
    const range = selection.getRangeAt(0);
    if (!root.contains(range.startContainer) || !root.contains(range.endContainer)) return false;
    const prefix = document.createRange();
    prefix.selectNodeContents(root);
    prefix.setEnd(direction === 'previous' ? range.startContainer : range.endContainer,
      direction === 'previous' ? range.startOffset : range.endOffset);
    const container = document.createElement('div');
    container.append(prefix.cloneContents());
    const offset = serializeComposerText(container).length;
    const next = direction === 'previous'
      ? [...slots].reverse().find(item => item.end <= offset)
      : slots.find(item => item.start >= offset);
    if (!next) return false;
    slot = next;
  }
  root.focus({ preventScroll: true });
  const start = pointAtOffset(root, slot.start);
  const end = pointAtOffset(root, slot.end);
  const range = document.createRange();
  range.setStart(start.node, start.offset);
  range.setEnd(end.node, end.offset);
  selection.removeAllRanges();
  selection.addRange(range);
  return true;
}

function caretOffset(root: HTMLElement): number | null {
  const selection = window.getSelection();
  if (!selection?.rangeCount || !selection.isCollapsed || !root.contains(selection.anchorNode)) return null;
  const range = selection.getRangeAt(0).cloneRange();
  range.selectNodeContents(root);
  range.setEnd(selection.anchorNode!, selection.anchorOffset);
  const container = document.createElement('div');
  container.append(range.cloneContents());
  return serializeComposerText(container).length;
}

function placeCaret(root: HTMLElement, offset: number) {
  const point = pointAtOffset(root, offset);
  const range = document.createRange();
  range.setStart(point.node, point.offset);
  range.collapse(true);
  const selection = window.getSelection();
  selection?.removeAllRanges();
  selection?.addRange(range);
}

function insertPlainText(root: HTMLElement, value: string) {
  const selection = window.getSelection();
  if (!selection?.rangeCount || !root.contains(selection.anchorNode)) return;
  const range = selection.getRangeAt(0);
  range.deleteContents();
  const text = document.createTextNode(value);
  range.insertNode(text);
  const next = document.createRange();
  next.setStart(text, value.length);
  next.collapse(true);
  selection.removeAllRanges();
  selection.addRange(next);
}

function pageStatus(page: PageMentionCandidate) {
  const spec = page.specState === 'ready'
    ? { label: '设计稿已就绪', dot: 'bg-success' }
    : { label: '设计稿未生成', dot: 'bg-danger' };
  const html = page.htmlState === 'available'
    ? { label: '幻灯片已生成', dot: 'bg-success' }
    : { label: '幻灯片未生成', dot: 'bg-danger' };
  return { spec, html };
}

export const PromptComposerEditor = forwardRef<PromptComposerEditorHandle, PromptComposerEditorProps>(
  function PromptComposerEditor({
    menuContainer,
    value,
    onChange,
    onKeyDown,
    onCompositionChange,
    placeholder,
    disabled,
    readOnly,
    placeholderContent,
    templateTokens = [],
    pages = [],
    slashCommands = [],
    modeOptions = [],
    modelOptions = [],
    targetOptions = [],
    skillOptions = [],
    themeOptions = [],
    themeEmptyText = '暂无可用主题',
    skillSelectionLimit,
    onSlashCommand,
    onModeOption,
    onModelOption,
    onTargetOption,
    referenceLabels,
    allowInlineReferences,
    onThemeMenuOpen,
    onThemeOption,
		onFocusChange,
		onMenuOpenChange,
		onPasteFiles,
  }, forwardedRef) {
    const { labels: snippetTagLabels } = useResourceTags('snippet');
    const { labels: componentTagLabels } = useResourceTags('component');
    const shortcutBindings = useShortcutStore(state => state.bindings);
    const colorMode = useAppearanceStore(state => state.colorMode);
    const editorRef = useRef<HTMLDivElement>(null);
    const menuRef = useRef<HTMLDivElement>(null);
    const composingRef = useRef(false);
    const dismissedRef = useRef('');
    const [trigger, setTrigger] = useState<ComposerTrigger | null>(null);
    const triggerRef = useRef<ComposerTrigger | null>(null);
    const [activeIndex, setActiveIndex] = useState(0);
    const [summaryCol, setSummaryCol] = useState(0);
    const [summaryRow, setSummaryRow] = useState(0);
    const [commandLevel, setCommandLevel] = useState<CommandMenuLevel>('root');
    const rootCommandViewRef = useRef({ activeIndex: 0, scrollTop: 0 });
    const pendingRootScrollTopRef = useRef<number | null>(null);
		useEffect(() => {
			onMenuOpenChange?.(Boolean(trigger));
			return () => onMenuOpenChange?.(false);
		}, [onMenuOpenChange, trigger]);
    const snippets = useSnippetStore((state) => state.snippets);
    const version = useSnippetStore((state) => state.version);
    const loadSnippets = useSnippetStore((state) => state.load);
    const components = useComponentStore((state) => state.components);
    const componentVersion = useComponentStore((state) => state.version);
    const loadComponents = useComponentStore((state) => state.load);
    useEffect(() => { void loadComponents().catch(() => undefined); }, [loadComponents]);
    const savedRange = useRef<Range | null>(null);
    const isSummary = trigger?.kind === 'summary';
    const snippetCandidates = trigger && (trigger.kind === 'snippet' || isSummary) ? matchSnippets(snippets, trigger.query, snippetTagLabels) : [];
    const componentCandidates = allowInlineReferences && trigger && (trigger.kind === 'component' || isSummary) ? matchComponents(components, trigger.query, componentTagLabels) : [];
    const pageCandidates = trigger && (trigger.kind === 'page' || isSummary) ? matchPages(pages, trigger.query) : [];
    const commandCandidates = trigger?.kind === 'command' ? matchSlashCommands(slashCommands, trigger.query) : [];
    const submenuOptions = { mode: modeOptions, model: modelOptions, target: targetOptions, skill: skillOptions, theme: themeOptions };
    const commandOptions = commandLevel === 'root' ? [] : submenuOptions[commandLevel];
    const commandMenuTitle = { root: '命令', mode: '选择模式', model: '选择模型', target: '选择目标', skill: '选择技能', theme: '选择主题' }[commandLevel];
    useEffect(() => {
      if (trigger?.kind !== 'command' || commandLevel !== 'theme') return;
      setActiveIndex((current) => {
        if (themeOptions[current] && !themeOptions[current].disabled) return current;
        const selected = themeOptions.findIndex((option) => option.selected && !option.disabled);
        return selected >= 0 ? selected : themeOptions.findIndex((option) => !option.disabled);
      });
    }, [commandLevel, themeOptions, trigger?.kind]);
    // 汇总面板三列（页面 · 组件 · 短语），列内候选沿用各自匹配规则
    const summaryColumns = [pageCandidates, componentCandidates, snippetCandidates];
    const clampSummaryRow = useCallback(
      (length: number) => (length ? Math.max(0, Math.min(summaryRow, length - 1)) : -1),
      [summaryRow],
    );
    const activeSummaryRow = clampSummaryRow(summaryColumns[summaryCol].length);
    const candidateCount = trigger?.kind === 'command'
      ? commandLevel === 'root' ? commandCandidates.length : commandOptions.length
      : trigger?.kind === 'component'
      ? componentCandidates.length
      : trigger?.kind === 'page'
        ? pageCandidates.length
        : snippetCandidates.length;
    const commandCandidateDisabled = commandLevel === 'root'
      ? commandCandidates.map((command) => command.disabled)
      : commandOptions.map((option) => Boolean(option.disabled));
    const hasConfiguredCandidates = trigger?.kind === 'command'
      ? commandLevel === 'root' || commandOptions.length > 0
      : trigger?.kind === 'component'
      ? components.some((component) => component.enabled)
      : trigger?.kind === 'page'
        ? pages.length > 0
        : snippets.some((snippet) => snippet.enabled);

    const updateTrigger = useCallback(() => {
      const editor = editorRef.current;
      if (!editor || disabled || readOnly || composingRef.current || document.activeElement !== editor) {
        triggerRef.current = null;
        setTrigger((current) => current === null ? current : null);
        return;
      }
      const offset = caretOffset(editor);
      if (offset == null) {
        triggerRef.current = null;
        setTrigger((current) => current === null ? current : null);
        return;
      }
      const text = serializeComposerText(editor);
      const snippetTrigger = findSnippetTrigger(text, offset, shortcutBindings['trigger.snippet'].trigger);
      const componentTrigger = allowInlineReferences && findComponentTrigger(text, offset, shortcutBindings['trigger.component'].trigger);
      const pageTrigger = allowInlineReferences && findPageTrigger(text, offset, shortcutBindings['trigger.page'].trigger);
      const summaryTrigger = findSummaryTrigger(text, offset, shortcutBindings['trigger.summary'].trigger);
      const commandTrigger = findCommandTrigger(text, offset, shortcutBindings['trigger.command'].trigger);
      const next: ComposerTrigger | null = commandTrigger
        ? { ...commandTrigger, kind: 'command' }
        : snippetTrigger
          ? { ...snippetTrigger, kind: 'snippet' }
          : componentTrigger
          ? { ...componentTrigger, kind: 'component' }
          : pageTrigger
            ? { ...pageTrigger, kind: 'page' }
            : summaryTrigger
              ? { ...summaryTrigger, kind: 'summary' }
              : null;
      const signature = next ? `${next.kind}:${next.start}:${next.end}:${next.query}` : '';
      if (!next || dismissedRef.current === signature) {
        triggerRef.current = null;
        setTrigger((current) => current === null ? current : null);
        return;
      }
      const current = triggerRef.current;
      const currentSignature = current
        ? `${current.kind}:${current.start}:${current.end}:${current.query}`
        : '';
      if (currentSignature === signature) return;
      setActiveIndex(0);
      if (next.kind === 'command' && current?.kind !== 'command') {
        setCommandLevel('root');
        pendingRootScrollTopRef.current = null;
      }
      // 首次进入汇总面板：高亮第一个非空列的首项
      if (next.kind === 'summary' && current?.kind !== 'summary') {
        const cols = [
          matchPages(pages, next.query).length,
          allowInlineReferences ? matchComponents(components, next.query, componentTagLabels).length : 0,
          matchSnippets(snippets, next.query, snippetTagLabels).length,
        ];
        const firstNonEmpty = cols.findIndex((length) => length > 0);
        setSummaryCol(firstNonEmpty < 0 ? 0 : firstNonEmpty);
        setSummaryRow(0);
      }
      triggerRef.current = next;
      setTrigger(next);
    }, [allowInlineReferences, components, componentTagLabels, disabled, pages, snippets, snippetTagLabels, readOnly, shortcutBindings]);

    useEffect(() => {
      triggerRef.current = trigger;
    }, [trigger]);

    const syncValue = useCallback(() => {
      const editor = editorRef.current;
      if (!editor) return;
      const next = serializeSubmitText(editor);
      editor.dataset.empty = String(next.length === 0);
      onChange(next);
    }, [onChange]);

    const applyReference = useCallback((reference: InlineReference, trigger: ComposerTrigger | null) => {
      const editor = editorRef.current;
      if (!editor || disabled || readOnly || !allowInlineReferences || composingRef.current) return;
      const limit = reference.type === 'component' ? MAX_COMPONENT_MENTIONS
        : reference.type === 'slide' ? MAX_PAGE_MENTIONS : skillSelectionLimit;
      const fragments = Array.from(editor.querySelectorAll<HTMLElement>('[data-reference-type="' + reference.type + '"]'));
      const ids = new Set(fragments.map(node => node.dataset.referenceId));
      if (limit && ids.size >= limit && !ids.has(reference.id)) {
        showGlobalWarning('该类型最多引用 ' + limit + ' 项');
        return;
      }
      const selection = window.getSelection();
      const current = selection?.rangeCount ? selection.getRangeAt(0) : null;
      const previous = current && editor.contains(current.commonAncestorContainer) ? current : savedRange.current;
      const range = document.createRange();
      if (trigger) {
        const start = pointAtOffset(editor, trigger.start);
        const end = pointAtOffset(editor, trigger.end);
        range.setStart(start.node, start.offset);
        range.setEnd(end.node, end.offset);
      } else if (previous && editor.contains(previous.commonAncestorContainer)) {
        range.setStart(previous.startContainer, previous.startOffset);
        range.collapse(true);
      } else {
        range.selectNodeContents(editor);
        range.collapse(false);
      }
      // 技能菜单允许连续多选，保留命令和光标，完成选择时再删除命令。
      const keepCommand = trigger?.kind === 'command';
      const caret = range.cloneRange();
      if (reference.type === 'skill' && ids.has(reference.id)) {
        fragments.filter(node => node.dataset.referenceId === reference.id).forEach(node => {
          const space = node.nextSibling;
          if (space instanceof Text && space.data.startsWith(' ')) space.deleteData(0, 1);
          node.remove();
        });
      } else {
        if (keepCommand) range.collapse(true);
        else range.deleteContents();
        const space = document.createTextNode(' ');
        range.insertNode(space);
        range.insertNode(referenceNode(reference, referenceLabels));
        if (!keepCommand) caret.setStartAfter(space);
      }
      caret.collapse(!keepCommand);
      editor.normalize();
      editor.focus({ preventScroll: true });
      selection?.removeAllRanges();
      selection?.addRange(caret);
      savedRange.current = caret.cloneRange();
      dismissedRef.current = '';
      if (keepCommand) updateTrigger();
      else setTrigger(null);
      syncValue();
    }, [allowInlineReferences, disabled, readOnly, referenceLabels, skillSelectionLimit, syncValue, updateTrigger]);

    useImperativeHandle(forwardedRef, () => ({
      getPlainText: () => editorRef.current ? serializeComposerText(editorRef.current) : '',
      getSubmitText: () => editorRef.current ? serializeSubmitText(editorRef.current) : '',
      toggleSkill: id => applyReference({ type: 'skill', id }, null),
      setInstruction: (nextValue) => {
        const editor = editorRef.current;
        if (!editor) return;
        savedRange.current = null;
        setInstructionContent(editor, nextValue, referenceLabels);
        setTrigger(null);
      },
      insertSuggestion: (nextValue) => {
        const editor = editorRef.current;
        if (!editor || disabled || readOnly || composingRef.current) return;
        editor.focus({ preventScroll: true });
        const selection = window.getSelection();
        if (!selection) return;
        const range = document.createRange();
        range.selectNodeContents(editor);
        selection.removeAllRanges();
        selection.addRange(range);
        // Use a native editing transaction so Undo/Redo includes the suggestion.
        document.execCommand('insertText', false, nextValue);
        dismissedRef.current = '';
        setTrigger(null);
        syncValue();
      },
      selectTemplatePlaceholder: (tokens, direction = 'first') => {
        const editor = editorRef.current;
        return Boolean(editor && !disabled && !readOnly && !composingRef.current
          && selectTemplatePlaceholder(editor, tokens, direction));
      },
      focusEnd: () => {
        const editor = editorRef.current;
        if (!editor || disabled || readOnly) return;
        editor.focus();
        placeCaret(editor, serializeComposerText(editor).length);
      },
    }), [disabled, readOnly, applyReference, referenceLabels, syncValue]);

    useEffect(() => {
      const editor = editorRef.current;
      if (!editor || serializeSubmitText(editor) === value) return;
      savedRange.current = null;
      setInstructionContent(editor, value, referenceLabels);
      setTrigger(null);
    }, [value, referenceLabels]);

    useEffect(() => {
      const selectionChanged = () => updateTrigger();
      document.addEventListener('selectionchange', selectionChanged);
      return () => document.removeEventListener('selectionchange', selectionChanged);
    }, [updateTrigger]);

    useEffect(() => {
      updateTrigger();
    }, [componentVersion, updateTrigger, version]);

    useEffect(() => {
      const editor = editorRef.current;
      if (!editor) return;
      editor.querySelectorAll<HTMLElement>('[data-reference-type]').forEach(fragment => {
        updateReferenceLabel(fragment, referenceLabels);
      });
    }, [referenceLabels]);

    useLayoutEffect(() => {
      if (isSummary) {
        menuRef.current?.querySelector<HTMLElement>(`[data-summary-cell="${summaryCol}:${activeSummaryRow}"]`)
          ?.scrollIntoView({ block: 'nearest' });
        return;
      }
      if (trigger?.kind === 'command' && commandLevel === 'root' && pendingRootScrollTopRef.current !== null) {
        const scrollArea = menuRef.current?.querySelector<HTMLElement>('[data-command-scroll]');
        if (scrollArea) scrollArea.scrollTop = pendingRootScrollTopRef.current;
        pendingRootScrollTopRef.current = null;
        return;
      }
      const candidate = menuRef.current?.querySelector<HTMLElement>(`[data-candidate-index="${activeIndex}"]`);
      const heading = candidate?.previousElementSibling;
      const scrollTarget = trigger?.kind === 'command' && commandLevel === 'root'
        && heading instanceof HTMLElement && heading.hasAttribute('data-command-group-heading')
        ? heading : candidate;
      scrollTarget?.scrollIntoView({ block: 'nearest' });
    }, [activeIndex, activeSummaryRow, commandLevel, isSummary, summaryCol, trigger?.kind]);

    const applySnippet = (snippet: AssetDetail) => {
      const editor = editorRef.current;
      if (!editor || !trigger) return;
      const start = pointAtOffset(editor, trigger.start);
      const end = pointAtOffset(editor, trigger.end);
      const range = document.createRange();
      range.setStart(start.node, start.offset);
      range.setEnd(end.node, end.offset);
      range.deleteContents();
      const snippetFragment = document.createElement('span');
      snippetFragment.className = 'composer-snippet-fragment';
      snippetFragment.dataset.snippetId = snippet.id;
      snippetFragment.textContent = snippet.content;
      const space = document.createTextNode(' ');
      range.insertNode(space);
      range.insertNode(snippetFragment);
      editor.normalize();
      const selection = window.getSelection();
      const next = document.createRange();
      next.setStartAfter(space);
      next.collapse(true);
      selection?.removeAllRanges();
      selection?.addRange(next);
      dismissedRef.current = '';
      setTrigger(null);
      syncValue();
      editor.focus();
    };

    const applyComponent = (component: AssetInfo) => applyReference({ type: 'component', id: component.id }, trigger);
    const applyPage = (page: PageMentionCandidate) => applyReference({ type: 'slide', id: page.slideId }, trigger);

    const clearCommandTrigger = () => {
      const editor = editorRef.current;
      if (!editor || !trigger || trigger.kind !== 'command') return false;
      const start = pointAtOffset(editor, trigger.start);
      const end = pointAtOffset(editor, trigger.end);
      const range = document.createRange();
      range.setStart(start.node, start.offset);
      range.setEnd(end.node, end.offset);
      range.deleteContents();
      range.collapse(true);
      editor.normalize();
      const selection = window.getSelection();
      selection?.removeAllRanges();
      selection?.addRange(range);
      dismissedRef.current = '';
      setTrigger(null);
      setCommandLevel('root');
      syncValue();
      editor.focus();
      return true;
    };

    const applyCommand = (command: ResolvedSlashCommand) => {
      if (command.disabled) return;
      if (command.submenu) {
        rootCommandViewRef.current = {
          activeIndex: commandCandidates.indexOf(command),
          scrollTop: menuRef.current?.querySelector<HTMLElement>('[data-command-scroll]')?.scrollTop ?? 0,
        };
        const options = submenuOptions[command.submenu];
        setCommandLevel(command.submenu);
        setActiveIndex(options.findIndex((option) => !option.disabled));
        if (command.submenu === 'theme') onThemeMenuOpen?.();
        return;
      }
      if (clearCommandTrigger()) onSlashCommand?.(command.id);
    };

    const returnToRootCommands = () => {
      pendingRootScrollTopRef.current = rootCommandViewRef.current.scrollTop;
      setCommandLevel('root');
      setActiveIndex(rootCommandViewRef.current.activeIndex);
    };

    const applyCommandOption = (option: SlashMenuOption) => {
      if (option.disabled) return;
      if (commandLevel === 'skill') {
        applyReference({ type: 'skill', id: option.id }, trigger);
        return;
      }
      if (!clearCommandTrigger()) return;
      if (commandLevel === 'mode') onModeOption?.(option.id);
      else if (commandLevel === 'model') onModelOption?.(option.id);
      else if (commandLevel === 'theme') onThemeOption?.(option.id);
      else onTargetOption?.(option.id);
    };

    // 汇总面板选中：按当前列分派到对应的插入逻辑
    const applySummaryActive = () => {
      const column = summaryColumns[summaryCol];
      const row = clampSummaryRow(column.length);
      if (row < 0) return; // 空列：Enter 无效
      const kind = SUMMARY_COLUMNS[summaryCol].kind;
      if (kind === 'page') applyPage(column[row] as PageMentionCandidate);
      else if (kind === 'component') applyComponent(column[row] as AssetInfo);
      else applySnippet(column[row] as AssetDetail);
    };

    const handleInput = (_event: FormEvent<HTMLDivElement>) => {
      dismissedRef.current = '';
      syncValue();
      requestAnimationFrame(updateTrigger);
    };

    const handleEditorKeyDown = (event: KeyboardEvent<HTMLDivElement>) => {
      if (!trigger && event.key === 'Tab' && !event.nativeEvent.isComposing && !composingRef.current
        && editorRef.current && !disabled && !readOnly
        && selectTemplatePlaceholder(editorRef.current, templateTokens, event.shiftKey ? 'previous' : 'next')) {
        event.preventDefault();
        return;
      }
      if (trigger?.kind === 'command' && commandLevel === 'skill' && event.key === 'Tab'
        && !event.nativeEvent.isComposing && !composingRef.current) {
        event.preventDefault();
        clearCommandTrigger();
        return;
      }
      if (matchesShortcut(event.nativeEvent, shortcutBindings['composer.submit'])) {
        onKeyDown(event);
        return;
      }
      if (trigger && !event.nativeEvent.isComposing && !composingRef.current) {
        if (trigger.kind === 'command' && ['ArrowUp', 'ArrowDown', 'Enter', 'Escape'].includes(event.key)) {
          const result = navigateCommandMenu(
            commandLevel,
            activeIndex,
            event.key as 'ArrowUp' | 'ArrowDown' | 'Enter' | 'Escape',
            commandCandidateDisabled,
          );
          event.preventDefault();
          if (result.action === 'close') {
            dismissedRef.current = `${trigger.kind}:${trigger.start}:${trigger.end}:${trigger.query}`;
            setTrigger(null);
            return;
          }
          if (result.level !== commandLevel) {
            if (result.level === 'root') returnToRootCommands();
            else {
              setCommandLevel(result.level);
              setActiveIndex(result.activeIndex);
            }
            return;
          }
          if (result.action === 'select') {
            if (commandLevel === 'root') {
              const command = commandCandidates[activeIndex];
              if (command) applyCommand(command);
            } else {
              const option = commandOptions[activeIndex];
              if (option) applyCommandOption(option);
            }
            return;
          }
          setActiveIndex(result.activeIndex);
          return;
        }
        if (trigger.kind === 'summary') {
          if (event.key === 'ArrowLeft' || event.key === 'ArrowRight') {
            event.preventDefault();
            const direction = event.key === 'ArrowRight' ? 1 : -1;
            setSummaryCol((current) => (current + direction + 3) % 3); // 跨列环绕；空列也可落位
            return;
          }
          if (event.key === 'ArrowDown' || event.key === 'ArrowUp') {
            event.preventDefault();
            const length = summaryColumns[summaryCol].length;
            if (length > 0) {
              const direction = event.key === 'ArrowDown' ? 1 : -1;
              const current = clampSummaryRow(length);
              setSummaryRow((current + direction + length) % length); // 列内环绕
            }
            return;
          }
          if (event.key === 'Enter' && !(event.metaKey || event.ctrlKey)) {
            const column = summaryColumns[summaryCol];
            if (clampSummaryRow(column.length) < 0) {
              onKeyDown(event);
              return;
            }
            event.preventDefault();
            applySummaryActive();
            return;
          }
          if (event.key === 'Escape') {
            event.preventDefault();
            dismissedRef.current = `${trigger.kind}:${trigger.start}:${trigger.end}:${trigger.query}`;
            setTrigger(null);
            return;
          }
          onKeyDown(event);
          return;
        }
        if ((event.key === 'ArrowDown' || event.key === 'ArrowUp') && candidateCount > 0) {
          event.preventDefault();
          const direction = event.key === 'ArrowDown' ? 1 : -1;
          setActiveIndex((current) => (current + direction + candidateCount) % candidateCount);
          return;
        }
        if (event.key === 'Enter' && !(event.metaKey || event.ctrlKey)) {
          const candidate = trigger.kind === 'component'
            ? componentCandidates[activeIndex]
            : trigger.kind === 'page'
              ? pageCandidates[activeIndex]
              : snippetCandidates[activeIndex];
          if (!candidate) {
            onKeyDown(event);
            return;
          }
          event.preventDefault();
          if (trigger.kind === 'component') applyComponent(candidate as AssetInfo);
          else if (trigger.kind === 'page') applyPage(candidate as PageMentionCandidate);
          else applySnippet(candidate as AssetDetail);
          return;
        }
        if (event.key === 'Escape') {
          event.preventDefault();
          dismissedRef.current = `${trigger.kind}:${trigger.start}:${trigger.end}:${trigger.query}`;
          setTrigger(null);
          return;
        }
      }
      onKeyDown(event);
    };

    const handlePaste = (event: ClipboardEvent<HTMLDivElement>) => {
		const files = Array.from(event.clipboardData.items)
			.filter((item) => item.kind === 'file')
			.map((item) => item.getAsFile())
			.filter((file): file is File => file !== null);
		if (files.length > 0) onPasteFiles?.(files);
      event.preventDefault();
      insertPlainText(event.currentTarget, event.clipboardData.getData('text/plain'));
      syncValue();
      requestAnimationFrame(updateTrigger);
    };

    const summaryCellData = (colIndex: number, item: PageMentionCandidate | AssetInfo | AssetDetail) => {
      const kind = SUMMARY_COLUMNS[colIndex].kind;
      if (kind === 'page') {
        const page = item as PageMentionCandidate;
        return { key: page.slideId, name: pageDisplayName(page), desc: page.keyMessage.trim() };
      }
      if (kind === 'component') {
        const component = item as AssetInfo;
        return { key: component.id, name: component.name, desc: component.description };
      }
      const snippet = item as AssetDetail;
      return { key: snippet.id, name: snippet.name, desc: snippet.description };
    };

    const summaryColumnEmptyText = (colIndex: number) => {
      const kind = SUMMARY_COLUMNS[colIndex].kind;
      const configured = kind === 'component'
        ? components.some((component) => component.enabled)
        : kind === 'page'
          ? pages.length > 0
          : snippets.some((snippet) => snippet.enabled);
      if (!configured) return '暂无配置';
      return kind === 'component' ? '没有匹配的组件' : kind === 'page' ? '没有匹配的页面' : '没有匹配的短语';
    };

    const SummaryColumnIcon = ({ colIndex }: { colIndex: number }) => {
      const kind = SUMMARY_COLUMNS[colIndex].kind;
      const Icon = kind === 'page' ? GalleryThumbnails : kind === 'component' ? ComponentIcon : NotebookText;
      return <Icon className="h-[15px] w-[15px]" strokeWidth={1.75} />;
    };

    const CommandIcon = ({ id }: { id: SlashCommandId }) => {
      const Icon = {
        create: Hammer,
        plan: ListChecks,
        ask: MessageCircleQuestion,
        chat: MessagesSquare,
        handoff: Handshake,
        compact: Gauge,
        commit: GitCommitHorizontal,
        polish: Sparkles,
        rename: Signature,
        suggest: Lightbulb,
        mode: Layers,
        model: Cpu,
        target: Crosshair,
        file: Paperclip,
        skill: BookOpenText,
        theme: Palette,
        appearance: colorMode === 'dark' ? Sun : Moon,
        play: MonitorPlay,
        export: Download,
        setting: Settings,
        repo: Archive,
        home: House,
      }[id];
      return <Icon className="h-[15px] w-[15px]" strokeWidth={1.75} />;
    };

    const menus = (
      <>
        {trigger && trigger.kind === 'summary' && (
          <div
            ref={menuRef} data-composer-menu="true"
            className="absolute bottom-[calc(100%+8px)] left-0 right-0 z-30 grid grid-cols-3 overflow-hidden rounded-lg border border-border-strong bg-surface shadow-overlay"
            role="grid"
            aria-label="汇总检索候选"
          >
            {SUMMARY_COLUMNS.map((column, colIndex) => {
              const items = summaryColumns[colIndex];
              const active = colIndex === summaryCol;
              const activeRow = active ? clampSummaryRow(items.length) : -1;
              return (
                <div
                  key={column.kind}
                  role="columnheader"
                  className={`flex h-[248px] min-w-0 flex-col ${colIndex > 0 ? 'border-l border-border' : ''}`}
                >
                  <div className={`flex shrink-0 items-center gap-1.5 border-b px-2.5 pb-1.5 pt-2 text-[11px] font-semibold ${
                    active ? 'border-border bg-hover text-text-900' : 'border-panel-muted text-text-400'
                  }`}>
                    {column.label}
                    <span className={`ml-auto min-w-[18px] rounded-full px-1.5 text-center font-mono text-[10.5px] ${
                      active ? 'bg-hover text-text-900' : 'bg-panel-muted text-text-600'
                    }`}>
                      {items.length}
                    </span>
                  </div>
                  <div className="scrollbar-none min-h-0 flex-1 overflow-y-auto p-1">
                    {items.length === 0 ? (
                      <div className="grid h-full place-items-center px-2 text-center text-[11.5px] leading-6 text-text-400">
                        {summaryColumnEmptyText(colIndex)}
                      </div>
                    ) : items.map((item, rowIndex) => {
                      const cell = summaryCellData(colIndex, item);
                      const isActiveCell = colIndex === summaryCol && rowIndex === activeRow;
                      return (
                        <button
                          key={cell.key}
                          type="button"
                          role="gridcell"
                          aria-selected={isActiveCell}
                          data-summary-cell={`${colIndex}:${rowIndex}`}
                          onMouseDown={(event) => {
                            event.preventDefault();
                            if (column.kind === 'page') applyPage(item as PageMentionCandidate);
                            else if (column.kind === 'component') applyComponent(item as AssetInfo);
                            else applySnippet(item as AssetDetail);
                          }}
                          className={`grid w-full grid-cols-[20px_minmax(0,1fr)] items-center gap-2 rounded-md px-2 py-1.5 text-left ${
                            isActiveCell ? 'ui-highlighted' : ''
                          }`}
                        >
                          <span className="grid h-6 w-5 place-items-center text-accent" aria-hidden="true">
                            <SummaryColumnIcon colIndex={colIndex} />
                          </span>
                          <span className="flex min-w-0 flex-col gap-0.5">
                            <span className="min-w-0 truncate text-xs font-medium text-text-900">{cell.name}</span>
                            {cell.desc && (
                              <span className="min-w-0 truncate text-[11px] font-normal leading-4 text-text-400" title={cell.desc}>
                                {cell.desc}
                              </span>
                            )}
                          </span>
                        </button>
                      );
                    })}
                  </div>
                </div>
              );
            })}
          </div>
        )}
        {trigger && trigger.kind === 'command' && (
          <div
            ref={menuRef} data-composer-menu="true"
            className="absolute bottom-[calc(100%+8px)] left-0 right-0 z-30 flex max-h-[286px] flex-col overflow-hidden rounded-lg border border-border-strong bg-surface p-1 shadow-overlay"
            role="listbox"
            aria-label={commandMenuTitle}
            aria-multiselectable={commandLevel === 'skill' || undefined}
          >
            {commandLevel !== 'root' && (
              <button
                type="button"
                onMouseDown={(event) => {
                  event.preventDefault();
                  returnToRootCommands();
                }}
                className="flex h-8 shrink-0 items-center gap-1.5 border-b border-border px-2 text-left text-xs font-medium text-text-700 ui-interactive"
              >
                <ArrowLeft className="h-3.5 w-3.5" strokeWidth={1.75} />
                {commandMenuTitle}
              </button>
            )}
            <div data-command-scroll className="scrollbar-none min-h-0 flex-1 overflow-y-auto">
              {candidateCount === 0 ? (
                <div className="grid h-24 place-items-center px-3 text-xs text-text-400">
                  {commandLevel === 'root' ? '无匹配命令' : commandLevel === 'skill' ? '暂无可用技能' : commandLevel === 'theme' ? themeEmptyText : '暂无可用选项'}
                </div>
              ) : commandLevel === 'root' ? (
                (['命令', '配置', '操作'] as const).map((group) => {
                  const groupCommands = commandCandidates.filter((command) => command.group === group);
                  if (groupCommands.length === 0) return null;
                  return (
                    <div key={group}>
                      <div data-command-group-heading className="px-2 pb-1 pt-2 text-[10px] font-semibold text-text-400">{group}</div>
                      {groupCommands.map((command) => {
                        const index = commandCandidates.indexOf(command);
                        const active = index === activeIndex;
                        return (
                          <button
                            key={command.id}
                            type="button"
                            role="option"
                            aria-label={command.ariaLabel}
                            aria-selected={active}
                            aria-disabled={command.disabled}
                            data-candidate-index={index}
                            onMouseDown={(event) => {
                              event.preventDefault();
                              applyCommand(command);
                            }}
                            className={`${commandMenuRowClass} ${
                              command.disabled
                                ? 'cursor-not-allowed text-text-400 opacity-55'
                                : active
                                  ? 'ui-highlighted'
                                  : 'text-text-700 ui-interactive'
                            }`}
                          >
                            <span className={command.disabled ? 'text-text-400' : 'text-accent'} aria-hidden="true">
                              <CommandIcon id={command.id} />
                            </span>
                            <span className="flex min-w-0 items-baseline gap-2">
                              <span className="shrink-0 font-mono text-xs font-medium">{command.name}</span>
                              <span className="min-w-0 flex-1 truncate text-[11px] font-normal text-text-400">
                                {command.disabledReason ?? command.description}
                              </span>
                            </span>
                            {command.submenu && <ChevronRight className="h-3.5 w-3.5 text-text-400" strokeWidth={1.75} />}
                          </button>
                        );
                      })}
                    </div>
                  );
                })
              ) : commandOptions.map((option, index) => {
                const OptionIcon = option.icon ?? (commandLevel === 'mode' ? Layers
                  : commandLevel === 'target' ? Crosshair
                    : commandLevel === 'skill' ? BookOpenText
                      : commandLevel === 'theme' ? Palette : Cpu);
                return (
                  <button
                    key={option.id}
                    type="button"
                    role="option"
                    aria-selected={commandLevel === 'skill' ? Boolean(option.selected) : activeIndex === index}
                    aria-disabled={option.disabled}
                    data-candidate-index={index}
                    title={option.description ? `${option.label} · ${option.description}` : option.label}
                    onMouseDown={(event) => {
                      event.preventDefault();
                      applyCommandOption(option);
                    }}
                    className={`${commandMenuRowClass} ${
                      option.disabled
                        ? 'cursor-not-allowed text-text-400 opacity-55'
                        : activeIndex === index
                          ? 'ui-highlighted'
                          : 'text-text-700 ui-interactive'
                    } ${commandLevel === 'skill' && option.selected ? 'ui-selected' : ''}`}
                  >
                    <span className={option.disabled ? 'text-text-400' : 'text-accent'} aria-hidden="true">
                      {commandLevel === 'model'
                        ? <ModelProviderIcon provider={option.provider} className="h-[15px] w-[15px] object-contain" size={15} />
                        : <OptionIcon className="h-[15px] w-[15px]" strokeWidth={1.75} />}
                    </span>
                    <span className="flex min-w-0 items-baseline gap-2">
                      <span className={`truncate text-xs ${option.selected ? 'font-semibold' : 'font-medium'} ${option.description ? 'max-w-[55%] shrink-0' : 'min-w-0'}`}>{option.label}</span>
                      {option.description && (
                        <span className="min-w-0 flex-1 truncate text-[11px] font-normal text-text-400">{option.description}</span>
                      )}
                    </span>
                    {option.selected && <Check className="h-3.5 w-3.5 text-accent" strokeWidth={2} />}
                  </button>
                );
              })}
            </div>
            {commandLevel === 'skill' && (
              <div className="flex shrink-0 items-center justify-between gap-2 border-t border-border px-2 py-1 text-[11px] text-text-400">
                <span>已选 {skillOptions.filter((option) => option.selected).length} 个{skillSelectionLimit ? `，最多 ${skillSelectionLimit} 个` : ''}</span>
                <button
                  type="button"
                  title="完成选择（Tab）"
                  onMouseDown={(event) => { event.preventDefault(); clearCommandTrigger(); }}
                  className="rounded-md px-2 py-1 text-xs text-text-700 ui-interactive"
                >完成</button>
              </div>
            )}
          </div>
        )}
        {trigger && trigger.kind !== 'summary' && trigger.kind !== 'command' && (
          <div
            ref={menuRef} data-composer-menu="true"
            className="absolute bottom-[calc(100%+8px)] left-0 right-0 z-30 flex h-[230px] flex-col overflow-hidden rounded-lg border border-border-strong bg-surface p-1 shadow-overlay"
            role="listbox"
            aria-label={trigger.kind === 'component' ? '组件候选' : trigger.kind === 'page' ? '页面候选' : '短语候选'}
          >
            <div className="shrink-0 px-2 pb-1 pt-1.5 text-[11px] font-semibold text-text-400">
              {trigger.kind === 'component'
                ? '组件'
                : trigger.kind === 'page'
                  ? '页面'
                  : '短语'}
            </div>
            <div className="scrollbar-none min-h-0 flex-1 overflow-y-auto">
              {candidateCount === 0 ? (
                <div className="grid h-full place-items-center px-3 text-xs text-text-400">
                  {!hasConfiguredCandidates
                    ? '暂无配置'
                    : trigger.kind === 'component'
                      ? '没有匹配的组件'
                      : trigger.kind === 'page'
                        ? '没有匹配的页面'
                        : '没有匹配的短语'}
                </div>
              ) : trigger.kind === 'component' ? componentCandidates.map((component, index) => (
              <button
                key={component.id}
                type="button"
                role="option"
                aria-selected={activeIndex === index}
                data-component-option={component.id}
                data-candidate-index={index}
                onMouseDown={(event) => {
                  event.preventDefault();
                  applyComponent(component);
                }}
                className={`grid min-h-[42px] w-full grid-cols-[20px_minmax(0,1fr)] items-center gap-1 rounded-md px-2 py-1.5 text-left ${
                  activeIndex === index ? 'ui-highlighted' : ''
                }`}
              >
                <span className="grid h-6 w-5 place-items-center text-accent" aria-hidden="true">
                  <ComponentIcon className="h-[15px] w-[15px]" strokeWidth={1.75} />
                </span>
                <span className="flex min-w-0 items-baseline gap-1.5">
                  <span className="max-w-[48%] truncate text-xs font-medium text-text-900">{component.name}</span>
                  <span className="min-w-0 flex-1 truncate text-[11px] font-normal leading-4 text-text-600">{component.description}</span>
                </span>
              </button>
            )) : trigger.kind === 'page' ? pageCandidates.map((page, index) => {
              const status = pageStatus(page);
              return (
                <button
                  key={page.slideId}
                  type="button"
                  role="option"
                  aria-selected={activeIndex === index}
                  data-page-option={page.slideId}
                  data-candidate-index={index}
                  onMouseDown={(event) => {
                    event.preventDefault();
                    applyPage(page);
                  }}
                  className={`grid min-h-[50px] w-full grid-cols-[20px_minmax(0,1fr)] items-center gap-1 rounded-md px-2 py-1.5 text-left ${
                    activeIndex === index ? 'ui-highlighted' : ''
                  }`}
                >
                  <span className="grid h-6 w-5 place-items-center text-accent" aria-hidden="true">
                    <GalleryThumbnails className="h-[15px] w-[15px]" strokeWidth={1.75} />
                  </span>
                  <span className="flex min-w-0 flex-col gap-0.5">
                    <span className="flex min-w-0 items-baseline">
                      <span className="shrink-0 text-xs font-medium text-accent">第 {page.ordinal} 页</span>
                      {page.title.trim() && (
                        <>
                          <span className="mx-1 shrink-0 text-text-400">·</span>
                          <span className="min-w-0 truncate text-xs font-medium text-text-900">{page.title.trim()}</span>
                        </>
                      )}
                      {page.keyMessage.trim() && (
                        <span className="ml-2 min-w-0 flex-1 truncate text-[11px] font-normal text-text-400">
                          {page.keyMessage.trim()}
                        </span>
                      )}
                    </span>
                    <span className="flex min-w-0 items-center gap-2.5 truncate text-[11px] font-normal leading-4 text-text-400">
                      <span className="inline-flex items-center gap-1">
                        <span className={`h-1.5 w-1.5 shrink-0 rounded-full ${status.spec.dot}`} />
                        {status.spec.label}
                      </span>
                      <span className="inline-flex items-center gap-1">
                        <span className={`h-1.5 w-1.5 shrink-0 rounded-full ${status.html.dot}`} />
                        {status.html.label}
                      </span>
                    </span>
                  </span>
                </button>
              );
            }) : snippetCandidates.map((snippet, index) => (
              <button
                key={snippet.id}
                type="button"
                role="option"
                aria-selected={activeIndex === index}
                data-snippet-option={snippet.id}
                data-candidate-index={index}
                onMouseDown={(event) => {
                  event.preventDefault();
                  applySnippet(snippet);
                }}
                className={`grid min-h-[42px] w-full grid-cols-[20px_minmax(0,1fr)] items-center gap-1 rounded-md px-2 py-1.5 text-left ${
                  activeIndex === index ? 'ui-highlighted' : ''
                }`}
              >
                <span className="grid h-6 w-5 place-items-center text-accent" aria-hidden="true">
                  <NotebookText className="h-[15px] w-[15px]" strokeWidth={1.75} />
                </span>
                <span className="flex min-w-0 items-baseline gap-1.5">
                  <span className="max-w-[48%] truncate text-xs font-medium text-text-900">{snippet.name}</span>
                  <span className="min-w-0 flex-1 truncate text-[11px] font-normal leading-4 text-text-600">{snippet.description}</span>
                </span>
              </button>
              ))}
            </div>
          </div>
        )}
      </>
    );

    return (
      <>
        {menuContainer ? createPortal(menus, menuContainer) : menus}
        <div className="composer-input-surface" data-placeholder-overlay={Boolean(placeholderContent)}>
        <div
          ref={editorRef}
          contentEditable={!disabled && !readOnly}
          suppressContentEditableWarning
          role="textbox"
          aria-multiline="true"
          aria-disabled={disabled}
          aria-readonly={readOnly}
          aria-busy={readOnly}
          data-placeholder={placeholder}
          data-empty={String(value.length === 0)}
          spellCheck={false}
          onFocus={() => {
            onFocusChange?.(true);
            void loadSnippets(true).catch(() => undefined);
            void loadComponents(true).catch(() => undefined);
            updateTrigger();
          }}
          onBlur={(event) => {
            const selection = window.getSelection();
            if (selection?.rangeCount && event.currentTarget.contains(selection.getRangeAt(0).commonAncestorContainer)) {
              savedRange.current = selection.getRangeAt(0).cloneRange();
            }
            setTrigger(null);
            onFocusChange?.(false);
          }}
          onInput={handleInput}
          onKeyDown={handleEditorKeyDown}
          onBeforeInput={(event) => {
            if (event.nativeEvent.inputType !== 'insertParagraph' && event.nativeEvent.inputType !== 'insertLineBreak') return;
            event.preventDefault();
            insertPlainText(event.currentTarget, '\n');
            syncValue();
          }}
          onPaste={handlePaste}
          onCompositionStart={() => {
            composingRef.current = true;
            onCompositionChange(true);
            setTrigger(null);
          }}
          onCompositionEnd={() => {
            composingRef.current = false;
            onCompositionChange(false);
            syncValue();
            requestAnimationFrame(updateTrigger);
          }}
          className="composer-prompt-editor min-h-[60px] max-h-32 w-full overflow-y-auto bg-transparent px-4 py-3 text-sm leading-5 text-text-900 caret-accent focus:outline-none focus-visible:outline-none disabled:opacity-50"
        />
        {placeholderContent && (
          <div className="composer-placeholder-layer">{placeholderContent}</div>
        )}
        </div>
      </>
    );
  },
);
