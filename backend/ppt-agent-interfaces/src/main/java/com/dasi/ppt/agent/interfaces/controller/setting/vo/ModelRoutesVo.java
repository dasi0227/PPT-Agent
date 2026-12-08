package com.dasi.ppt.agent.interfaces.controller.setting.vo;

import com.dasi.ppt.agent.domain.setting.model.entity.ModelRouteSettings;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Builder
@Getter
@AllArgsConstructor
@NoArgsConstructor
public class ModelRoutesVo {
    private String mainDefault;
    private String mainFallback;
    private String sideDefault;
    private String sideFallback;
    private String rename;
    private String compact;
    private String commit;
    private String polish;
    private String handoff;
    private String suggest;

    public static ModelRoutesVo toVo(ModelRouteSettings modelRoutes) {
        return ModelRoutesVo.builder()
                .mainDefault(modelRoutes.getMainDefault())
                .mainFallback(modelRoutes.getMainFallback())
                .sideDefault(modelRoutes.getSideDefault())
                .sideFallback(modelRoutes.getSideFallback())
                .rename(modelRoutes.getRename())
                .compact(modelRoutes.getCompact())
                .commit(modelRoutes.getCommit())
                .polish(modelRoutes.getPolish())
                .handoff(modelRoutes.getHandoff())
                .suggest(modelRoutes.getSuggest())
                .build();
    }
}
