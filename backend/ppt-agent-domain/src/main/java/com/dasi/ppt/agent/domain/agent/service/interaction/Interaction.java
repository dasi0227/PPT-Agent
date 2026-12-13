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

    public abstract InteractionType getInteractionType();

    public abstract Class<A> getAnswerType();

    public abstract void validate(A answer);

    public final A await() {
        return future.join();
    }

    public final boolean complete(A answer) {
        return future.complete(answer);
    }

    public final boolean cancel() {
        return future.cancel(false);
    }
}
