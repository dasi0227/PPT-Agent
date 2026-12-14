package com.dasi.ppt.agent.domain.shared.gateway;

import java.nio.file.Path;

public interface IDesktopGateway {

    /** 打开系统弹窗选择应用程序。 */
    Path pickApp();

    /** 使用指定应用程序打开文件。 */
    void openFile(Path filePath, Path application);

}
