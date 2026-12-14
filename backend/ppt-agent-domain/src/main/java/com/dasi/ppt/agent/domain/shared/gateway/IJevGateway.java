package com.dasi.ppt.agent.domain.shared.gateway;

import io.github.premocloud.typesafe.ChoiceAnswer;
import io.github.premocloud.typesafe.NoulAnswer;
import io.github.premocloud.typesafe.ScoreAnswer;
import io.github.premocloud.typesafe.TypeSafeQuestion;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.Map;

public interface IJevGateway {

    /** 调用 JEV 对材料和问题进行评估。 */
    JevResponse call(JevRequest request);

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    class JevRequest {
        private String text;
        private byte[] image;
        private Map<String, TypeSafeQuestion> questions;
    }

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    class JevResponse {
        private Map<String, NoulAnswer> nouls;
        private Map<String, ChoiceAnswer<String>> choices;
        private Map<String, ScoreAnswer> scores;
    }
}
