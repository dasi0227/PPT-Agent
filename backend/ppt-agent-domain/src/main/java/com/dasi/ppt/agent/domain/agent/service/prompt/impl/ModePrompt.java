package com.dasi.ppt.agent.domain.agent.service.prompt.impl;

import com.dasi.ppt.agent.domain.agent.service.input.entity.InputReference;
import com.dasi.ppt.agent.domain.agent.service.input.entity.UserInstruction;
import com.dasi.ppt.agent.domain.agent.service.prompt.PromptAssembler;
import com.dasi.ppt.agent.domain.agent.service.run.entity.RunState;
import com.dasi.ppt.agent.domain.agent.service.run.enumeration.RunMode;
import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolStatus;
import com.dasi.ppt.agent.domain.asset.model.entity.Asset;
import com.dasi.ppt.agent.domain.shared.entity.Deck;
import com.dasi.ppt.agent.domain.shared.entity.Deck.Slide;
import com.dasi.ppt.agent.domain.shared.entity.Plan;
import com.dasi.ppt.agent.domain.shared.entity.SessionMessage;
import com.dasi.ppt.agent.domain.shared.enumeration.BaselineState;
import com.dasi.ppt.agent.domain.shared.enumeration.FileType;
import com.dasi.ppt.agent.domain.shared.enumeration.MessageType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.messages.part.MediaPart;
import org.springframework.ai.chat.messages.part.MessagePart;
import org.springframework.ai.chat.messages.part.TextPart;
import org.springframework.ai.chat.messages.part.ToolResultPart;
import org.springframework.ai.content.Media;
import org.springframework.stereotype.Component;
import org.springframework.util.MimeTypeUtils;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

import java.util.*;

