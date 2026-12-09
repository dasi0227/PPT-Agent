package com.dasi.ppt.agent.domain.shared.exception;

import lombok.Getter;
import org.springframework.ai.chat.metadata.Usage;

import java.util.List;

@Getter
public abstract class LlmCallException extends RuntimeException {

    private final List<Usage> usages;

    protected LlmCallException(String message, Throwable cause, List<Usage> usages) {
        super(message, cause);
        this.usages = List.copyOf(usages);
    }

    public static class LlmCallFailedException extends LlmCallException {

        public LlmCallFailedException(Throwable cause, List<Usage> usages) {
            super("模型调用失败", cause, usages);
        }
    }

    public static class LlmCallCancelledException extends LlmCallException {

        public LlmCallCancelledException(List<Usage> usages) {
            super("模型调用已取消", null, usages);
        }
    }
}
