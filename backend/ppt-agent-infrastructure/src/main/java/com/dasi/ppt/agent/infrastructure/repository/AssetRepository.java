package com.dasi.ppt.agent.infrastructure.repository;

import com.dasi.ppt.agent.domain.asset.model.entity.Asset;
import com.dasi.ppt.agent.domain.asset.model.entity.Tag;
import com.dasi.ppt.agent.domain.asset.model.enumeration.AssetType;
import com.dasi.ppt.agent.domain.asset.repository.IAssetRepository;
import com.dasi.ppt.agent.infrastructure.persistence.mapper.AssetMapper;
import com.dasi.ppt.agent.infrastructure.persistence.mapper.AssetTagMapper;
import com.dasi.ppt.agent.infrastructure.persistence.mapper.TagMapper;
import com.dasi.ppt.agent.infrastructure.persistence.po.AssetPo;
import com.dasi.ppt.agent.infrastructure.persistence.po.TagPo;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
@RequiredArgsConstructor
public class AssetRepository implements IAssetRepository {

    private final AssetMapper assetMapper;
    private final TagMapper tagMapper;
    private final AssetTagMapper assetTagMapper;

    @Override
    public List<Asset> listAssets(AssetType assetType, String query) {
        return assetMapper.listAssets(assetType.getValue(), query)
                .stream()
                .map(AssetRepository::toEntity)
                .toList();
    }

    @Override
    public Asset findAssetById(String assetId) {
        return toEntity(assetMapper.findAssetById(assetId));
    }

    @Override
    public AssetType findAssetTypeById(String assetId) {
        String assetTypeValue = assetMapper.findAssetTypeById(assetId);
        return assetTypeValue == null ? null : AssetType.fromValue(assetTypeValue);
    }

    @Override
    public List<Tag> listTags(AssetType assetType) {
        return tagMapper.listTags(assetType.getValue())
                .stream()
                .map(row -> Tag.builder()
                        .id(row.getId())
                        .assetType(assetType)
                        .name(row.getName())
                        .build())
                .toList();
    }

    @Override
    public int countTagsByTypeAndIds(AssetType assetType, List<String> tagIds) {
        return tagMapper.countTagsByTypeAndIds(assetType.getValue(), tagIds);
    }

    @Override
    public boolean existsTagByTypeAndName(AssetType assetType, String tagName) {
        return tagMapper.existsTagByTypeAndName(assetType.getValue(), tagName);
    }

    @Override
    public void insertTag(Tag tag) {
        tagMapper.insertTag(TagPo.builder()
                .id(tag.getId())
                .assetType(tag.getAssetType().getValue())
                .name(tag.getName())
                .build());
    }

    @Override
    public boolean existsConflictingTagName(String tagId, String tagName) {
        return tagMapper.existsConflictingTagName(tagId, tagName);
    }

    @Override
    public int updateTagName(String tagId, String tagName) {
        return tagMapper.updateTagName(tagId, tagName);
    }

    @Override
    public int deleteTag(String tagId, long updatedAt) {
        assetMapper.updateAssetTimestampsByTagId(tagId, updatedAt);
        return tagMapper.deleteTag(tagId);
    }

    @Override
    public boolean existsAssetByTypeAndName(AssetType assetType, String assetName, String excludeAssetId) {
        return assetMapper.existsAssetByTypeAndName(assetType.getValue(), assetName, excludeAssetId);
    }

    @Override
    public void insertAsset(Asset asset) {
        assetMapper.insertAsset(toPo(asset));
        List<String> tagIds = asset.getTagIds();
        if (tagIds != null && !tagIds.isEmpty()) {
            assetTagMapper.insertAssetTagLinks(asset.getId(), tagIds);
        }
    }

    @Override
    public void updateAsset(Asset asset) {
        assetMapper.updateAsset(toPo(asset));
        List<String> tagIds = asset.getTagIds();
        if (tagIds != null) {
            String assetId = asset.getId();
            assetTagMapper.deleteAssetTagLinksByAssetId(assetId);
            if (!tagIds.isEmpty()) {
                assetTagMapper.insertAssetTagLinks(assetId, tagIds);
            }
        }
    }

    @Override
    public boolean isUsedAsProjectTheme(String assetId) {
        return assetMapper.isUsedAsProjectTheme(assetId);
    }

    @Override
    public List<String> listSessionIdsForThemeContentChange(String themeId, String themeContent) {
        return assetMapper.listSessionIdsForThemeContentChange(themeId, themeContent);
    }

    @Override
    public int deleteAsset(String assetId) {
        return assetMapper.deleteAsset(assetId);
    }

    private static Asset toEntity(AssetPo assetPo) {
        if (assetPo == null) return null;
        return Asset.builder()
                .id(assetPo.getId())
                .assetType(AssetType.fromValue(assetPo.getAssetType()))
                .name(assetPo.getName())
                .description(assetPo.getDescription())
                .content(assetPo.getContent())
                .enabled(assetPo.getEnabled())
                .tagIds(assetPo.getTagIds())
                .updatedAt(assetPo.getUpdatedAt())
                .build();
    }

    private static AssetPo toPo(Asset asset) {
        return AssetPo.builder()
                .id(asset.getId())
                .assetType(asset.getAssetType() == null ? null : asset.getAssetType().getValue())
                .name(asset.getName())
                .description(asset.getDescription())
                .content(asset.getContent())
                .enabled(asset.getEnabled())
                .updatedAt(asset.getUpdatedAt())
                .build();
    }
}
