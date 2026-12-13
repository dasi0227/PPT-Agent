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

@Component("load_component")
@RequiredArgsConstructor
public class LoadComponent implements Tool<LoadComponent.Request> {

    private final AssetService assetService;

    @Getter
    @SuperBuilder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Request extends Tool.ToolRequest {
        private String componentId;
    }

    @Getter
    @SuperBuilder
    @NoArgsConstructor
    public static class Response extends Tool.ToolResponse {
    }

    @Override
    public Response execute(Request request) {
        // 1. 提取目标组件 ID 与当前 Run 的已激活组件表
        String componentId = request.getComponentId();
        Map<String, Asset> activeComponents = request.getToolContext().getRunState().getActiveComponents();

        // 2. 已激活则直接返回，避免重复查库与覆盖本次 Run 快照
        if (activeComponents.containsKey(componentId)) {
            return Response.builder()
                    .toolStatus(ToolStatus.COMPLETED)
                    .feedback("组件已在 active_components 中，无需重复加载。")
                    .build();
        }

        // 3. 查询启用中的组件资产
        Asset component;
        try {
            component = assetService.getEnabledAsset(componentId, AssetType.COMPONENT);
        } catch (BusinessException ex) {
            if (ex.getErrorCode() != ErrorCode.ASSET_NOT_FOUND) {
                throw ex;
            }
            return Response.builder()
                    .toolStatus(ToolStatus.FAILED)
                    .toolError(ToolError.NOT_FOUND)
                    .reason("组件不存在或未启用：" + componentId)
                    .correction("请核对 available_components 中的 component_id，仅加载列表中已启用的组件。")
                    .build();
        }

        // 4. 加入当前 Run 的 active_components 并返回完成状态
        activeComponents.put(component.getId(), component);
        return Response.builder()
                .toolStatus(ToolStatus.COMPLETED)
                .build();
    }
}
