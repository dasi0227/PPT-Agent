package com.dasi.ppt.agent.domain.project.model.entity;

import com.dasi.ppt.agent.domain.shared.enumeration.DecorationPosition;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Builder
@Data
@AllArgsConstructor
@NoArgsConstructor
public class Project {
    private String id;
    private String title;
    private String theme;
    private DecorationPosition slidePaginationPosition;
    private DecorationPosition deckTitlePosition;
    private DecorationPosition chapterTitlePosition;
    private DecorationPosition logoPosition;
    private byte[] logo;
    private boolean logoPresent;
    private long updatedAt;
}
