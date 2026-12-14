package com.dasi.ppt.agent.domain.shared.entity;

import lombok.Builder;
import lombok.Getter;

import static com.dasi.ppt.agent.domain.shared.exception.BusinessException.illegal;

@Getter
@Builder
public class Document<T> {
    private T content;
    private String source;
    private String hash;

    // 损坏的文件仍可读取源码和哈希，但不能当成缺失文件参与编辑。
    public T getContent() {
        if (content == null && source != null) {
            throw illegal("文稿文件格式无效");
        }
        return content;
    }
}
