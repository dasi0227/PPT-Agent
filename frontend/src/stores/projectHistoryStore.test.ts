import { beforeEach, describe, expect, it } from 'vitest';
import type { HistoryState } from '../api/projectHistory';
import { applyHistoryScene } from './projectHistoryStore';
import { toInputReference, loadProjectComposer, useComposerStore } from './composerStore';

beforeEach(() => { loadProjectComposer(null); localStorage.clear(); useComposerStore.getState().resetForProject(); });
describe('project checkpoint composer scene', () => {
  it('restores full input and keeps subsequent text edits across refresh', () => {
    const rect = { x: 10, y: 10, width: 100, height: 100 };
    const text = '用「skill:skill」把「component:chart」放在「slide:s2」';
    const selection = {
      type: 'dom' as const, selection_id: 'sel_one', marker_no: 3, comment: '缩小标题', slide_id: 's1',
      html_hash: 'hash', html: '<h1>标题</h1>',
      region: { rect, targets: [{ target_id: 'title', tag: 'h1', rect, fingerprint: { tag: 'h1', sibling_index: 0 } }] },
    };
    const state: HistoryState = { revision: '9', scene_revision: '9', checkpoints: [], latest: 'latest', scene: { thread_id: 't', input: {
      text, mode: 'ask', model: 'model', scope: { slide_ids: ['s1', 's2'] },
      references: [selection, { type: 'image', attachment_id: 'img', original_name: 'reference.png' }],
    } } };
    applyHistoryScene('p', state);
    const composer = useComposerStore.getState();
    expect(composer.threadDrafts.t).toBe(text);
    expect(composer.threadReferences.t.map(toInputReference)).toEqual(state.scene!.input!.references);
    expect(composer.nextMarkerByThread.t).toBe(4);
    expect(composer.customSlideIds).toEqual(['s1', 's2']);
    expect(composer.mode).toBe('ask'); expect(composer.modelProfileName).toBe('model');
    expect(composer.restoredInputs.t).toEqual({ scope: state.scene!.input!.scope });
    composer.setThreadDraft('t', 'edited draft');
    loadProjectComposer(null); loadProjectComposer('p'); applyHistoryScene('p', state);
    expect(useComposerStore.getState().threadDrafts.t).toBe('edited draft');
    expect(useComposerStore.getState().restoredInputs.t.scope).toEqual(state.scene!.input!.scope);
    useComposerStore.getState().setScopeSelection('all_pages');
    expect(useComposerStore.getState().restoredInputs.t.scope).toBeUndefined();
  });
});
