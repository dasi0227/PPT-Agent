package com.dasi.ppt.agent.infrastructure.persistence.mapper;

import com.dasi.ppt.agent.infrastructure.persistence.po.TagPo;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface TagMapper {

    List<TagPo> listTags(@Param("type") String assetType);

    int countTagsByTypeAndIds(@Param("type") String assetType, @Param("tagIds") List<String> tagIds);

    boolean existsTagByTypeAndName(@Param("type") String assetType, @Param("name") String tagName);

    void insertTag(TagPo tag);

    boolean existsConflictingTagName(@Param("tagId") String tagId, @Param("name") String tagName);

    int updateTagName(@Param("tagId") String tagId, @Param("name") String tagName);

    int deleteTag(String tagId);
}
