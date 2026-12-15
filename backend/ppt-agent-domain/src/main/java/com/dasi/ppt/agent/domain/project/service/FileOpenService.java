package com.dasi.ppt.agent.domain.project.service;

import com.dasi.ppt.agent.domain.setting.model.entity.FileOpenSettings;
import com.dasi.ppt.agent.domain.setting.service.SettingService;
import com.dasi.ppt.agent.domain.shared.gateway.IDesktopGateway;
import com.dasi.ppt.agent.domain.shared.service.PathService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.nio.file.Path;

import static com.dasi.ppt.agent.domain.setting.model.entity.FileOpenSettings.INHERIT_OPEN;
import static com.dasi.ppt.agent.domain.setting.model.entity.FileOpenSettings.SYSTEM_OPEN;
import static com.dasi.ppt.agent.domain.shared.exception.BusinessException.invalid;

@Service
@RequiredArgsConstructor
public class FileOpenService {

    private final PathService pathService;
    private final SettingService settingService;
    private final IDesktopGateway desktopGateway;

    /** 按配置的应用打开项目文稿文件。 */
    public void openFile(String projectId, String fileName) {
        // 1. 只接受文稿文件名，拒绝传入路径
        if (!PathService.isProjectFile(fileName)) {
            throw invalid("只能打开项目根目录下的文稿文件");
        }

        // 2. 解析文件打开方式
        FileOpenSettings settings = settingService.getFileOpenSettings();
        String application = fileName.endsWith(".json") ? settings.getJsonOpen() : settings.getHtmlOpen();
        if (INHERIT_OPEN.equals(application)) {
            application = settings.getDefaultOpen();
        }

        // 3. 直接调用操作系统打开文件
        Path document = pathService.projectDirectory(projectId).resolve(fileName);
        desktopGateway.openFile(document, SYSTEM_OPEN.equals(application) ? null : Path.of(application));
    }
}
