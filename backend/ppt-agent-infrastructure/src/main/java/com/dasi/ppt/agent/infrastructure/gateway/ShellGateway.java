package com.dasi.ppt.agent.infrastructure.gateway;

import com.dasi.ppt.agent.domain.agent.model.entity.CancellationSignal;
import com.dasi.ppt.agent.domain.shared.constant.SystemConstant;
import com.dasi.ppt.agent.domain.shared.exception.ErrorCode;
import com.dasi.ppt.agent.domain.shared.exception.GatewayException;
import com.dasi.ppt.agent.domain.shared.gateway.IShellGateway;
import com.dasi.ppt.agent.infrastructure.properties.ShellProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Base64;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

@Slf4j
@Component
@RequiredArgsConstructor
public class ShellGateway implements IShellGateway {

    private final ShellProperties shellProperties;

    @Override
    public CommandResult execute(Path workingDirectory, String command, CancellationSignal cancellation) {
        // 1. 启动前检查取消信号
        cancellation.throwIfCancelled();

        // 2. 按平台构造 Shell 启动命令
        ProcessBuilder processBuilder;
        if (SystemConstant.IS_WINDOWS) {
            Path powershell = Path.of(System.getenv("SystemRoot"), "System32", "WindowsPowerShell", "v1.0", "powershell.exe");
            String script = "[Console]::OutputEncoding = [Text.UTF8Encoding]::new($false)\n" + command;
            String encoded = Base64.getEncoder().encodeToString(script.getBytes(StandardCharsets.UTF_16LE));
            processBuilder = new ProcessBuilder(powershell.toString(), "-NoLogo", "-NoProfile", "-NonInteractive",
                    "-OutputFormat", "Text", "-EncodedCommand", encoded);
        } else {
            processBuilder = new ProcessBuilder("/bin/bash", "-c", command);
        }
        processBuilder.directory(workingDirectory.toFile());

        // 3. 启动进程并并发读取标准输出与标准错误
        Process process;
        try {
            process = processBuilder.start();
        } catch (IOException ex) {
            throw new GatewayException(ErrorCode.COMMAND_NOT_AVAILABLE, "无法启动 Shell 进程", ex);
        }

        AtomicLong outputBytes = new AtomicLong();
        AtomicBoolean outputLimitExceeded = new AtomicBoolean();
        FutureTask<String> stdout = readOutput(process, process.getInputStream(), outputBytes, outputLimitExceeded);
        FutureTask<String> stderr = readOutput(process, process.getErrorStream(), outputBytes, outputLimitExceeded);

        try (CancellationSignal.Registration ignored = cancellation.onCancel(() -> {
            destroyTree(process);
            stdout.cancel(true);
            stderr.cancel(true);
        })) {
            cancellation.throwIfCancelled();
            process.getOutputStream().close();

            // 4. 在超时时间内等待进程退出，优先响应取消与输出超限
            long timeoutNanos = shellProperties.getTimeout().toNanos();
            long deadline = System.nanoTime() + timeoutNanos;
            boolean finished = process.waitFor(timeoutNanos, TimeUnit.NANOSECONDS);
            cancellation.throwIfCancelled();
            if (outputLimitExceeded.get()) {
                throw new GatewayException(ErrorCode.COMMAND_OUTPUT_LIMIT, "命令输出超过上限");
            }
            if (!finished) {
                destroyTree(process);
                throw new GatewayException(ErrorCode.COMMAND_TIMEOUT, "命令执行超时");
            }

            // 5. 在剩余超时内取回完整输出并组装结果
            String stdoutText = stdout.get(Math.max(0L, deadline - System.nanoTime()), TimeUnit.NANOSECONDS);
            String stderrText = stderr.get(Math.max(0L, deadline - System.nanoTime()), TimeUnit.NANOSECONDS);
            cancellation.throwIfCancelled();
            if (outputLimitExceeded.get()) {
                throw new GatewayException(ErrorCode.COMMAND_OUTPUT_LIMIT, "命令输出超过上限");
            }

            return CommandResult.builder()
                    .exitCode(process.exitValue())
                    .stdout(stdoutText)
                    .stderr(stderrText)
                    .build();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new CancellationException();
        } catch (TimeoutException ex) {
            cancellation.throwIfCancelled();
            if (outputLimitExceeded.get()) {
                throw new GatewayException(ErrorCode.COMMAND_OUTPUT_LIMIT, "命令输出超过上限");
            }
            throw new GatewayException(ErrorCode.COMMAND_TIMEOUT, "命令执行超时", ex);
        } catch (IOException | ExecutionException ex) {
            cancellation.throwIfCancelled();
            if (outputLimitExceeded.get()) {
                throw new GatewayException(ErrorCode.COMMAND_OUTPUT_LIMIT, "命令输出超过上限");
            }
            Throwable cause = ex instanceof ExecutionException ? ex.getCause() : ex;
            throw new GatewayException(ErrorCode.COMMAND_NOT_AVAILABLE, "读取命令输出失败", cause);
        } finally {
            destroyTree(process);
            stdout.cancel(true);
            stderr.cancel(true);
        }
    }

    private FutureTask<String> readOutput(Process process, InputStream stream, AtomicLong outputBytes, AtomicBoolean outputLimitExceeded) {
        FutureTask<String> reader = new FutureTask<>(() -> {
            try (stream) {
                ByteArrayOutputStream output = new ByteArrayOutputStream();
                byte[] buffer = new byte[8192];
                int count;
                while ((count = stream.read(buffer)) != -1) {
                    if (outputBytes.addAndGet(count) > shellProperties.getMaxOutputBytes()) {
                        outputLimitExceeded.set(true);
                        destroyTree(process);
                        return "";
                    }
                    output.write(buffer, 0, count);
                }
                return output.toString(StandardCharsets.UTF_8);
            }
        });
        Thread thread = new Thread(reader, "shell-output");
        thread.setDaemon(true);
        thread.start();
        return reader;
    }

    private void destroyTree(Process process) {
        if (!process.isAlive()) return;
        try {
            process.descendants().forEach(ProcessHandle::destroyForcibly);
        } catch (RuntimeException ex) {
            log.warn("停止命令子进程失败，pid={}", process.pid(), ex);
        } finally {
            process.destroyForcibly();
        }
    }
}
