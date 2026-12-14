package com.dasi.ppt.agent.domain.setting.repository;

import com.dasi.ppt.agent.domain.setting.model.entity.BehaviorSettings;
import com.dasi.ppt.agent.domain.setting.model.entity.FileOpenSettings;
import com.dasi.ppt.agent.domain.setting.model.entity.ModelConfigSettings;
import com.dasi.ppt.agent.domain.setting.model.entity.ModelRouteSettings;
import com.dasi.ppt.agent.domain.setting.model.entity.ShortcutSettings;
import com.dasi.ppt.agent.domain.setting.model.enumeration.ModelRoute;

import java.util.List;

public interface ISettingRepository {

    /** 查询文件打开方式设置。 */
    FileOpenSettings getFileOpenSettings();

    /** 保存文件打开方式设置。 */
    void saveFileOpenSettings(FileOpenSettings fileOpenSettings);

    /** 查询快捷键设置。 */
    ShortcutSettings getShortcutSettings();

    /** 保存快捷键设置。 */
    void saveShortcutSettings(ShortcutSettings shortcutSettings);

    /** 查询行为偏好设置。 */
    BehaviorSettings getBehaviorSettings();

    /** 保存行为偏好设置。 */
    void saveBehaviorSettings(BehaviorSettings behaviorSettings);

    /** 查询全部模型配置。 */
    List<ModelConfigSettings> listModels();

    /** 按 ID 查询模型配置。 */
    ModelConfigSettings findModelById(String modelId);

    /** 查询模型路由设置。 */
    ModelRouteSettings getModelRoutes();

    /** 判断是否存在冲突的模型配置名称。 */
    boolean existsModelName(String modelName, String modelId);

    /** 判断指定 ID 的模型配置是否存在。 */
    boolean existsById(String modelId);

    /** 判断指定模型是否为最后一个模型配置。 */
    boolean isLastModel(String modelId);

    /** 新增模型配置。 */
    void insertModel(ModelConfigSettings modelConfig);

    /** 更新模型配置。 */
    int updateModel(ModelConfigSettings modelConfig);

    /** 删除模型配置。 */
    int deleteModel(String modelId);

    /** 保存指定路由的模型配置。 */
    void saveModelRoute(ModelRoute modelRoute, String modelId);
}
