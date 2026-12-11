package com.dasi.ppt.agent.domain.agent.service.input.entity;

import com.dasi.ppt.agent.domain.agent.service.input.enumeration.InputReferenceType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

public abstract class InputReference {

    private InputReference() {}

    public abstract InputReferenceType getType();

    @Getter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static final class SkillRef extends InputReference {

        private String assetId;

        @Override
        public InputReferenceType getType() {
            return InputReferenceType.SKILL;
        }
    }

    @Getter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static final class ComponentRef extends InputReference {

        private String assetId;

        @Override
        public InputReferenceType getType() {
            return InputReferenceType.COMPONENT;
        }
    }

    @Getter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static final class SlideRef extends InputReference {

        private String slideId;

        @Override
        public InputReferenceType getType() {
            return InputReferenceType.SLIDE;
        }
    }

    @Getter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static final class ImageRef extends InputReference {

        private String attachmentId;
        private String originalName;

        @Override
        public InputReferenceType getType() {
            return InputReferenceType.IMAGE;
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
        public InputReferenceType getType() {
            return InputReferenceType.DOM;
        }
    }
}
