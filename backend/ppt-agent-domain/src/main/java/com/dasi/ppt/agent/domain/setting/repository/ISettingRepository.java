package com.dasi.ppt.agent.domain.setting.repository;

import com.dasi.ppt.agent.domain.setting.model.entity.BehaviorSettings;
import com.dasi.ppt.agent.domain.setting.model.entity.FileOpenSettings;
import com.dasi.ppt.agent.domain.setting.model.entity.ModelConfigSettings;
import com.dasi.ppt.agent.domain.setting.model.entity.ModelRouteSettings;
import com.dasi.ppt.agent.domain.setting.model.entity.ShortcutSettings;
import com.dasi.ppt.agent.domain.setting.model.enumeration.ModelRoute;

import java.util.List;

public interface ISettingRepository {

    FileOpenSettings getFileOpenSettings();

    void saveFileOpenSettings(FileOpenSettings fileOpenSettings);

    ShortcutSettings getShortcutSettings();

    void saveShortcutSettings(ShortcutSettings shortcutSettings);

    BehaviorSettings getBehaviorSettings();

    void saveBehaviorSettings(BehaviorSettings behaviorSettings);

    List<ModelConfigSettings> listModels();

    ModelConfigSettings findModelById(String modelId);

    ModelRouteSettings getModelRoutes();

    boolean existsModelName(String modelName, String modelId);

    boolean existsById(String modelId);

    boolean isLastModel(String modelId);

    void insertModel(ModelConfigSettings modelConfig);

    int updateModel(ModelConfigSettings modelConfig);

    int deleteModel(String modelId);

    void saveModelRoute(ModelRoute modelRoute, String modelId);
}
