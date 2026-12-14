package com.dasi.ppt.agent.domain.shared.entity;

import com.dasi.ppt.agent.domain.shared.enumeration.DecorationPosition;
import com.dasi.ppt.agent.domain.shared.enumeration.DecorationType;
import lombok.Builder;
import lombok.Getter;

import java.util.Map;

@Getter
@Builder
public class Appearance {
    private String deckTitle;
    private String themeCss;
    private Map<DecorationType, DecorationPosition> positions;
    private byte[] logo;
}
