package com.dasi.ppt.agent.infrastructure.persistence.mapper;

import com.dasi.ppt.agent.infrastructure.persistence.po.FileOpenSettingsPo;

public interface FileOpenSettingsMapper {

    /** 查询文件打开方式设置。 */
    FileOpenSettingsPo findFileOpenSettings();

    /** 保存文件打开方式设置。 */
    void saveFileOpenSettings(FileOpenSettingsPo fileOpenSettingsPo);
}
