package com.dasi.ppt.agent.domain.gateway;

import java.nio.file.Path;

public interface IDesktopGateway {

    Path pickApp();

    void openFile(Path filePath, Path application);

}
