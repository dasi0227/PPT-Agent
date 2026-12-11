package com.dasi.ppt.agent.infrastructure.gateway;

import com.dasi.ppt.agent.domain.agent.model.entity.CancellationSignal;
import com.dasi.ppt.agent.domain.shared.exception.ErrorCode;
import com.dasi.ppt.agent.domain.shared.exception.GatewayException;
import com.dasi.ppt.agent.domain.shared.gateway.IShellGateway;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

@Slf4j
@Component
public class ShellGateway implements IShellGateway {

    private static final long TIMEOUT_NANOS = TimeUnit.SECONDS.toNanos(120);
    private static final int MAX_OUTPUT_BYTES = 8 * 1024 * 1024;

    @Override
    public ShellResult execute(ShellRequest request, CancellationSignal cancellation) {
        cancellation.throwIfCancelled();

        // 1. 构造 Bash 启动命令
        ProcessBuilder processBuilder = new ProcessBuilder("/bin/bash", "-c", request.getCommand());
        processBuilder.directory(request.getPath().toFile());

        // 2. 启动进程，并发读取标准输出与标准错误
        cancellation.throwIfCancelled();
        Process process;
        try {
            process = processBuilder.start();
        } catch (IOException ex) {
            throw new GatewayException(ErrorCode.COMMAND_NOT_AVAILABLE, "无法启动 Shell 进程", ex);
        }

        AtomicLong outputBytes = new AtomicLong();
        FutureTask<String> stdout = readOutput(process.getInputStream(), outputBytes);
        FutureTask<String> stderr = readOutput(process.getErrorStream(), outputBytes);

        try {
            // 3. 等待进程退出或超时
            process.getOutputStream().close();
            boolean finished = process.waitFor(TIMEOUT_NANOS, TimeUnit.NANOSECONDS);
            cancellation.throwIfCancelled();
            if (!finished) {
                throw new GatewayException(ErrorCode.COMMAND_TIMEOUT, "命令执行超时");
            }

            // 4. 取回保留的输出并组装结果
            String stdoutText = stdout.get();
            String stderrText = stderr.get();
            cancellation.throwIfCancelled();
            return ShellResult.builder()
                    .exitCode(process.exitValue())
                    .stdout(stdoutText)
                    .stderr(stderrText)
                    .build();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new CancellationException();
        } catch (IOException | ExecutionException ex) {
            Throwable cause = ex instanceof ExecutionException ? ex.getCause() : ex;
            throw new GatewayException(ErrorCode.COMMAND_NOT_AVAILABLE, "读取命令输出失败", cause);
        } finally {
            // 5. 终止仍在运行的进程树，取消未完成的读取任务
            if (process.isAlive()) {
                try {
                    process.descendants().forEach(ProcessHandle::destroyForcibly);
                } catch (RuntimeException ex) {
                    log.warn("停止命令子进程失败，pid={}", process.pid(), ex);
                } finally {
                    process.destroyForcibly();
                }
            }
            stdout.cancel(true);
            stderr.cancel(true);
        }
    }

    private FutureTask<String> readOutput(InputStream stream, AtomicLong outputBytes) {
        FutureTask<String> task = new FutureTask<>(() -> {
            try (stream) {
                ByteArrayOutputStream output = new ByteArrayOutputStream();
                byte[] buffer = new byte[8192];
                int count;
                while ((count = stream.read(buffer)) != -1) {
                    long offset = outputBytes.getAndAdd(count);
                    if (offset < MAX_OUTPUT_BYTES) {
                        int retained = (int) Math.min(count, MAX_OUTPUT_BYTES - offset);
                        output.write(buffer, 0, retained);
                    }
                }
                return output.toString(StandardCharsets.UTF_8);
            }
        });
        Thread thread = new Thread(task);
        thread.setDaemon(true);
        thread.start();
        return task;
    }
}
