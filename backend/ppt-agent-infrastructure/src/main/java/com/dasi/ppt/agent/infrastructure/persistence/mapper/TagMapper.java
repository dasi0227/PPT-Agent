package com.dasi.ppt.agent.infrastructure.persistence.mapper;

import com.dasi.ppt.agent.infrastructure.persistence.po.TagPo;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface TagMapper {

    /** 按资产类型查询标签列表。 */
    List<TagPo> listTags(@Param("type") String assetType);

    /** 统计指定类型下匹配的标签数量。 */
    int countTagsByTypeAndIds(@Param("type") String assetType, @Param("tagIds") List<String> tagIds);

    /** 判断指定类型下是否存在同名标签。 */
    boolean existsTagByTypeAndName(@Param("type") String assetType, @Param("name") String tagName);

    /** 新增标签。 */
    void insertTag(TagPo tag);

    /** 判断同类型下是否存在与其他标签冲突的名称。 */
    boolean existsConflictingTagName(@Param("tagId") String tagId, @Param("name") String tagName);

    /** 更新标签名称。 */
    int updateTagName(@Param("tagId") String tagId, @Param("name") String tagName);

    /** 删除标签。 */
    int deleteTag(String tagId);
}
