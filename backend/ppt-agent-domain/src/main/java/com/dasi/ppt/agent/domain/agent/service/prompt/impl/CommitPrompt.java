package com.dasi.ppt.agent.domain.agent.service.prompt.impl;

import com.dasi.ppt.agent.domain.agent.service.prompt.PromptAssembler;
import com.dasi.ppt.agent.domain.shared.gateway.IGitGateway;
import com.dasi.ppt.agent.domain.shared.service.ImageService;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.ai.chat.messages.Message;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ArrayNode;

import java.util.List;

@Component
public class CommitPrompt extends PromptAssembler<CommitPrompt.Input, List<Message>> {

    private final String ACTION_COMMIT = load("action/commit.md");

    public CommitPrompt(ObjectMapper objectMapper, ImageService imageService) {
        super(objectMapper, imageService);
    }

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Input {
        private IGitGateway.StageResult changes;    // 暂存区变更
    }

    @Override
    public List<Message> assemble(Input input) {
        // 1. 按暂存顺序拆分文件状态和行数统计，二进制文件保留未知行数
        IGitGateway.StageResult changes = input.getChanges();
        ArrayNode fileStatus = objectMapper.createArrayNode();
        ArrayNode lineStatistics = objectMapper.createArrayNode();
        for (IGitGateway.FileChange file : changes.getFiles()) {
            fileStatus.addObject()
                    .put("path", file.getPath())
                    .put("status", file.getChangeType().getValue());
            lineStatistics.addObject()
                    .put("path", file.getPath())
                    .put("insertions", file.getInsertions())
                    .put("deletions", file.getDeletions());
        }

        // 2. 组装文件状态、行数统计和暂存差异，暂存快照只用于提交前校验
        return buildMessages(ACTION_COMMIT,
                wrap("file_status", fileStatus.toString()),
                wrap("line_statistics", lineStatistics.toString()),
                wrap("staged_diff", changes.getPatch()));
    }
}
