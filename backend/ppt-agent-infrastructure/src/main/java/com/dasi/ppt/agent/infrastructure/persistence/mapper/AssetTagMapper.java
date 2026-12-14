package com.dasi.ppt.agent.infrastructure.persistence.mapper;

import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface AssetTagMapper {

    /** 批量新增资产与标签的关联。 */
    int insertAssetTagLinks(@Param("assetId") String assetId, @Param("tagIds") List<String> tagIds);

    /** 删除指定资产的全部标签关联。 */
    int deleteAssetTagLinksByAssetId(String assetId);
}
