package com.dasi.ppt.agent.domain.shared.gateway;

import java.nio.file.Path;
import java.util.List;

public interface IFileGateway {

    /** 列出目录下的普通文件名。 */
    List<String> listFileNames(Path directory);

    /** 读取文件内容。 */
    byte[] readFile(Path filePath);

    /** 创建文件并写入内容。 */
    void createFile(Path filePath, byte[] content);

    /** 覆盖写入文件内容。 */
    void replaceFile(Path filePath, byte[] content);

    /** 删除指定文件。 */
    void deleteFile(Path filePath);
}
