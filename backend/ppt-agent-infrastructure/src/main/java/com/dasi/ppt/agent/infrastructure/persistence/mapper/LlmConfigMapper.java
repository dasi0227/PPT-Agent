package com.dasi.ppt.agent.infrastructure.persistence.mapper;

import com.dasi.ppt.agent.infrastructure.persistence.po.LlmConfigPo;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface LlmConfigMapper {

    List<LlmConfigPo> listModels();

    LlmConfigPo findModelById(String modelId);

    boolean existsConflictingModelName(@Param("name") String modelName, @Param("modelId") String modelId);

    boolean existsModelById(@Param("modelId") String modelId);

    boolean isLastModel(String modelId);

    void insertModel(LlmConfigPo llmConfigPo);

    int updateModel(LlmConfigPo llmConfigPo);

    int deleteModel(@Param("modelId") String modelId);
}
