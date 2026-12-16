package com.dasi.ppt.agent.domain.agent.repository;

import com.dasi.ppt.agent.domain.shared.entity.Appearance;
import com.dasi.ppt.agent.domain.shared.entity.Checkpoint;
import com.dasi.ppt.agent.domain.shared.entity.SessionMessage;
import com.dasi.ppt.agent.domain.shared.entity.Plan;
import com.dasi.ppt.agent.domain.agent.service.action.entity.ActionRecord;
import com.dasi.ppt.agent.domain.agent.service.action.enumeration.ActionStatus;
import com.dasi.ppt.agent.domain.agent.service.run.entity.RunInfo;
import com.dasi.ppt.agent.domain.agent.service.run.entity.RunScope;
import com.dasi.ppt.agent.domain.agent.service.run.entity.RunState;
import com.dasi.ppt.agent.domain.shared.enumeration.MessageType;
import org.springframework.ai.chat.messages.AssistantMessage;

import java.util.List;

public interface IAgentRepository {

    /** 批准方案并将运行切换为创建模式。 */
    int approvePlan(RunInfo runInfo, Plan plan);

    /** 按会话 ID 查询当前标题。 */
    String findSessionTitle(String sessionId);

    /** 写入改名操作复核通过的会话标题。 */
    void updateSessionTitle(String sessionId, String title);

    /** 更新会话的方案内容。 */
    int updateSessionPlan(String sessionId, Plan plan);

    /** 更新运行的幻灯片作用域。 */
    void updateRunScope(String runId, RunScope runScope);

    /** 按预期版本递增会话版本号。 */
    int advanceSessionRevision(String sessionId, int expectedRevision);

    /** 查询会话下的全部消息。 */
    List<SessionMessage> listMessages(String sessionId);

    /** 查询指定运行下的全部消息。 */
    List<SessionMessage> listRunMessages(String runId);

    /** 追加一次模型输出并递增会话版本。 */
    int appendAssistantMessage(RunInfo runInfo, String messageId, AssistantMessage assistantMessage);

    /** 追加运行时指令并递增会话版本。 */
    int appendRuntimeMessage(RunInfo runInfo, String instruction);

    /** 追加工具消息并递增会话版本。 */
    int appendToolMessage(RunInfo runInfo, String toolCallId, MessageType messageType, String contentJson);

    /** 查询指定工具调用的消息内容。 */
    String findToolMessage(String runId, String toolCallId, MessageType messageType);

    /** 查询幻灯片最新的截图 ID。 */
    String findLatestScreenshotId(String projectId, String slideId);

    /** 查询项目渲染外观。 */
    Appearance findRenderAppearance(String projectId);

    /** 按 ID 查询运行记录。 */
    RunInfo findRun(String runId);

    /** 提交运行结果及最终回复并递增会话版本。 */
    int completeRun(RunState runState, String responseMessageId);

    /** 按 ID 查询操作记录。 */
    ActionRecord findAction(String actionId);

    /** 查询操作记录的状态。 */
    ActionStatus findActionStatus(String actionId);

    /** 按预期状态更新操作记录并递增会话版本。 */
    int updateAction(ActionRecord actionRecord, ActionStatus expectedStatus);

    /** 判断指定建议操作是否为当前最新建议。 */
    boolean isLatestSuggestion(String sessionId, String actionId, String lastInstructionId);

    /** 压缩历史上下文并插入摘要消息。 */
    String compactContext(ActionRecord actionRecord, String content, List<String> retainedMessageIds);

    /** 查询会话下的全部检查点。 */
    List<Checkpoint> listCheckpoints(String sessionId);

    /** 判断会话是否存在返回检查点。 */
    boolean hasReturnCheckpoint(String sessionId);

    /** 删除会话的返回检查点和游离检查点。 */
    void deleteReturnAndDetachedCheckpoints(String sessionId);
}
