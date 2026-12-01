package com.dasi.ppt.agent.infrastructure.repository;

import com.dasi.ppt.agent.domain.setting.model.entity.BehaviorSettings;
import com.dasi.ppt.agent.domain.setting.model.entity.FileOpenSettings;
import com.dasi.ppt.agent.domain.setting.model.entity.ModelConfigSettings;
import com.dasi.ppt.agent.domain.setting.model.entity.ModelRouteSettings;
import com.dasi.ppt.agent.domain.setting.model.entity.ShortcutSettings;
import com.dasi.ppt.agent.domain.setting.model.enumeration.LlmProtocol;
import com.dasi.ppt.agent.domain.setting.model.enumeration.ModelProvider;
import com.dasi.ppt.agent.domain.setting.model.enumeration.ModelRoute;
import com.dasi.ppt.agent.domain.setting.repository.ISettingRepository;
import com.dasi.ppt.agent.domain.shared.exception.InvalidEnumValueException;
import com.dasi.ppt.agent.infrastructure.persistence.mapper.BehaviorSettingsMapper;
import com.dasi.ppt.agent.infrastructure.persistence.mapper.FileOpenSettingsMapper;
import com.dasi.ppt.agent.infrastructure.persistence.mapper.LlmConfigMapper;
import com.dasi.ppt.agent.infrastructure.persistence.mapper.RouteSettingsMapper;
import com.dasi.ppt.agent.infrastructure.persistence.mapper.ShortcutSettingsMapper;
import com.dasi.ppt.agent.infrastructure.persistence.po.BehaviorSettingsPo;
import com.dasi.ppt.agent.infrastructure.persistence.po.FileOpenSettingsPo;
import com.dasi.ppt.agent.infrastructure.persistence.po.LlmConfigPo;
import com.dasi.ppt.agent.infrastructure.persistence.po.RouteSettingsPo;
import com.dasi.ppt.agent.infrastructure.persistence.po.ShortcutSettingsPo;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataRetrievalFailureException;
import org.springframework.stereotype.Repository;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.util.List;

@Repository
@RequiredArgsConstructor
public class SettingRepository implements ISettingRepository {

    private final FileOpenSettingsMapper fileOpenSettingsMapper;
    private final ShortcutSettingsMapper shortcutSettingsMapper;
    private final LlmConfigMapper llmConfigMapper;
    private final RouteSettingsMapper routeSettingsMapper;
    private final BehaviorSettingsMapper behaviorSettingsMapper;
    private final ObjectMapper objectMapper;

    @Override
    public FileOpenSettings getFileOpenSettings() {
        FileOpenSettings fileOpenSettings = toEntity(fileOpenSettingsMapper.findFileOpenSettings());
        if (fileOpenSettings == null) {
            throw new DataRetrievalFailureException("缺少 settings_fileopen 初始化记录");
        }
        return fileOpenSettings;
    }

    @Override
    public void saveFileOpenSettings(FileOpenSettings fileOpenSettings) {
        fileOpenSettingsMapper.saveFileOpenSettings(toPo(fileOpenSettings));
    }

    @Override
    public ShortcutSettings getShortcutSettings() {
        ShortcutSettings shortcutSettings = toEntity(shortcutSettingsMapper.findShortcutSettings());
        if (shortcutSettings == null) {
            throw new DataRetrievalFailureException("缺少 settings_shortcut 初始化记录");
        }
        return shortcutSettings;
    }

    @Override
    public void saveShortcutSettings(ShortcutSettings shortcutSettings) {
        shortcutSettingsMapper.saveShortcutSettings(toPo(shortcutSettings));
    }

    @Override
    public BehaviorSettings getBehaviorSettings() {
        BehaviorSettings behaviorSettings = toEntity(behaviorSettingsMapper.findBehaviorSettings());
        if (behaviorSettings == null) {
            throw new DataRetrievalFailureException("缺少 settings_behavior 初始化记录");
        }
        return behaviorSettings;
    }

