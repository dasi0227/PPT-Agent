package com.dasi.ppt.agent.domain.shared.entity;

import com.dasi.ppt.agent.domain.shared.enumeration.ErrorCode;
import lombok.Builder;
import lombok.Getter;

import static com.dasi.ppt.agent.domain.shared.exception.BusinessException.fail;

@Getter
@Builder
public class Document<T> {
    private T content;
    private String source;
    private String hash;

    // 损坏的文件仍可读取源码和哈希，但不能当成缺失文件参与编辑。
    public T getContent() {
        if (content == null && source != null) {
            throw fail(ErrorCode.ILLEGAL_STATE);
        }
        return content;
    }
}
