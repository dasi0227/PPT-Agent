package com.dasi.ppt.agent.domain.agent.service.prompt;

public interface PromptAssembler<I, O> {

    O assemble(I input);

}
