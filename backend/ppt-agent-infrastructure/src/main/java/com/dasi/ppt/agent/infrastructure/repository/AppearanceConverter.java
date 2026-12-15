package com.dasi.ppt.agent.infrastructure.repository;

import com.dasi.ppt.agent.domain.shared.entity.Appearance;
import com.dasi.ppt.agent.domain.shared.enumeration.DecorationPosition;
import com.dasi.ppt.agent.domain.shared.enumeration.DecorationType;
import com.dasi.ppt.agent.domain.shared.enumeration.ErrorCode;
import com.dasi.ppt.agent.infrastructure.persistence.po.ProjectPo;

import java.util.EnumMap;
import java.util.Map;

import static com.dasi.ppt.agent.domain.shared.exception.BusinessException.fail;

final class AppearanceConverter {

    /** 将项目外观查询结果转换为渲染外观。 */
    static Appearance toEntity(ProjectPo projectPo) {
        if (projectPo == null) return null;

        // 1. 区分未设置主题和主题引用失效
        if (projectPo.getTheme() != null && projectPo.getThemeCss() == null) {
            throw fail(ErrorCode.ASSET_NOT_FOUND);
        }

        // 2. 将各装饰位置映射到渲染外观
        Map<DecorationType, DecorationPosition> positions = new EnumMap<>(DecorationType.class);
        positions.put(DecorationType.SLIDE_PAGINATION, DecorationPosition.fromValue(projectPo.getSlidePaginationPosition()));
        positions.put(DecorationType.DECK_TITLE, DecorationPosition.fromValue(projectPo.getDeckTitlePosition()));
        positions.put(DecorationType.CHAPTER_TITLE, DecorationPosition.fromValue(projectPo.getChapterTitlePosition()));
        positions.put(DecorationType.LOGO, DecorationPosition.fromValue(projectPo.getProjectLogoPosition()));
        return Appearance.builder()
                .themeCss(projectPo.getThemeCss())
                .positions(positions)
                .logo(projectPo.getLogo())
                .build();
    }
}
