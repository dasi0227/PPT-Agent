package com.dasi.ppt.agent.domain.asset.repository;

import com.dasi.ppt.agent.domain.asset.model.entity.Asset;
import com.dasi.ppt.agent.domain.asset.model.entity.Tag;
import com.dasi.ppt.agent.domain.shared.enumeration.AssetType;

import java.util.List;

public interface IAssetRepository {

    /** 按类型和关键词查询资产列表。 */
    List<Asset> listAssets(AssetType assetType, String query);

    /** 按 ID 查询资产。 */
    Asset findAssetById(String assetId);

    /** 按 ID 查询资产类型。 */
    AssetType findAssetTypeById(String assetId);

    /** 按资产类型查询标签列表。 */
    List<Tag> listTags(AssetType assetType);

    /** 统计指定类型下匹配的标签数量。 */
    int countTagsByTypeAndIds(AssetType assetType, List<String> tagIds);

    /** 判断指定类型下是否存在同名标签。 */
    boolean existsTagByTypeAndName(AssetType assetType, String tagName);

    /** 新增标签。 */
    void insertTag(Tag tag);

    /** 判断同类型下是否存在与其他标签冲突的名称。 */
    boolean existsConflictingTagName(String tagId, String tagName);

    /** 更新标签名称。 */
    int updateTagName(String tagId, String tagName);

    /** 删除标签并更新关联资产的修改时间。 */
    int deleteTag(String tagId, long updatedAt);

    /** 判断指定类型下是否存在同名资产。 */
    boolean existsAssetByTypeAndName(AssetType assetType, String assetName, String excludeAssetId);

    /** 新增资产及其标签关联。 */
    void insertAsset(Asset asset);

    /** 更新资产及其标签关联。 */
    void updateAsset(Asset asset);

    /** 判断资产是否正被项目用作主题。 */
    boolean isUsedAsProjectTheme(String assetId);

    /** 查询使用指定主题的项目 ID 列表。 */
    List<String> listProjectIdsByTheme(String themeId);

    /** 删除资产。 */
    int deleteAsset(String assetId);
}
