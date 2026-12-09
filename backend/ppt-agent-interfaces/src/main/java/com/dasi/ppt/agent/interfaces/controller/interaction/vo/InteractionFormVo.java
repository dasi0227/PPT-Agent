package com.dasi.ppt.agent.interfaces.controller.interaction.vo;

import com.dasi.ppt.agent.domain.agent.service.interaction.enumeration.InteractionType;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class InteractionFormVo {
    private InteractionType interactionType;
    private Object form;
}
