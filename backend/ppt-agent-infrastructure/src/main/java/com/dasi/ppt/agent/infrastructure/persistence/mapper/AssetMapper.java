package com.dasi.ppt.agent.infrastructure.persistence.mapper;

import com.dasi.ppt.agent.infrastructure.persistence.po.AssetPo;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface AssetMapper {

    /** 按类型和关键词查询资产列表。 */
    List<AssetPo> listAssets(@Param("type") String assetType, @Param("query") String query);

    /** 按 ID 查询资产。 */
    AssetPo findAssetById(String assetId);

    /** 按 ID 查询资产内容。 */
    String findAssetContentById(String assetId);

    /** 按 ID 查询资产类型。 */
    String findAssetTypeById(String assetId);

    /** 判断指定类型下是否存在同名资产。 */
    boolean existsAssetByTypeAndName(@Param("type") String assetType, @Param("name") String assetName, @Param("excludeAssetId") String excludeAssetId);

    /** 新增资产。 */
    void insertAsset(AssetPo asset);

    /** 更新资产。 */
    int updateAsset(AssetPo asset);

    /** 更新指定标签关联资产的修改时间。 */
    void updateAssetTimestampsByTagId(@Param("tagId") String tagId, @Param("updatedAt") long updatedAt);

    /** 判断资产是否正被项目用作主题。 */
    boolean isUsedAsProjectTheme(String assetId);

    /** 查询使用指定主题的项目 ID 列表。 */
    List<String> listProjectIdsByTheme(String themeId);

    /** 删除资产。 */
    int deleteAsset(String assetId);
}
