package com.dasi.ppt.agent.interfaces.controller.setting.vo;

import com.dasi.ppt.agent.domain.setting.model.entity.ModelConfigSettings;
import com.dasi.ppt.agent.domain.setting.model.enumeration.LlmProtocol;
import com.dasi.ppt.agent.domain.setting.model.enumeration.ModelProvider;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Builder
@Getter
@AllArgsConstructor
@NoArgsConstructor
public class ModelConfigVo {
    private String id;
    private String name;
    private LlmProtocol protocol;
    private String baseUrl;
    private String model;
    private ModelProvider provider;

    public static ModelConfigVo toVo(ModelConfigSettings modelConfig) {
        return ModelConfigVo.builder()
                .id(modelConfig.getId())
                .name(modelConfig.getName())
                .protocol(modelConfig.getProtocol())
                .baseUrl(modelConfig.getBaseUrl())
                .model(modelConfig.getModel())
                .provider(modelConfig.getProvider())
                .build();
    }
}
