package com.dasi.ppt.agent.infrastructure.persistence.mapper;

import com.dasi.ppt.agent.infrastructure.persistence.po.LlmConfigPo;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface LlmConfigMapper {

    /** 查询全部模型配置。 */
    List<LlmConfigPo> listModels();

    /** 按 ID 查询模型配置。 */
    LlmConfigPo findModelById(String modelId);

    /** 判断是否存在冲突的模型配置名称。 */
    boolean existsConflictingModelName(@Param("name") String modelName, @Param("modelId") String modelId);

    /** 判断指定 ID 的模型配置是否存在。 */
    boolean existsModelById(@Param("modelId") String modelId);

    /** 判断指定模型是否为最后一个模型配置。 */
    boolean isLastModel(String modelId);

    /** 新增模型配置。 */
    void insertModel(LlmConfigPo llmConfigPo);

    /** 更新模型配置。 */
    int updateModel(LlmConfigPo llmConfigPo);

    /** 删除模型配置。 */
    int deleteModel(@Param("modelId") String modelId);
}
