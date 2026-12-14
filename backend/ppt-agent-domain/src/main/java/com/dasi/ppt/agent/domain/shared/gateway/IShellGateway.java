package com.dasi.ppt.agent.domain.shared.gateway;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.nio.file.Path;

public interface IShellGateway {

    /** 在指定目录下执行 Shell 命令。 */
    ShellResult run(ShellRequest request);

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    class ShellRequest {
        private Path path;
        private String command;
    }

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    class ShellResult {
        private int exitCode;
        private String stdout;
        private String stderr;
    }
}
