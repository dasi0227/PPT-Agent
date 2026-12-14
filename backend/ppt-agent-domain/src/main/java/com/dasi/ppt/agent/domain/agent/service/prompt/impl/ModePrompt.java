package com.dasi.ppt.agent.domain.agent.service.prompt.impl;

import com.dasi.ppt.agent.domain.agent.model.entity.Plan;
import com.dasi.ppt.agent.domain.agent.model.entity.SessionMessage;
import com.dasi.ppt.agent.domain.agent.model.enumeration.MessageType;
import com.dasi.ppt.agent.domain.agent.service.input.enumeration.InputReferenceType;
import com.dasi.ppt.agent.domain.agent.service.prompt.PromptAssembler;
import com.dasi.ppt.agent.domain.agent.service.run.entity.RunState;
import com.dasi.ppt.agent.domain.agent.service.run.enumeration.RunMode;
import com.dasi.ppt.agent.domain.asset.model.entity.Asset;
import com.dasi.ppt.agent.domain.shared.entity.Deck;
import com.dasi.ppt.agent.domain.project.model.entity.DeckChange;
import com.dasi.ppt.agent.domain.shared.entity.Deck.Slide;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.messages.part.MediaPart;
import org.springframework.ai.chat.messages.part.TextPart;
import org.springframework.ai.content.Media;
import org.springframework.stereotype.Component;
import org.springframework.util.MimeTypeUtils;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.StringJoiner;

@Component
public class ModePrompt extends PromptAssembler<ModePrompt.Input, List<Message>> {

    private final String CORE_AGENT = loadFileContent("dasi/core/agent.md");
    private final String CORE_REFERENCES = loadFileContent("dasi/core/references.md");
    private final String CORE_PROTOCOLS = loadFileContent("dasi/core/protocols.md");
    private final String CORE_CONTRACTS = loadFileContent("dasi/core/contracts.md");

    private final String PLAYBOOK_TOOL = loadFileContent("dasi/playbook/tool.md");
    private final String PLAYBOOK_SPEC = loadFileContent("dasi/playbook/spec.md");
    private final String PLAYBOOK_HTML = loadFileContent("dasi/playbook/html.md");

    private final String RULE_AUTHORING = loadFileContent("dasi/rule/authoring.md");
    private final String RULE_STYLING = loadFileContent("dasi/rule/styling.md");
    private final String RULE_COMMENTATING = loadFileContent("dasi/rule/commentating.md");

    private final Map<RunMode, String> MODES = Map.of(
            RunMode.CHAT, loadFileContent("dasi/mode/chat.md"),
            RunMode.ASK, loadFileContent("dasi/mode/ask.md"),
            RunMode.PLAN, loadFileContent("dasi/mode/plan.md"),
            RunMode.CREATE, loadFileContent("dasi/mode/create.md"));

    private final String REMINDER_BOUNDARIES = loadFileContent("dasi/reminder/boundaries.md");

    public ModePrompt(ObjectMapper objectMapper) {
        super(objectMapper);
    }

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Input {
        private RunState runState;                  // 运行状态
        private Deck deck;                          // 文稿文件
        private Plan currentPlan;                   // 执行计划
        private List<Asset> availableSkills;        // 可用技能
        private List<Asset> availableComponents;    // 可用组件
        private Map<String, String> renderStates;   // 渲染状态
        private SessionMessage userInstruction;     // 首条指令
        private List<Message> messages;             // 插入消息
        private List<SessionMessage> history;       // 对话历史
        private Map<String, byte[]> attachments;    //
    }

    @Override
    public List<Message> assemble(Input input) {
        // 1. 组装系统消息，空闲会话按 Create 估算
        RunState run = input.getRunState();
        RunMode mode = run == null ? RunMode.CREATE : run.getRunMode();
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
                wrap("rule_commentating", RULE_COMMENTATING),
                wrap("mode_" + mode.getValue(), MODES.get(mode)),
                "</system_prompt>",
                "<reminder>",
                wrap("reminder_constraint_boundaries", REMINDER_BOUNDARIES),
                "</reminder>");
        List<Message> messages = new ArrayList<>();
        messages.add(SystemMessage.builder().text(system).build());

        // 2. 组装运行状态、项目状态和本 Run 的净变更概况
        ObjectNode runState = objectMapper.createObjectNode().put("mode", mode.getValue());
        runState.set("slide_ids", objectMapper.valueToTree(run == null ? List.of() : run.getRunScope().getSlideIds()));
        runState.set("status", objectMapper.valueToTree(run == null ? null : run.getRunStatus()));

