package com.dasi.ppt.agent.domain.agent.service.input.entity;

import com.dasi.ppt.agent.domain.agent.service.input.enumeration.ReferenceType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

public abstract class InputReference {

    private InputReference() {}

    public abstract ReferenceType getType();

    @Getter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static final class ImageRef extends InputReference {

        private String attachmentId;
        private String originalName;

        @Override
        public ReferenceType getType() {
            return ReferenceType.IMAGE;
        }
    }

    @Getter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static final class DomRef extends InputReference {

        private String slideId;
        private String selectionId;
        private int markerNo;
        private String html;
        private String htmlHash;
        private String comment;
        private DomSelection region;

        @Override
        public ReferenceType getType() {
            return ReferenceType.DOM;
        }
    }
}