    @Override
    public void saveBehaviorSettings(BehaviorSettings behaviorSettings) {
        int updated = behaviorSettingsMapper.saveBehaviorSettings(toPo(behaviorSettings));
        if (updated == 0) {
            throw new DataRetrievalFailureException("缺少 settings_behavior 初始化记录");
        }
    }

    @Override
    public List<ModelConfigSettings> listModels() {
        return llmConfigMapper.listModels()
                .stream()
                .map(SettingRepository::toEntity)
                .toList();
    }

    @Override
    public ModelConfigSettings findModelById(String modelId) {
        return toEntity(llmConfigMapper.findModelById(modelId));
    }

    @Override
    public ModelRouteSettings getModelRoutes() {
        ModelRouteSettings modelRoutes = toEntity(routeSettingsMapper.findModelRoutes());
        if (modelRoutes == null) {
            throw new DataRetrievalFailureException("缺少 settings_route 初始化记录");
        }
        return modelRoutes;
    }

    @Override
    public boolean existsModelName(String modelName, String modelId) {
        return llmConfigMapper.existsConflictingModelName(modelName, modelId);
    }

    @Override
    public boolean existsById(String modelId) {
        return llmConfigMapper.existsModelById(modelId);
    }

    @Override
    public boolean isLastModel(String modelId) {
        return llmConfigMapper.isLastModel(modelId);
    }

    @Override
    public void insertModel(ModelConfigSettings modelConfig) {
        llmConfigMapper.insertModel(toPo(modelConfig));
    }

    @Override
    public int updateModel(ModelConfigSettings modelConfig) {
        return llmConfigMapper.updateModel(toPo(modelConfig));
    }

    @Override
    public int deleteModel(String modelId) {
        return llmConfigMapper.deleteModel(modelId);
    }

    @Override
    public void saveModelRoute(ModelRoute modelRoute, String modelId) {
        if (routeSettingsMapper.saveModelRoute(modelRoute.getValue(), modelId) == 0) {
            throw new DataRetrievalFailureException("缺少 settings_route 初始化记录");
        }
    }

    private FileOpenSettings toEntity(FileOpenSettingsPo fileOpenSettingsPo) {
        if (fileOpenSettingsPo == null) return null;
        List<String> apps = objectMapper.readValue(fileOpenSettingsPo.getCustomApps(), new TypeReference<>() {});
        return FileOpenSettings.builder()
                .defaultOpen(fileOpenSettingsPo.getDefaultOpen())
                .jsonOpen(fileOpenSettingsPo.getJsonOpen())
                .htmlOpen(fileOpenSettingsPo.getHtmlOpen())
                .customApps(apps)
                .build();
    }

    private FileOpenSettingsPo toPo(FileOpenSettings fileOpenSettings) {
        return FileOpenSettingsPo.builder()
                .id(1)
                .defaultOpen(fileOpenSettings.getDefaultOpen())
                .jsonOpen(fileOpenSettings.getJsonOpen())
                .htmlOpen(fileOpenSettings.getHtmlOpen())
                .customApps(objectMapper.writeValueAsString(fileOpenSettings.getCustomApps()))
                .build();
    }

    private static ShortcutSettings toEntity(ShortcutSettingsPo shortcutSettingsPo) {
        if (shortcutSettingsPo == null) return null;
        return ShortcutSettings.builder()
                .commandTrigger(shortcutSettingsPo.getCommandTrigger())
                .referenceTrigger(shortcutSettingsPo.getReferenceTrigger())
                .componentTrigger(shortcutSettingsPo.getComponentTrigger())
                .slideTrigger(shortcutSettingsPo.getSlideTrigger())
                .snippetTrigger(shortcutSettingsPo.getSnippetTrigger())
                .previousSlide(shortcutSettingsPo.getPreviousSlide())
                .nextSlide(shortcutSettingsPo.getNextSlide())
                .zoomIn(shortcutSettingsPo.getZoomIn())
                .zoomOut(shortcutSettingsPo.getZoomOut())
                .toggleOverview(shortcutSettingsPo.getToggleOverview())
                .exportDeck(shortcutSettingsPo.getExportDeck())
                .toggleView(shortcutSettingsPo.getToggleView())
                .toggleSource(shortcutSettingsPo.getToggleSource())
                .switchTheme(shortcutSettingsPo.getSwitchTheme())
                .submitRequest(shortcutSettingsPo.getSubmitRequest())
                .selectSuggestion(shortcutSettingsPo.getSelectSuggestion())
                .build();
    }

