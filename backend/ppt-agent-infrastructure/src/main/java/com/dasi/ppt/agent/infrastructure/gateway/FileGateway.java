package com.dasi.ppt.agent.infrastructure.gateway;

import com.dasi.ppt.agent.domain.shared.gateway.IFileGateway;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.channels.Channels;
import java.nio.channels.FileChannel;
import java.nio.channels.SeekableByteChannel;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.List;
import java.util.stream.Stream;

import static java.nio.file.LinkOption.NOFOLLOW_LINKS;
import static java.nio.file.StandardCopyOption.ATOMIC_MOVE;
import static java.nio.file.StandardCopyOption.REPLACE_EXISTING;

@Component
public class FileGateway implements IFileGateway {

    private static final String WRITING_PREFIX = ".writing-";
    private static final String TEMP_SUFFIX = ".tmp";

    @Override
    public List<String> listFileNames(Path directory) {
        try (Stream<Path> files = Files.list(directory)) {
            return files.filter(file -> Files.isRegularFile(file, NOFOLLOW_LINKS))
                    .map(file -> file.getFileName().toString())
                    .toList();
        } catch (NoSuchFileException ex) {
            return List.of();
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    @Override
    public byte[] readFile(Path filePath) {
        try (SeekableByteChannel channel = Files.newByteChannel(filePath, StandardOpenOption.READ, NOFOLLOW_LINKS)) {
            return Channels.newInputStream(channel).readAllBytes();
        } catch (NoSuchFileException ex) {
            return null;
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    @Override
    public void createFile(Path filePath, byte[] content) {
        Path directory = filePath.toAbsolutePath().getParent();
        try {
            // 1. 在目标文件所在目录创建临时文件
            createDirectories(directory);
            Path temp = Files.createTempFile(directory, WRITING_PREFIX, TEMP_SUFFIX);

            try {
                // 2. 将全部内容写入临时文件并刷盘
                try (FileChannel channel = FileChannel.open(temp, StandardOpenOption.WRITE)) {
                    ByteBuffer buffer = ByteBuffer.wrap(content);
                    while (buffer.hasRemaining()) {
                        channel.write(buffer);
                    }
                    channel.force(true);
                }

                // 3. 用硬链接发布完整文件，目标已存在时创建失败
                Files.createLink(filePath, temp);
            } catch (IOException | RuntimeException ex) {
                deleteTempOnFailure(temp, ex);
                throw ex;
            }

            // 4. 发布后删除临时文件名并同步目录，收尾失败时撤销本次发布
            try {
                Files.deleteIfExists(temp);
                syncDirectory(directory);
            } catch (IOException | RuntimeException ex) {
                try {
                    deleteFile(filePath);
                } catch (RuntimeException cleanupFailure) {
                    ex.addSuppressed(cleanupFailure);
                }
                throw ex;
            }
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    @Override
    public void replaceFile(Path filePath, byte[] content) {
        Path directory = filePath.toAbsolutePath().getParent();
        try {
            // 1. 在目标文件所在目录创建临时文件
            createDirectories(directory);
            Path temp = Files.createTempFile(directory, WRITING_PREFIX, TEMP_SUFFIX);

            try {
                // 2. 将全部内容写入临时文件并刷盘
                try (FileChannel channel = FileChannel.open(temp, StandardOpenOption.WRITE)) {
                    ByteBuffer buffer = ByteBuffer.wrap(content);
                    while (buffer.hasRemaining()) {
                        channel.write(buffer);
                    }
                    channel.force(true);
                }

                // 3. 原子替换目标文件
                Files.move(temp, filePath, ATOMIC_MOVE, REPLACE_EXISTING);
            } catch (IOException | RuntimeException ex) {
                deleteTempOnFailure(temp, ex);
                throw ex;
            }

            // 4. 同步目录，持久化目录项变更
            syncDirectory(directory);
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    @Override
    public void deleteFile(Path filePath) {
        try {
            if (Files.deleteIfExists(filePath)) {
                syncDirectory(filePath.toAbsolutePath().getParent());
            }
        } catch (NoSuchFileException ignored) {
            // 父目录已缺失时，文件也已删除。
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    private void deleteTempOnFailure(Path temp, Exception failure) {
        try {
            Files.deleteIfExists(temp);
        } catch (IOException | RuntimeException cleanupFailure) {
            failure.addSuppressed(cleanupFailure);
        }
    }

    private void createDirectories(Path directory) throws IOException {
        if (Files.isDirectory(directory)) return;
        Path parent = directory.getParent();
        // 递归创建完整路径
        createDirectories(parent);
        Files.createDirectories(directory);
        syncDirectory(parent);
    }

    private void syncDirectory(Path directory) throws IOException {
        try (FileChannel fileChannel = FileChannel.open(directory, StandardOpenOption.READ)) {
            fileChannel.force(true);
        }
    }
}
