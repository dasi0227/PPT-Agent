package com.dasi.ppt.agent.domain.asset.repository;

import com.dasi.ppt.agent.domain.asset.model.entity.Asset;
import com.dasi.ppt.agent.domain.asset.model.entity.Tag;
import com.dasi.ppt.agent.domain.asset.model.enumeration.AssetType;

import java.util.List;

public interface IAssetRepository {

    List<Asset> listAssets(AssetType assetType, String query);

    Asset findAssetById(String assetId);

    AssetType findAssetTypeById(String assetId);

    List<Tag> listTags(AssetType assetType);

    int countTagsByTypeAndIds(AssetType assetType, List<String> tagIds);

    boolean existsTagByTypeAndName(AssetType assetType, String tagName);

    void insertTag(Tag tag);

    boolean existsConflictingTagName(String tagId, String tagName);

    int updateTagName(String tagId, String tagName);

    int deleteTag(String tagId, long updatedAt);

    boolean existsAssetByTypeAndName(AssetType assetType, String assetName, String excludeAssetId);

    void insertAsset(Asset asset);

    void updateAsset(Asset asset);

    boolean isUsedAsProjectTheme(String assetId);

    List<String> listSessionIdsForThemeContentChange(String themeId, String themeContent);

    int deleteAsset(String assetId);
}
