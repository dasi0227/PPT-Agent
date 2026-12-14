package com.dasi.ppt.agent.infrastructure.persistence.mapper;

import com.dasi.ppt.agent.infrastructure.persistence.po.BehaviorSettingsPo;

public interface BehaviorSettingsMapper {

    /** 查询行为偏好设置。 */
    BehaviorSettingsPo findBehaviorSettings();

    /** 保存行为偏好设置。 */
    int saveBehaviorSettings(BehaviorSettingsPo behaviorSettingsPo);
}
