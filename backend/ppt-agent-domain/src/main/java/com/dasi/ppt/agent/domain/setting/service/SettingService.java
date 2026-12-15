package com.dasi.ppt.agent.domain.setting.service;

import com.dasi.ppt.agent.domain.setting.model.entity.*;
import com.dasi.ppt.agent.domain.setting.model.enumeration.ModelRoute;
import com.dasi.ppt.agent.domain.setting.repository.ISettingRepository;
import com.dasi.ppt.agent.domain.shared.enumeration.ErrorCode;
import com.dasi.ppt.agent.domain.shared.util.IdUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static com.dasi.ppt.agent.domain.setting.model.entity.FileOpenSettings.INHERIT_OPEN;
import static com.dasi.ppt.agent.domain.setting.model.entity.FileOpenSettings.SYSTEM_OPEN;
import static com.dasi.ppt.agent.domain.shared.exception.BusinessException.*;

@Service
@RequiredArgsConstructor
public class SettingService {

    private final ISettingRepository settingRepository;

    private static final String APPLICATION_SUFFIX = ".app";
    private static final Pattern SHORTCUT = Pattern.compile("(Primary|Option|Alt)\\+([^+\\s]+)", Pattern.UNICODE_CHARACTER_CLASS);
    private static final Set<String> MODIFIER_KEYS = Set.of("Primary", "Option", "Alt", "AltLeft", "AltRight", "AltGraph", "Shift", "ShiftLeft", "ShiftRight", "Ctrl", "Control", "ControlLeft", "ControlRight", "Command", "Meta", "MetaLeft", "MetaRight", "OSLeft", "OSRight", "Fn");
    private static final Set<String> RESERVED_SHORTCUTS = Set.of("Primary+KeyA", "Primary+KeyC", "Primary+KeyV", "Primary+KeyX", "Primary+KeyZ", "Primary+KeyY", "Primary+KeyF", "Primary+KeyL", "Primary+KeyQ", "Primary+KeyW", "Primary+KeyR", "Primary+KeyN");

    /** 获取文件打开方式设置。 */
    public FileOpenSettings getFileOpenSettings() {
        return settingRepository.getFileOpenSettings();
    }

    /** 保存文件打开方式设置。 */
    @Transactional
    public FileOpenSettings saveFileOpenSettings(FileOpenSettings fileOpenSettings) {
        Map<Path, String> apps = new LinkedHashMap<>();
        for (String applicationSetting : fileOpenSettings.getCustomApps()) {
            Path configuredApplicationPath = applicationPath(applicationSetting);
            apps.putIfAbsent(configuredApplicationPath, configuredApplicationPath.toString());
        }
        fileOpenSettings.setCustomApps(List.copyOf(apps.values()));
        fileOpenSettings.setDefaultOpen(resolveOpen(fileOpenSettings.getDefaultOpen(), apps, SYSTEM_OPEN));
        fileOpenSettings.setJsonOpen(resolveOpen(fileOpenSettings.getJsonOpen(), apps, INHERIT_OPEN));
        fileOpenSettings.setHtmlOpen(resolveOpen(fileOpenSettings.getHtmlOpen(), apps, INHERIT_OPEN));
        settingRepository.saveFileOpenSettings(fileOpenSettings);
        return fileOpenSettings;
    }

    private static String resolveOpen(String applicationSetting, Map<Path, String> apps, String fallback) {
        if (SYSTEM_OPEN.equals(applicationSetting) || fallback.equals(applicationSetting)) {
            return applicationSetting;
        }
        return apps.getOrDefault(applicationPath(applicationSetting), fallback);
    }

    private static Path applicationPath(String applicationSetting) {
        try {
            Path configuredApplicationPath = Path.of(applicationSetting).normalize();
            String normalized = configuredApplicationPath.toString().toLowerCase(Locale.ROOT);
            if (configuredApplicationPath.isAbsolute() && normalized.endsWith(APPLICATION_SUFFIX)) {
                return configuredApplicationPath;
            }
        } catch (InvalidPathException ex) {
            throw invalid("应用路径无效");
        }
        throw invalid("应用需使用以 " + APPLICATION_SUFFIX + " 结尾的绝对路径");
    }

    /** 获取快捷键设置。 */
    public ShortcutSettings getShortcutSettings() {
        return settingRepository.getShortcutSettings();
    }

