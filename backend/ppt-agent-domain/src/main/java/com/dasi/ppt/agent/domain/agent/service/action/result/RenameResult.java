package com.dasi.ppt.agent.domain.agent.service.action.result;

import com.dasi.ppt.agent.domain.agent.service.action.ActionResult;
import lombok.Builder;
import lombok.Getter;

@Builder
@Getter
public class RenameResult extends ActionResult {

    private final String title;
}