    private static ShortcutSettingsPo toPo(ShortcutSettings shortcutSettings) {
        return ShortcutSettingsPo.builder()
                .id(1)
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

    private static BehaviorSettings toEntity(BehaviorSettingsPo behaviorSettingsPo) {
        if (behaviorSettingsPo == null) return null;
        return BehaviorSettings.builder()
                .autoRenameEnabled(behaviorSettingsPo.getAutoRenameEnabled())
                .autoSuggestEnabled(behaviorSettingsPo.getAutoSuggestEnabled())
                .showToolFailures(behaviorSettingsPo.getShowToolFailures())
                .requireResourceApproval(behaviorSettingsPo.getRequireResourceApproval())
                .requireHighRiskApproval(behaviorSettingsPo.getRequireHighRiskApproval())
                .build();
    }

    private static BehaviorSettingsPo toPo(BehaviorSettings behaviorSettings) {
        return BehaviorSettingsPo.builder()
                .id(1)
                .autoRenameEnabled(behaviorSettings.getAutoRenameEnabled())
                .autoSuggestEnabled(behaviorSettings.getAutoSuggestEnabled())
                .showToolFailures(behaviorSettings.getShowToolFailures())
                .requireResourceApproval(behaviorSettings.getRequireResourceApproval())
                .requireHighRiskApproval(behaviorSettings.getRequireHighRiskApproval())
                .build();
    }

    private static ModelRouteSettings toEntity(RouteSettingsPo routeSettingsPo) {
        if (routeSettingsPo == null) return null;
        return ModelRouteSettings.builder()
                .mainDefault(routeSettingsPo.getMainDefault())
                .mainFallback(routeSettingsPo.getMainFallback())
                .sideDefault(routeSettingsPo.getSideDefault())
                .sideFallback(routeSettingsPo.getSideFallback())
                .rename(routeSettingsPo.getRename())
                .compact(routeSettingsPo.getCompact())
                .commit(routeSettingsPo.getCommit())
                .polish(routeSettingsPo.getPolish())
                .handoff(routeSettingsPo.getHandoff())
                .suggest(routeSettingsPo.getSuggest())
                .build();
    }

    private static ModelConfigSettings toEntity(LlmConfigPo llmConfigPo) {
        if (llmConfigPo == null) return null;
        try {
            return ModelConfigSettings.builder()
                    .id(llmConfigPo.getId())
                    .name(llmConfigPo.getName())
                    .protocol(LlmProtocol.fromValue(llmConfigPo.getProtocol()))
                    .provider(ModelProvider.fromValue(llmConfigPo.getProvider()))
                    .baseUrl(llmConfigPo.getBaseUrl())
                    .model(llmConfigPo.getModel())
                    .build();
        } catch (InvalidEnumValueException ex) {
            throw new DataRetrievalFailureException("settings_models 包含无效的枚举值", ex);
        }
    }

    private static LlmConfigPo toPo(ModelConfigSettings modelConfig) {
        return LlmConfigPo.builder()
                .id(modelConfig.getId())
                .name(modelConfig.getName())
                .protocol(modelConfig.getProtocol() == null ? null : modelConfig.getProtocol().getValue())
                .provider(modelConfig.getProvider() == null ? null : modelConfig.getProvider().getValue())
                .baseUrl(modelConfig.getBaseUrl())
                .model(modelConfig.getModel())
                .key(modelConfig.getKey())
                .build();
    }
}