    /** 保存快捷键设置。 */
    @Transactional
    public void saveShortcutSettings(ShortcutSettings shortcutSettings) {
        List<String> triggers = List.of(
                shortcutSettings.getCommandTrigger(), shortcutSettings.getReferenceTrigger(),
                shortcutSettings.getComponentTrigger(), shortcutSettings.getSlideTrigger(),
                shortcutSettings.getSnippetTrigger()
        );
        if (new HashSet<>(triggers).size() != triggers.size()) {
            throw invalid("输入触发符不能重复");
        }

        String suggestion = shortcutSettings.getSelectSuggestion();
        List<String> shortcuts = List.of(
                shortcutSettings.getPreviousSlide(), shortcutSettings.getNextSlide(), shortcutSettings.getZoomIn(),
                shortcutSettings.getZoomOut(), shortcutSettings.getToggleOverview(), shortcutSettings.getExportDeck(), shortcutSettings.getToggleView(),
                shortcutSettings.getToggleSource(), shortcutSettings.getSwitchTheme(), shortcutSettings.getSubmitRequest(),
                suggestion + "+Digit1", suggestion + "+Digit2", suggestion + "+Digit3"
        );
        Set<String> assigned = new HashSet<>();
        for (String shortcut : shortcuts) {
            Matcher binding = SHORTCUT.matcher(shortcut);
            if (!binding.matches() || MODIFIER_KEYS.contains(binding.group(2))) {
                throw invalid("快捷键需由一个修饰键和一个普通键组成：" + shortcut);
            }
            if (RESERVED_SHORTCUTS.contains(shortcut)) {
                throw invalid("该快捷键已由系统保留：" + shortcut);
            }
            String signature = "Option".equals(binding.group(1)) ? "Alt+" + binding.group(2) : shortcut;
            if (!assigned.add(signature)) {
                throw invalid("快捷键重复：" + shortcut);
            }
        }
        settingRepository.saveShortcutSettings(shortcutSettings);
    }

    /** 获取模型列表与路由配置。 */
    @Transactional(readOnly = true)
    public ModelSettings getModelSettings() {
        return ModelSettings.builder()
                .models(settingRepository.listModels())
                .routes(settingRepository.getModelRoutes())
                .build();
    }

    /** 获取指定模型配置详情。 */
    public ModelConfigSettings getModelDetail(String modelId) {
        ModelConfigSettings modelConfig = settingRepository.findModelById(modelId);
        if (modelConfig == null) {
            throw fail(ErrorCode.MODEL_NOT_FOUND);
        }
        return modelConfig;
    }

    /** 创建模型配置并返回配置 ID。 */
    @Transactional
    public String createModel(ModelConfigSettings modelConfig) {
        if (settingRepository.existsModelName(modelConfig.getName(), null)) {
            throw invalid("模型配置名不能重复");
        }
        modelConfig.setId(IdUtil.genModelId());
        settingRepository.insertModel(modelConfig);
        return modelConfig.getId();
    }

    /** 更新模型配置。 */
    @Transactional
    public void updateModel(ModelConfigSettings modelConfig) {
        if (modelConfig.getName() != null && settingRepository.existsModelName(modelConfig.getName(), modelConfig.getId())) {
            throw invalid("模型配置名不能重复");
        }
        if (settingRepository.updateModel(modelConfig) == 0) {
            throw fail(ErrorCode.MODEL_NOT_FOUND);
        }
    }

    /** 删除指定模型配置。 */
    @Transactional
    public void deleteModel(String modelId) {
        if (settingRepository.isLastModel(modelId)) {
            throw invalid("至少保留一个模型配置");
        }
        if (settingRepository.getModelRoutes().usesModel(modelId)) {
            throw fail(ErrorCode.MODEL_IN_USE);
        }
        if (settingRepository.deleteModel(modelId) == 0) {
            throw fail(ErrorCode.MODEL_NOT_FOUND);
        }
    }

    /** 保存模型路由配置。 */
    @Transactional
    public void saveModelRoute(ModelRoute modelRoute, String modelId) {
        if (modelId == null && (modelRoute == ModelRoute.MAIN_DEFAULT || modelRoute == ModelRoute.SIDE_DEFAULT)) {
            throw invalid("默认路由需指定模型配置 ID");
        }
        if (modelId != null && !settingRepository.existsById(modelId)) {
            throw fail(ErrorCode.MODEL_NOT_FOUND);
        }
        settingRepository.saveModelRoute(modelRoute, modelId);
    }

    /** 获取系统行为设置。 */
    public BehaviorSettings getBehaviorSettings() {
        return settingRepository.getBehaviorSettings();
    }

    /** 保存系统行为设置。 */
    @Transactional
    public void saveBehaviorSettings(BehaviorSettings behaviorSettings) {
        settingRepository.saveBehaviorSettings(behaviorSettings);
    }
}
