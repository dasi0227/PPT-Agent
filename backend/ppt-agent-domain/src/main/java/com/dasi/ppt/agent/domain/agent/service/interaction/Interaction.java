package com.dasi.ppt.agent.domain.agent.service.interaction;

import com.dasi.ppt.agent.domain.agent.service.interaction.enumeration.InteractionType;

public interface Interaction<F, A> {

    F getForm();

    InteractionType getInteractionType();

    Class<A> getAnswerType();

    void validate(A answer);

    A await();

    boolean complete(A answer);

    boolean cancel();

}
