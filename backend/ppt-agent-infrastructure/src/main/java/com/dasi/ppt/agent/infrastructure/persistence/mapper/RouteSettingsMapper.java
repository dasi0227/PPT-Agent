package com.dasi.ppt.agent.infrastructure.persistence.mapper;

import com.dasi.ppt.agent.infrastructure.persistence.po.RouteSettingsPo;
import org.apache.ibatis.annotations.Param;

public interface RouteSettingsMapper {

    /** 查询模型路由设置。 */
    RouteSettingsPo findModelRoutes();

    /** 保存指定路由的模型配置。 */
    int saveModelRoute(@Param("routeColumn") String routeColumn, @Param("modelId") String modelId);
}
