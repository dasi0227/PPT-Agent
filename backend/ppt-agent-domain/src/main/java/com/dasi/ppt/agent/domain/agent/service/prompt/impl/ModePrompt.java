package com.dasi.ppt.agent.domain.agent.service.prompt.impl;

import com.dasi.ppt.agent.domain.agent.service.prompt.PromptAssembler;
import com.dasi.ppt.agent.domain.agent.service.run.entity.RunInfo;
import com.dasi.ppt.agent.domain.agent.service.run.entity.RunState;
import com.dasi.ppt.agent.domain.agent.service.run.enumeration.RunMode;
import com.dasi.ppt.agent.domain.asset.model.entity.Asset;
import com.dasi.ppt.agent.domain.shared.entity.Deck;
import com.dasi.ppt.agent.domain.shared.entity.Deck.Slide;
import com.dasi.ppt.agent.domain.shared.entity.Plan;
import com.dasi.ppt.agent.domain.shared.entity.SessionMessage;
import com.dasi.ppt.agent.domain.shared.enumeration.BaselineState;
import com.dasi.ppt.agent.domain.shared.enumeration.FileType;
import com.dasi.ppt.agent.domain.shared.enumeration.MessageType;
import com.dasi.ppt.agent.domain.shared.service.ImageService;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

import java.util.*;

import static com.dasi.ppt.agent.domain.shared.service.PathService.documentName;

@Component
public class ModePrompt extends PromptAssembler<ModePrompt.Input, List<Message>> {

    private final String CORE_AGENT = load("dasi/core/agent.md");
    private final String CORE_REFERENCES = load("dasi/core/references.md");
    private final String CORE_PROTOCOLS = load("dasi/core/protocols.md");
    private final String CORE_CONTRACTS = load("dasi/core/contracts.md");

    private final String PLAYBOOK_TOOL = load("dasi/playbook/tool.md");
    private final String PLAYBOOK_SPEC = load("dasi/playbook/spec.md");
    private final String PLAYBOOK_HTML = load("dasi/playbook/html.md");

    private final String RULE_AUTHORING = load("dasi/rule/authoring.md");
    private final String RULE_STYLING = load("dasi/rule/styling.md");

    private final String REMINDER_BOUNDARIES = load("dasi/reminder/boundaries.md");

    private final Map<RunMode, String> MODES = Map.of(
            RunMode.CHAT, load("dasi/mode/chat.md"),
            RunMode.ASK, load("dasi/mode/ask.md"),
            RunMode.PLAN, load("dasi/mode/plan.md"),
            RunMode.CREATE, load("dasi/mode/create.md"));


    public ModePrompt(ObjectMapper objectMapper, ImageService imageService) {
        super(objectMapper, imageService);
    }

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Input {
        private Deck deck;                          // 文稿文件
        private Plan plan;                          // 执行计划
        private RunState runState;                  // 运行状态
        private List<SessionMessage> history;       // 对话历史
    }

