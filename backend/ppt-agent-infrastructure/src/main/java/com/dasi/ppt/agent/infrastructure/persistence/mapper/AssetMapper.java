package com.dasi.ppt.agent.infrastructure.persistence.mapper;

import com.dasi.ppt.agent.infrastructure.persistence.po.AssetPo;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface AssetMapper {

    List<AssetPo> listAssets(@Param("type") String assetType, @Param("query") String query);

    AssetPo findAssetById(String assetId);

    String findAssetContentById(String assetId);

    String findAssetTypeById(String assetId);

    boolean existsAssetByTypeAndName(@Param("type") String assetType, @Param("name") String assetName, @Param("excludeAssetId") String excludeAssetId);

    void insertAsset(AssetPo asset);

    int updateAsset(AssetPo asset);

    void updateAssetTimestampsByTagId(@Param("tagId") String tagId, @Param("updatedAt") long updatedAt);

    boolean isUsedAsProjectTheme(String assetId);

    List<String> listSessionIdsForThemeContentChange(@Param("themeId") String themeId, @Param("content") String themeContent);

    int deleteAsset(String assetId);
}
