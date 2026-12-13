package com.dasi.ppt.agent.infrastructure.persistence.mapper;

import com.dasi.ppt.agent.infrastructure.persistence.po.MessagePo;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface MessageMapper {

    int insertToolMessage(MessagePo messagePo);

    int removeCompressedContext(@Param("sessionId") String sessionId, @Param("actionSeq") long actionSeq,
                                @Param("retainedMessageIds") String retainedMessageIds);

    int insertSummary(MessagePo summary);

    String findToolContent(@Param("runId") String runId, @Param("toolCallId") String toolCallId, @Param("type") String messageType);

    String findLatestScreenshotId(@Param("projectId") String projectId, @Param("slideId") String slideId);

    List<MessagePo> listRunMessages(String runId);
}
