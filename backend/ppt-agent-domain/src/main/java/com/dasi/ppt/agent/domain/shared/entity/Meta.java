package com.dasi.ppt.agent.domain.shared.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Builder
@Getter
@AllArgsConstructor
@NoArgsConstructor
public class Meta {
    private String title;
    private String language;
    private String count;
    private String audience;
    private String goal;

    public static Meta empty() {
        return Meta.builder()
                .title("")
                .language("")
                .count("")
                .audience("")
                .goal("")
                .build();
    }
}