    @Override
    public List<Message> assemble(Input input) {
        List<Message> messages = new ArrayList<>();
        RunState runState = input.getRunState();

        // 1. 组装系统提示词
        RunMode runMode = runState.getRunMode();
        String system = String.join("\n\n",
                "<system_prompt>",
                wrap("core_agent", CORE_AGENT),
                wrap("core_references", CORE_REFERENCES),
                wrap("core_protocols", CORE_PROTOCOLS),
                wrap("core_contracts", CORE_CONTRACTS),
                wrap("playbook_tool", PLAYBOOK_TOOL),
                wrap("playbook_spec", PLAYBOOK_SPEC),
                wrap("playbook_html", PLAYBOOK_HTML),
                wrap("rule_authoring", RULE_AUTHORING),
                wrap("rule_styling", RULE_STYLING),
                wrap("mode_" + runMode.getValue(), MODES.get(runMode)),
                wrap("reminder_constraint_boundaries", REMINDER_BOUNDARIES),
                "</system_prompt>");
        messages.add(SystemMessage.builder().text(system).build());

        // 2. 组装运行时信息
        StringJoiner context = new StringJoiner("\n\n");

        // 2.1 对照本轮已读基准确定全局文件状态
        Deck deck = input.getDeck();
        Map<String, String> readBaselines = runState.getReadBaselines();
        ObjectNode projectState = objectMapper.createObjectNode()
                .put("meta", BaselineState.resolve(deck.getMeta().getHash(), readBaselines.get(documentName(FileType.META))).getValue())
                .put("constraint", BaselineState.resolve(deck.getConstraint().getHash(), readBaselines.get(documentName(FileType.CONSTRAINT))).getValue())
                .put("outline", BaselineState.resolve(deck.getOutline().getHash(), readBaselines.get(documentName(FileType.OUTLINE))).getValue());

        // 2.2 按大纲顺序列出页面授权、文件读取状态和 HTML 渲染状态
        Set<String> authorizedSlideIds = Set.copyOf(runState.getRunScope().getSlideIds());
        ArrayNode slides = projectState.putArray("slides");
        for (Slide slide : deck.getSlides()) {
            String slideId = slide.getSlideId();
            slides.addObject()
                    .put("slide_id", slideId)
                    .put("authorized", authorizedSlideIds.contains(slideId))
                    .put("spec", BaselineState.resolve(slide.getSpec().getHash(), readBaselines.get(documentName(FileType.SPEC, slideId))).getValue())
                    .put("html", BaselineState.resolve(slide.getHtml().getHash(), readBaselines.get(documentName(FileType.HTML, slideId))).getValue())
                    .put("render", BaselineState.resolve(slide.getHtml().getHash(), runState.getRenderBaselines().get(slideId)).getValue());
        }

        // 2.3 拼装本轮资源目录、已激活正文、项目状态与计划
        context.add("<runtime_context>")
                .add(wrap("available_skills", formatAvailableAssets("skill_id", runState.getAvailableSkills())))
                .add(wrap("available_components", formatAvailableAssets("component_id", runState.getAvailableComponents())))
                .add(wrap("active_skills", formatActiveAssets("skill_id", runState.getActiveSkills())))
                .add(wrap("active_components", formatActiveAssets("component_id", runState.getActiveComponents())))
                .add(wrap("project_state", projectState.toString()))
                .add(wrap("file_changes", objectMapper.writeValueAsString(runState.getFileChanges().values())))
                .add(wrap("current_plan", objectMapper.writeValueAsString(input.getPlan())))
                .add("</runtime_context>");

        // 3. 将有效摘要放入运行上下文，保留后续对话的原生角色
        List<SessionMessage> history = input.getHistory();
        for (SessionMessage message : history) {
            if (message.getMessageType() == MessageType.SUMMARY && message.getContextPosition() != null) {
                context.add(wrap("compact_summary", message.getContent().asString()));
            }
        }
        messages.add(UserMessage.builder().text(context.toString()).build());

        // 4. 跨 Run 统一还原未压缩的会话消息
        RunInfo runInfo = runState.getRunInfo();
        messages.addAll(formatSession(runInfo.getProjectId(), history, runInfo.getId()));
        return messages;
    }

    private String formatAvailableAssets(String idField, List<Asset> assets) {
        ArrayNode entries = objectMapper.createArrayNode();
        for (Asset asset : assets) {
            entries.addObject()
                    .put(idField, asset.getId())
                    .put("name", asset.getName())
                    .put("description", asset.getDescription());
        }
        return entries.toString();
    }

    private String formatActiveAssets(String idField, Map<String, Asset> assets) {
        ArrayNode entries = objectMapper.createArrayNode();
        for (Asset asset : assets.values()) {
            entries.addObject()
                    .put(idField, asset.getId())
                    .put("name", asset.getName())
                    .put("content", asset.getContent());
        }
        return entries.toString();
    }
}
