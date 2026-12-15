import React from 'react';
import { assetsApi, type AssetInfo } from '../../api/assets';
import { useComponentStore } from '../../stores/componentStore';
import { useProjectStore } from '../../stores/projectStore';
import { showGlobalError } from '../../stores/toastStore';
import { orderedSlides } from '../deck/selectors';
import { pageDisplayName } from './promptMatching';
import { Bot, PanelRightClose } from 'lucide-react';
import { IconButton } from '../../components/ui/primitives';
import { useUIStore } from '../../stores/uiStore';
import { CommandComposer, type CommandComposerHandle } from './CommandComposer';
import type { StarterTemplate } from './starterTemplates';
import { ThreadTabs } from './ThreadTabs';
import { Timeline } from './Timeline';
import { useRunStore } from '../../stores/runStore';
import { useActiveThreadId, useActiveSession } from './useActiveSession';
import { ContextWindowPanel } from './ContextWindowPanel';
import { PlanIndicator } from './PlanIndicator';
import { SuggestPanel } from './SuggestPanel';
import { RenamePanel } from './RenamePanel';

export const AgentPanel: React.FC = () => {
  const [skills, setSkills] = React.useState<AssetInfo[]>([]);
  const [skillsLoading, setSkillsLoading] = React.useState(true);
  const components = useComponentStore(state => state.components);
  const snapshot = useProjectStore(state => state.activeProjectId ? state.contentByProjectId[state.activeProjectId] : undefined);
  const referenceLabels = React.useMemo(() => {
    const labels = new Map<string, string>();
    skills.forEach(skill => labels.set('skill:' + skill.id, skill.name));
    components.forEach(component => labels.set('component:' + component.id, component.name));
    orderedSlides(snapshot).forEach((slide, index) => {
      labels.set('slide:' + slide.id, pageDisplayName({ ordinal: index + 1, title: slide.title }));
    });
    return labels;
  }, [skills, components, snapshot]);

  React.useEffect(() => {
    let current = true;
    setSkillsLoading(true);
    void assetsApi.list('skill', '')
      .then((response) => {
        if (!current) return;
        setSkills(response.items.filter(skill => skill.enabled));
      })
      .catch(() => {
        if (!current) return;
        setSkills([]);
        showGlobalError('技能列表加载失败，请刷新后重试');
      })
      .finally(() => {
        if (current) setSkillsLoading(false);
      });
    return () => { current = false; };
  }, []);

  const composerRef = React.useRef<CommandComposerHandle>(null);
  const [starterAvailable, setStarterAvailable] = React.useState(false);
  const selectStarter = React.useCallback((template: StarterTemplate) => {
    void composerRef.current?.applyStarterTemplate(template);
  }, []);
  const [panelElement, setPanelElement] = React.useState<HTMLDivElement | null>(null);
  const headerRef = React.useRef<HTMLElement>(null);
  const [openPanel, setOpenPanel] = React.useState<'plan' | 'context' | null>(null);
  const changePlanOpen = React.useCallback((open: boolean) => {
    setOpenPanel((current) => open ? 'plan' : current === 'plan' ? null : current);
  }, []);
  const changeContextOpen = React.useCallback((open: boolean) => {
    setOpenPanel((current) => open ? 'context' : current === 'context' ? null : current);
  }, []);
  const toggleRightPanel = useUIStore((state) => state.toggleRightPanel);
  const threadId = useActiveThreadId();
  const { plan, status, mode } = useActiveSession();
  const clearPlan = useRunStore(state => state.clearPlan);
  const busy = ['creating', 'running', 'waiting', 'recovering', 'canceling'].includes(status);
  const stopped = !busy || mode !== 'create';

  return (
    <div ref={setPanelElement} className="agent-panel relative flex h-full flex-col bg-panel">
      <header ref={headerRef} className="workspace-panel-header flex shrink-0 items-center justify-between">
        <div className="flex items-center text-base font-semibold text-text-900">
          <Bot className="mr-2 h-[18px] w-[18px] text-accent" strokeWidth={1.75} />
          智能体
        </div>
        <div className="relative flex items-center gap-0.5">
          <PlanIndicator
            plan={plan} stopped={stopped} open={openPanel === 'plan'} onOpenChange={changePlanOpen}
            clearDisabled={busy} onClear={threadId ? () => clearPlan(threadId) : undefined}
          />
          <ContextWindowPanel anchorRef={headerRef} open={openPanel === 'context'} onOpenChange={changeContextOpen} />
          <IconButton label="隐藏右侧对话" onClick={toggleRightPanel}>
            <PanelRightClose className="h-[18px] w-[18px]" strokeWidth={1.75} />
          </IconButton>
        </div>
      </header>
      <ThreadTabs />
      <Timeline referenceLabels={referenceLabels} starterAvailable={starterAvailable} onStarterSelect={selectStarter} />
	  <RenamePanel />
	  <SuggestPanel />
      <CommandComposer
        ref={composerRef}
        skills={skills}
        skillsLoading={skillsLoading}
        referenceLabels={referenceLabels}
        menuBoundary={panelElement}
        onStarterAvailabilityChange={setStarterAvailable}
      />
    </div>
  );
};
