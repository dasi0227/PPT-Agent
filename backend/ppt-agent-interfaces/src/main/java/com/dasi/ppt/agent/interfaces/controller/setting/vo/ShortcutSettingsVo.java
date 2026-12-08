package com.dasi.ppt.agent.interfaces.controller.setting.vo;

import com.dasi.ppt.agent.domain.setting.model.entity.ShortcutSettings;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Builder
@Getter
@AllArgsConstructor
@NoArgsConstructor
public class ShortcutSettingsVo {
    private String commandTrigger;
    private String referenceTrigger;
    private String componentTrigger;
    private String slideTrigger;
    private String snippetTrigger;
    private String previousSlide;
    private String nextSlide;
    private String zoomIn;
    private String zoomOut;
    private String toggleOverview;
    private String exportDeck;
    private String toggleView;
    private String toggleSource;
    private String switchTheme;
    private String submitRequest;
    private String selectSuggestion;

    public static ShortcutSettingsVo toVo(ShortcutSettings shortcutSettings) {
        return ShortcutSettingsVo.builder()
                .commandTrigger(shortcutSettings.getCommandTrigger())
                .referenceTrigger(shortcutSettings.getReferenceTrigger())
                .componentTrigger(shortcutSettings.getComponentTrigger())
                .slideTrigger(shortcutSettings.getSlideTrigger())
                .snippetTrigger(shortcutSettings.getSnippetTrigger())
                .previousSlide(shortcutSettings.getPreviousSlide())
                .nextSlide(shortcutSettings.getNextSlide())
                .zoomIn(shortcutSettings.getZoomIn())
                .zoomOut(shortcutSettings.getZoomOut())
                .toggleOverview(shortcutSettings.getToggleOverview())
                .exportDeck(shortcutSettings.getExportDeck())
                .toggleView(shortcutSettings.getToggleView())
                .toggleSource(shortcutSettings.getToggleSource())
                .switchTheme(shortcutSettings.getSwitchTheme())
                .submitRequest(shortcutSettings.getSubmitRequest())
                .selectSuggestion(shortcutSettings.getSelectSuggestion())
                .build();
    }
}
