package com.dasi.ppt.agent.domain.agent.service.tool.impl;

import com.dasi.ppt.agent.domain.agent.service.tool.Tool;
import com.dasi.ppt.agent.domain.project.model.entity.Spec;
import com.dasi.ppt.agent.domain.project.model.enumeration.SlidePurpose;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.springframework.stereotype.Component;

import java.util.List;

@Component("edit_spec")
@RequiredArgsConstructor
public class EditSpec implements Tool<EditSpec.Request> {

    @Override
    public Response execute(Request request) {
        throw new UnsupportedOperationException();
    }

    @Getter
    @SuperBuilder
    public static class Request extends Tool.ToolRequest {
        private final String slideId;
        private final String core;
        private final SlidePurpose purpose;
        private final String layout;
        private final List<Spec.Element> elements;
    }

    @Getter
    @SuperBuilder
    public static class Response extends Tool.ToolResponse {
        private final Spec content;
    }
}
