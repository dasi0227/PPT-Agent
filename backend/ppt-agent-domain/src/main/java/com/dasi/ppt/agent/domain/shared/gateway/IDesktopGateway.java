package com.dasi.ppt.agent.domain.shared.gateway;

import java.nio.file.Path;

public interface IDesktopGateway {

    Path pickApp();

    void openFile(Path filePath, Path application);

}
