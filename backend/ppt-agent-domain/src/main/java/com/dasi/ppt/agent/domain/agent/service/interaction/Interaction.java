package com.dasi.ppt.agent.domain.agent.service.interaction;

import com.dasi.ppt.agent.domain.agent.service.interaction.enumeration.InteractionType;
import lombok.Getter;
import lombok.experimental.SuperBuilder;

import java.util.concurrent.CompletableFuture;

@Getter
@SuperBuilder
public abstract class Interaction<F, A> {

    private final F form;

    private final CompletableFuture<A> future = new CompletableFuture<>();

    /** 获取交互类型。 */
    public abstract InteractionType getInteractionType();

    /** 获取答复对象的反序列化类型。 */
    public abstract Class<A> getAnswerType();

    /** 校验用户提交的交互答复。 */
    public abstract void validate(A answer);

    /** 阻塞等待用户交互答复。 */
    public final A await() {
        return future.join();
    }

    /** 写入用户答复并完成本次交互。 */
    public final boolean complete(A answer) {
        return future.complete(answer);
    }

    /** 取消本次等待中的交互。 */
    public final boolean cancel() {
        return future.cancel(false);
    }
}
