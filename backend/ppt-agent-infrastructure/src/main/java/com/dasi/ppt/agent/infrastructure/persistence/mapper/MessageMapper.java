package com.dasi.ppt.agent.infrastructure.persistence.mapper;

import com.dasi.ppt.agent.infrastructure.persistence.po.MessagePo;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface MessageMapper {

    /** 追加模型、工具或运行时消息。 */
    int insertMessage(MessagePo messagePo);

    /** 将已压缩的历史消息移出上下文。 */
    int removeCompressedContext(@Param("sessionId") String sessionId, @Param("actionSeq") int actionSeq,
                                @Param("retainedMessageIds") String retainedMessageIds);

    /** 新增上下文摘要消息。 */
    int insertSummary(MessagePo summary);

    /** 查询指定工具调用的消息内容。 */
    String findToolContent(@Param("runId") String runId, @Param("toolCallId") String toolCallId, @Param("type") String messageType);

    /** 查询幻灯片最新的截图 ID。 */
    String findLatestScreenshotId(@Param("projectId") String projectId, @Param("slideId") String slideId);

    /** 查询会话下的全部消息。 */
    List<MessagePo> listMessages(String sessionId);

    /** 查询指定运行下的全部消息。 */
    List<MessagePo> listRunMessages(String runId);
}
