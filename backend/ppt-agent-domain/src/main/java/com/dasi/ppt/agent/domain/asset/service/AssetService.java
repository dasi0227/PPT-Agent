package com.dasi.ppt.agent.domain.asset.service;

import com.dasi.ppt.agent.domain.asset.model.entity.Asset;
import com.dasi.ppt.agent.domain.asset.model.entity.Tag;
import com.dasi.ppt.agent.domain.shared.enumeration.AssetType;
import com.dasi.ppt.agent.domain.asset.repository.IAssetRepository;
import com.dasi.ppt.agent.domain.shared.enumeration.ErrorCode;
import com.dasi.ppt.agent.domain.shared.enumeration.ProjectChangeArea;
import com.dasi.ppt.agent.domain.shared.event.Event;
import com.dasi.ppt.agent.domain.shared.event.EventPublisher;
import com.dasi.ppt.agent.domain.shared.event.impl.ProjectChanged;
import com.dasi.ppt.agent.domain.shared.util.IdUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.List;

import static com.dasi.ppt.agent.domain.shared.exception.BusinessException.*;

@Service
@RequiredArgsConstructor
public class AssetService {

    private final IAssetRepository assetRepository;
    private final EventPublisher eventPublisher;

    /** 按类型与关键词查询资产列表。 */
    public List<Asset> listAssets(AssetType assetType, String query) {
        return assetRepository.listAssets(assetType, query == null ? "" : query);
    }

    /** 查询资产详情。 */
    public Asset getAssetDetail(String assetId) {
        Asset asset = assetRepository.findAssetById(assetId);
        if (asset == null) {
            throw fail(ErrorCode.ASSET_NOT_FOUND);
        }
        return asset;
    }

    /** 查询指定类型的已启用资产。 */
    public Asset getEnabledAsset(String assetId, AssetType assetType) {
        Asset asset = getAssetDetail(assetId);
        if (asset.getAssetType() != assetType || !Boolean.TRUE.equals(asset.getEnabled())) {
            throw fail(ErrorCode.ASSET_NOT_FOUND);
        }
        return asset;
    }

    /** 创建资产并返回资产 ID。 */
    @Transactional
    public String createAsset(Asset asset) {
        if (assetRepository.existsAssetByTypeAndName(asset.getAssetType(), asset.getName(), null)) {
            throw invalid("同类型资产名称已存在");
        }
        List<String> tagIds = asset.getTagIds();
        if (tagIds != null && !tagIds.isEmpty() && assetRepository.countTagsByTypeAndIds(asset.getAssetType(), tagIds) != tagIds.size()) {
            throw invalid("标签需存在、同类且不重复");
        }
        asset.setId(IdUtil.genAssetId());
        asset.setEnabled(true);
        asset.setUpdatedAt(System.currentTimeMillis());
        assetRepository.insertAsset(asset);
        return asset.getId();
    }

    /** 更新资产信息。 */
    @Transactional
    public void updateAsset(Asset asset) {
        AssetType assetType = assetRepository.findAssetTypeById(asset.getId());
        if (assetType == null) {
            throw fail(ErrorCode.ASSET_NOT_FOUND);
        }
        if (asset.getName() != null && assetRepository.existsAssetByTypeAndName(assetType, asset.getName(), asset.getId())) {
            throw invalid("同类型资产名称已存在");
        }
        if (assetType == AssetType.THEME && Boolean.FALSE.equals(asset.getEnabled()) && assetRepository.isUsedAsProjectTheme(asset.getId())) {
            throw fail(ErrorCode.ASSET_IN_USE);
        }
        List<String> tagIds = asset.getTagIds();
        if (tagIds != null && !tagIds.isEmpty() && assetRepository.countTagsByTypeAndIds(assetType, tagIds) != tagIds.size()) {
            throw invalid("标签需存在、同类且不重复");
        }
        asset.setUpdatedAt(System.currentTimeMillis());
        assetRepository.updateAsset(asset);

        // 提交主题正文后，通知所有使用该主题的项目会话
        if (assetType == AssetType.THEME && asset.getContent() != null) {
            List<String> projectIds = assetRepository.listProjectIdsByTheme(asset.getId());
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    Event<ProjectChanged> event = ProjectChanged.event(List.of(ProjectChangeArea.APPEARANCE));
                    projectIds.forEach(projectId -> eventPublisher.publishProject(projectId, event));
                }
            });
        }
    }

    /** 删除指定资产。 */
    @Transactional
    public void deleteAsset(String assetId) {
        if (assetRepository.isUsedAsProjectTheme(assetId)) {
            throw fail(ErrorCode.ASSET_IN_USE);
        }
        if (assetRepository.deleteAsset(assetId) == 0) {
            throw fail(ErrorCode.ASSET_NOT_FOUND);
        }
    }

    /** 查询指定资产类型下的标签列表。 */
    public List<Tag> listTags(AssetType assetType) {
        return assetRepository.listTags(assetType);
    }

    /** 创建标签并返回标签 ID。 */
    @Transactional
    public String createTag(AssetType assetType, String tagName) {
        if (assetRepository.existsTagByTypeAndName(assetType, tagName)) {
            throw invalid("同类型标签名称已存在");
        }
        Tag tag = Tag.builder()
                .id(IdUtil.genTagId())
                .assetType(assetType)
                .name(tagName)
                .build();
        assetRepository.insertTag(tag);
        return tag.getId();
    }

    /** 更新标签名称。 */
    @Transactional
    public void updateTag(String tagId, String tagName) {
        if (assetRepository.existsConflictingTagName(tagId, tagName)) {
            throw invalid("同类型标签名称已存在");
        }
        if (assetRepository.updateTagName(tagId, tagName) == 0) {
            throw fail(ErrorCode.TAG_NOT_FOUND);
        }
    }

    /** 删除指定标签。 */
    @Transactional
    public void deleteTag(String tagId) {
        if (assetRepository.deleteTag(tagId, System.currentTimeMillis()) == 0) {
            throw fail(ErrorCode.TAG_NOT_FOUND);
        }
    }
}
