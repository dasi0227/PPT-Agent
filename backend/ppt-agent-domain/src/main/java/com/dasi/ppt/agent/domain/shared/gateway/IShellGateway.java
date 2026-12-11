package com.dasi.ppt.agent.domain.shared.gateway;

import com.dasi.ppt.agent.domain.agent.model.entity.CancellationSignal;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.nio.file.Path;

public interface IShellGateway {

    ShellResult execute(ShellRequest request, CancellationSignal cancellation);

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
