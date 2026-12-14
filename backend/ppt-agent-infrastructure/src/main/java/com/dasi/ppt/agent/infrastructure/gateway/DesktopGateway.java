package com.dasi.ppt.agent.infrastructure.gateway;

import com.dasi.ppt.agent.domain.shared.gateway.IDesktopGateway;
import com.dasi.ppt.agent.domain.shared.enumeration.ErrorCode;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;

import static com.dasi.ppt.agent.domain.shared.exception.BusinessException.failed;

@Component
public class DesktopGateway implements IDesktopGateway {

    private static final String MAC_PICK_APPLICATION = """
            try
                set appFile to choose file of type {"com.apple.application-bundle"} with prompt "选择打开文件的应用" default location (path to applications folder)
                return POSIX path of appFile
            on error number -128
                return ""
            end try
            """;

    @Override
    public Path pickApp() {
        try {
            String selected = run(new ProcessBuilder("osascript", "-e", MAC_PICK_APPLICATION)).stripTrailing();
            return selected.isEmpty() ? null : Path.of(selected);
        } catch (IOException e) {
            throw failed(ErrorCode.APPLICATION_PICK_FAILED, e.getMessage());
        }
    }

    @Override
    public void openFile(Path filePath, Path application) {
        try {
            ProcessBuilder opener = application == null
                    ? new ProcessBuilder("open", filePath.toString())
                    : new ProcessBuilder("open", "-a", application.toString(), filePath.toString());
            run(opener);
        } catch (IOException e) {
            throw failed(ErrorCode.FILE_OPEN_FAILED, e.getMessage());
        }
    }

    private static String run(ProcessBuilder command) throws IOException {
        Process process = command.redirectError(ProcessBuilder.Redirect.DISCARD).start();
        try {
            String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            if (process.waitFor() != 0) {
                throw new IOException("桌面命令执行失败：" + command.command().get(0));
            }
            return output;
        } catch (InterruptedException e) {
            process.destroyForcibly();
            Thread.currentThread().interrupt();
            throw new IOException("桌面操作被中断", e);
        }
    }
}
