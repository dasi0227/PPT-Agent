package com.dasi.ppt.agent.domain.shared.gateway;

import java.nio.file.Path;
import java.util.List;

public interface IFileGateway {

    /** 返回直属普通文件名，目录缺失时返回空列表。 */
    List<String> listFileNames(Path directory);

    /** 文件缺失时返回 null。 */
    byte[] readFile(Path filePath);

    /** 同目录临时文件写完并刷盘后，以硬链接发布到目标路径。 */
    void createFile(Path filePath, byte[] content);

    /** 将完整内容写入同目录临时文件，再原子移动到目标路径。 */
    void replaceFile(Path filePath, byte[] content);

    /** 删除文件，目标已缺失时直接成功。 */
    void deleteFile(Path filePath);
}
