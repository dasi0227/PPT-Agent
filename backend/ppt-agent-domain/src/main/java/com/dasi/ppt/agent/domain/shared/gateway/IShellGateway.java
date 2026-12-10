package com.dasi.ppt.agent.domain.shared.gateway;

import com.dasi.ppt.agent.domain.agent.model.entity.CancellationSignal;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.nio.file.Path;

public interface IShellGateway {

    CommandResult execute(Path workingDirectory, String command, CancellationSignal cancellation);

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    class CommandResult {
        private int exitCode;
        private String stdout;
        private String stderr;
    }
}
