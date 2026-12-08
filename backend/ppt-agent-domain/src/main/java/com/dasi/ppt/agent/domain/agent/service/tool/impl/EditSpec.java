package com.dasi.ppt.agent.domain.agent.service.tool.impl;

import com.dasi.ppt.agent.domain.agent.service.tool.Tool;
import com.dasi.ppt.agent.domain.project.model.entity.Spec;
import com.dasi.ppt.agent.domain.project.model.enumeration.SlidePurpose;
import lombok.Getter;
import lombok.NoArgsConstructor;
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
    @NoArgsConstructor
    public static class Request extends Tool.ToolRequest {
        private String slideId;
        private String core;
        private SlidePurpose purpose;
        private String layout;
        private List<Spec.Element> elements;
    }

    @Getter
    @SuperBuilder
    @NoArgsConstructor
    public static class Response extends Tool.ToolResponse {
        private Spec content;
    }
}
