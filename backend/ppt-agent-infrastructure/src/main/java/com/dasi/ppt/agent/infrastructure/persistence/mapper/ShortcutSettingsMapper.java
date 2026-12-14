package com.dasi.ppt.agent.infrastructure.persistence.mapper;

import com.dasi.ppt.agent.infrastructure.persistence.po.ShortcutSettingsPo;

public interface ShortcutSettingsMapper {

    /** 查询快捷键设置。 */
    ShortcutSettingsPo findShortcutSettings();

    /** 保存快捷键设置。 */
    void saveShortcutSettings(ShortcutSettingsPo shortcutSettingsPo);
}
