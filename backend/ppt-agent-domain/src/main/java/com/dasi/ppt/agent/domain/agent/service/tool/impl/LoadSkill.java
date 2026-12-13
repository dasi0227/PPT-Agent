package com.dasi.ppt.agent.domain.agent.service.tool.impl;

import com.dasi.ppt.agent.domain.agent.service.tool.Tool;
import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolError;
import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolStatus;
import com.dasi.ppt.agent.domain.asset.model.entity.Asset;
import com.dasi.ppt.agent.domain.asset.service.AssetService;
import com.dasi.ppt.agent.domain.shared.enumeration.AssetType;
import com.dasi.ppt.agent.domain.shared.enumeration.ErrorCode;
import com.dasi.ppt.agent.domain.shared.exception.BusinessException;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component("load_skill")
@RequiredArgsConstructor
public class LoadSkill implements Tool<LoadSkill.Request> {

    private final AssetService assetService;

    @Getter
    @SuperBuilder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Request extends Tool.ToolRequest {
        private String skillId;
    }

    @Getter
    @SuperBuilder
    @NoArgsConstructor
    public static class Response extends Tool.ToolResponse {
    }

    @Override
    public Response execute(Request request) {
        // 1. 提取目标技能 ID 与当前 Run 的已激活技能表
        String skillId = request.getSkillId();
        Map<String, Asset> activeSkills = request.getToolContext().getRunState().getActiveSkills();

        // 2. 已激活则直接返回，避免重复查库与覆盖本次 Run 快照
        if (activeSkills.containsKey(skillId)) {
            return Response.builder()
                    .toolStatus(ToolStatus.COMPLETED)
                    .feedback("技能已在 active_skills 中，无需重复加载。")
                    .build();
        }

        // 3. 查询启用中的技能资产
        Asset skill;
        try {
            skill = assetService.getEnabledAsset(skillId, AssetType.SKILL);
        } catch (BusinessException ex) {
            if (ex.getErrorCode() != ErrorCode.ASSET_NOT_FOUND) {
                throw ex;
            }
            return Response.builder()
                    .toolStatus(ToolStatus.FAILED)
                    .toolError(ToolError.NOT_FOUND)
                    .reason("技能不存在或未启用：" + skillId)
                    .correction("请核对 available_skills 中的 skill_id，仅加载列表中已启用的技能。")
                    .build();
        }

        // 4. 加入当前 Run 的 active_skills 并返回完成状态
        activeSkills.put(skill.getId(), skill);
        return Response.builder()
                .toolStatus(ToolStatus.COMPLETED)
                .build();
    }
}