        Deck deck = input.getDeck();
        ObjectNode projectState = objectMapper.createObjectNode()
                .put("has_meta", deck.getMeta().getHash() != null)
                .put("has_constraint", deck.getConstraint().getHash() != null)
                .put("has_outline", deck.getOutline().getHash() != null);
        ArrayNode slides = projectState.putArray("slides");
        for (Slide slide : deck.getSlides()) {
            slides.addObject()
                    .put("slide_id", slide.getSlideId())
                    .put("has_spec", slide.getSpec().getHash() != null)
                    .put("has_html", slide.getHtml().getHash() != null)
                    .put("render_state", input.getRenderStates().get(slide.getSlideId()));
        }
        ArrayNode changes = projectState.putArray("changes");
        if (run != null) {
            for (DeckChange change : run.getFileChanges().values()) {
                ObjectNode item = changes.addObject();
                item.set("target", objectMapper.valueToTree(change.getTarget()));
                item.put("status", change.getChangeStatus().getValue());
            }
        }

        // 3. 依次拼装资产目录、激活快照、运行状态、项目状态和当前位置的计划
        StringJoiner context = new StringJoiner("\n\n");
        context.add("<runtime_context>")
                .add(assets("available_skills", "skill_id", input.getAvailableSkills(), false))
                .add(assets("available_components", "component_id", input.getAvailableComponents(), false))
                .add(assets("active_skills", "skill_id", run == null ? List.of() : run.getActiveSkills().values(), true))
                .add(assets("active_components", "component_id", run == null ? List.of() : run.getActiveComponents().values(), true))
                .add(wrap("run_state", runState.toString()))
                .add(wrap("project_state", projectState.toString()))
                .add(wrap("current_plan", objectMapper.writeValueAsString(input.getCurrentPlan())))
                .add("</runtime_context>");

        // 4. 按恢复后的上下文位置排列摘要与历史。本 Run 只取摘要，避免与下方原生消息重复。
        List<SessionMessage> history = input.getHistory().stream()
                .filter(message -> message.getContextPosition() != null)
                .filter(message -> run == null || message.getMessageType() == MessageType.SUMMARY
                        || !run.getRunInfo().getId().equals(message.getRunId()))
                .sorted(Comparator.comparing(SessionMessage::getContextPosition))
                .toList();
        for (SessionMessage message : history) {
            if (message.getMessageType() == MessageType.SUMMARY) {
                context.add(wrap("compact_summary", message.getContent().asString()));
            }
        }
        context.add(wrap("conversation_history", formatSession(history)));
        messages.add(UserMessage.builder().text(context.toString()).build());

        // 5. 组装本 Run 的首条指令及其引用
        SessionMessage instruction = input.getUserInstruction();
        if (instruction != null && instruction.getMessageType() == MessageType.INSTRUCTION
                && instruction.getInstructionStatus().isSent()
                && instruction.getInstructionDecision() != null
                && instruction.getInstructionDecision().isAllowed()) {
            JsonNode content = instruction.getContent();
            String text = wrap("text", content.required("text").asString());
            UserMessage.Builder user = UserMessage.builder().part(TextPart.of("<user_instruction>\n" + text));
            for (JsonNode reference : content.path("references")) {
                InputReferenceType type = InputReferenceType.fromValue(reference.required("type").asString());
                switch (type) {
                    case SKILL -> user.part(TextPart.of("\n" + wrap("skill_id", reference.required("asset_id").asString())));
                    case COMPONENT -> user.part(TextPart.of("\n" + wrap("component_id", reference.required("asset_id").asString())));
                    case SLIDE -> user.part(TextPart.of("\n" + wrap("slide_id", reference.required("slide_id").asString())));
                    case DOM -> user.part(TextPart.of("\n" + wrap("annotation", reference.toString())));
                    case IMAGE -> {
                        String attachmentId = reference.required("attachment_id").asString();
                        String originalName = reference.path("original_name").asString(null);
                        String source = String.join("\n", "\n<attachment>", wrap("attachment_id", attachmentId),
                                wrap("original_name", originalName), "");
                        Media image = Media.builder()
                                .mimeType(MimeTypeUtils.IMAGE_PNG)
                                .data(input.getAttachments().get(attachmentId))
                                .build();
                        user.part(TextPart.of(source))
                                .part(MediaPart.of(image))
                                .part(TextPart.of("\n</attachment>"));
                    }
                }
            }
            messages.add(user.part(TextPart.of("\n</user_instruction>")).build());
        }

        // 6. 按原顺序追加用户补充、运行时指令和已配对的模型与工具消息
        messages.addAll(input.getMessages());
        return List.copyOf(messages);
    }

    private String assets(String tag, String idField, Collection<Asset> assets, boolean active) {
        ArrayNode entries = objectMapper.createArrayNode();
        for (Asset asset : assets) {
            if (!active && !asset.getEnabled()) {
                continue;
            }
            ObjectNode entry = entries.addObject().put(idField, asset.getId()).put("name", asset.getName());
            if (active) {
                entry.put("content", asset.getContent());
            } else {
                entry.put("description", asset.getDescription());
            }
        }
        return wrap(tag, entries.toString());
    }
}