import static com.dasi.ppt.agent.domain.shared.service.PathService.documentName;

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

    private final String REMINDER_BOUNDARIES = loadFileContent("dasi/reminder/boundaries.md");

    private final Map<RunMode, String> MODES = Map.of(
            RunMode.CHAT, loadFileContent("dasi/mode/chat.md"),
            RunMode.ASK, loadFileContent("dasi/mode/ask.md"),
            RunMode.PLAN, loadFileContent("dasi/mode/plan.md"),
            RunMode.CREATE, loadFileContent("dasi/mode/create.md"));


    public ModePrompt(ObjectMapper objectMapper) {
        super(objectMapper);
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

        // 3.1 先按受理顺序确定首条指令，再按上下文位置取出仍有效的消息
        String runId = runState.getRunInfo().getId();
        int firstInstructionSeq = input.getHistory().stream()
                .filter(message -> runId.equals(message.getRunId()) && message.getMessageType() == MessageType.INSTRUCTION)
                .mapToInt(SessionMessage::getSeq)
                .min().orElse(-1);
        List<SessionMessage> active = input.getHistory().stream()
                .filter(message -> message.getContextPosition() != null)
                .sorted(Comparator.comparingInt(SessionMessage::getContextPosition))
                .toList();

        // 3.2 摘要可来自手动或自动压缩，此前 Run 只保留历史文本
        List<SessionMessage> previous = new ArrayList<>();
        List<SessionMessage> current = new ArrayList<>();
        Map<String, SessionMessage> calls = new HashMap<>();
        Map<String, SessionMessage> results = new HashMap<>();
        for (SessionMessage message : active) {
            if (message.getMessageType() == MessageType.SUMMARY) {
                context.add(wrap("compact_summary", message.getContent().asString()));
            } else if (!runId.equals(message.getRunId())) {
                previous.add(message);
            } else {
                switch (message.getMessageType()) {
                    case INSTRUCTION -> {
                        if (message.isAcceptedInstruction()) current.add(message);
                    }
                    case ASSISTANT, RUNTIME -> current.add(message);
                    case TOOL_CALL -> calls.put(message.getToolCallId(), message);
                    case TOOL_RESULT -> results.put(message.getToolCallId(), message);
                }
            }
        }
        context.add(wrap("conversation_history", formatSession(previous)));
        messages.add(UserMessage.builder().text(context.toString()).build());

        // 4. 按本轮实际送入模型的顺序还原原生消息
        for (SessionMessage message : current) {
            if (message.getMessageType() == MessageType.INSTRUCTION) {
                UserInstruction instruction = objectMapper.treeToValue(message.getContent(), UserInstruction.class);
                messages.add(assembleInstruction(instruction, message.getSeq() == firstInstructionSeq, message.getImages()));
                continue;
            }
            if (message.getMessageType() == MessageType.RUNTIME) {
                messages.add(UserMessage.builder().text(wrap("runtime_instruction", message.getContent().asString())).build());
                continue;
            }

            // 4.1 一次模型输出只回放一次，工具轮次缺少任一调用或结果时整轮跳过
            AssistantMessage assistant = restoreAssistant(message);
            List<AssistantMessage.ToolCall> toolCalls = assistant.getToolCalls();
            if (toolCalls.isEmpty()) {
                messages.add(assistant);
                continue;
            }
            if (toolCalls.stream().anyMatch(call -> !calls.containsKey(call.id()) || !results.containsKey(call.id())
                    || calls.get(call.id()).getContextPosition() <= message.getContextPosition()
                    || results.get(call.id()).getContextPosition() <= calls.get(call.id()).getContextPosition())) {
                continue;
            }

            // 4.2 按模型声明的调用顺序合并结果，每个结果先放响应文本，再放截图
            ToolResponseMessage.Builder response = ToolResponseMessage.builder();
            for (AssistantMessage.ToolCall call : toolCalls) {
                SessionMessage result = results.get(call.id());
                JsonNode content = result.getContent();
                List<MessagePart> parts = new ArrayList<>();
                parts.add(TextPart.of(content.toString()));
                if (content.hasNonNull("screenshot_id")) {
                    String screenshotId = content.required("screenshot_id").asString();
                    parts.add(imagePart(result.getImages(), screenshotId));
                }
                boolean error = !ToolStatus.COMPLETED.getValue().equals(content.required("tool_status").asString());
                response.result(new ToolResultPart(call.id(), call.name(), parts, error, null, Map.of()));
            }
            messages.add(assistant);
            messages.add(response.build());
        }
        return messages;
    }

    private UserMessage assembleInstruction(UserInstruction userInstruction, boolean firstInstruction,
                                            Map<String, byte[]> images) {
        // 1. 按指令身份包裹正文
        String tag = firstInstruction ? "user_instruction" : "user_addition";
        UserMessage.Builder userMessage = UserMessage.builder()
                .part(TextPart.of("<" + tag + ">\n" + wrap("text", userInstruction.getText())));

        // 2. 按引用顺序插入资源、页面、选区与图片
        for (InputReference inputReference : userInstruction.getReferences()) {
            if (inputReference instanceof InputReference.SkillRef skillRef) {
                userMessage.part(TextPart.of("\n" + wrap("skill_id", skillRef.getAssetId())));
            } else if (inputReference instanceof InputReference.ComponentRef componentRef) {
                userMessage.part(TextPart.of("\n" + wrap("component_id", componentRef.getAssetId())));
            } else if (inputReference instanceof InputReference.SlideRef slideRef) {
                userMessage.part(TextPart.of("\n" + wrap("slide_id", slideRef.getSlideId())));
            } else if (inputReference instanceof InputReference.DomRef domRef) {
                userMessage.part(TextPart.of("\n" + wrap("annotation", objectMapper.writeValueAsString(domRef))));
            } else if (inputReference instanceof InputReference.ImageRef imageRef) {
                String source = String.join("\n", "\n<attachment>",
                        wrap("attachment_id", imageRef.getAttachmentId()),
                        wrap("original_name", imageRef.getOriginalName()), "");
                userMessage.part(TextPart.of(source))
                        .part(imagePart(images, imageRef.getAttachmentId()))
                        .part(TextPart.of("\n</attachment>"));
            }
        }
        return userMessage.part(TextPart.of("\n</" + tag + ">")).build();
    }

    private MediaPart imagePart(Map<String, byte[]> images, String imageId) {
        byte[] image = images.get(imageId);
        if (image == null) {
            throw new IllegalStateException("上下文引用的图片不存在：" + imageId);
        }
        return MediaPart.of(Media.builder().mimeType(MimeTypeUtils.IMAGE_PNG).data(image).build());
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
