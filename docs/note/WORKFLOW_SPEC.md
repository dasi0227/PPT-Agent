# Agent 工作流总体思路

[工作流与类职责](WORKFLOW.html) · [提示词拼装](ASSEMBLE.html)

Agent 受理用户需求后，结合项目内容、会话上下文和授权范围组织模型请求，在执行循环中调用工具、处理结果，并在需要时等待用户参与。执行过程和结果应可查询，状态变化应及时通知客户端。

## 文稿读取与保存

1. `read_deck` 按类型调用 `DeckService`，返回 `Document.source`，并按文件名记录 `Document.hash`。编辑已有文件时，工具先检查已读基准，再使用结构化内容。
2. 编辑工具准备候选，并按各自的规则检查授权。仅在开启编辑审批时，基本信息、约束和大纲工具才预校验候选结构，并在锁外等待审批。工具将定稿和所属 Run ID 交给 `ProjectService`。人工保存不传 Run ID。
   - `edit_outline` 复用模型提交的章、节和页节点，按类型将每个 `new` 原地替换为正式 ID。保留当前大纲中已有的 ID，拒绝未知 ID。`resolvePageIds` 统一处理根、章和节下的页面，省略的数组按空数组处理。
   - 需要审批时，工具调用 `DeckService.validateOutline` 校验提案结构和 ID 唯一性，再提交审批。用户批准后，若提交了完整修订稿，工具先用同一方法校验修订稿，再直接采用其中的正式 ID。用户新增节点的 ID 由前端生成。
   - 无论是否审批，工具仅在最终提交前检查一次删页权限。以原大纲中存在、定稿中缺失的页面为准，用户在修订稿中恢复的页面不计入删除。若有页面超出当前 Run 的授权范围，返回 `OUT_OF_SCOPE`，不写入大纲、不清理页面文件。
3. `ProjectService` 取得项目锁，检查删除暂存目录和活动占用。工具写入排除当前 Run。`DeckService.readDeck`、项目删除、附件上传和 `RenderService` 采集渲染与导出素材时共用该锁。整稿读取直接访问文件。`ReviewPpt` 将已读的 `Deck` 传给 `getRenderRequests`，只需再次持锁读取一次项目外观。逐页渲染、缩略图压缩和整稿导出均在锁外执行，替换缩略图文件时重新持锁。
4. `ProjectService` 在同一把项目锁内先调用 `DeckService.checkBaseHash` 复核磁盘内容，冲突返回 `CONTENT_CONFLICT`。再调用对应的 `validateXxx` 校验定稿。`validateOutline` 统一检查大纲结构和节点 ID 唯一性。格式无效或 ID 重复时返回 `INVALID_ARGUMENT`，停止写入和清理。保存规格和 HTML 时还要调用 `checkSlideExist`，读取一次当前大纲检查页面归属。大纲缺失或目标页不在大纲中时，人工保存返回 `SLIDE_NOT_FOUND`，`edit_spec` 和 `edit_html` 将其转换为 `NOT_FOUND`。这两个工具不预读大纲。
5. 校验通过后，`ProjectService` 调用对应的 `writeXxx` 原子替换单个文件并取得哈希。每次 `writeOutline` 成功后单独调用 `cleanOrphanSlides`，清理失败时保留已写入的大纲，待下次保存重试。
6. 文件落盘后，`ProjectService` 更新项目时间。更新 0 行时返回 `PROJECT_NOT_FOUND`，保留已落盘的文件。更新成功后释放锁并广播 `project_changed` 的 `content` 区域。工具用返回的哈希更新已读基准。大纲工具每次保存后都写回当前 Run 的授权范围，加入新增页，移除已删页及其读取基准。

## 保存与通知

- SSE 订阅直接使用路径中的项目 ID 和会话 ID 登记窗口连接。订阅、投递和关闭连接均无需查库。项目广播只匹配该项目的在线会话，会话通知投递到该会话的全部窗口。
- 文稿和项目外观保存成功后，`ProjectService` 构建 `Event.ProjectChanged`，通过 `publishProject` 广播 `project_changed`，刷新区域分别为 `content` 和 `appearance`。保存主题资产正文时，`AssetService` 查询引用该主题的项目 ID，事务提交后构建一次 `appearance` 事件并逐项目发布。
- 工具调用和结果、计划及操作写入成功后，调用方用写入返回的版本号和刷新区域构建 `Event.SessionChanged`，通过 `publishSession` 发送 `session_changed`。版本号转为十进制字符串。交互开始与结束时，`InteractionExecutor` 通过同一方法投递携带 Run ID 的 `Event.InteractionChanged`。
- 手动保存标题或 `RenameAction` 执行 `rename` 时，即使标题相同也写回并通知项目会话刷新列表。模型选择 `keep` 时，保留原标题，只发送操作状态通知。
- 项目删除事务提交并释放项目锁后，遍历在线会话，逐个移除该项目的订阅，再关闭成功移除的订阅所包含的连接。订阅登记与项目关闭可并发执行，遍历期间新登记的连接可能保留。删除后用旧 ID 发起的订阅仍可建立连接。

## 启动与历史

启动时恢复项目删除暂存目录，保留已落盘的文稿。会话检查点和历史继续支持回退、返回和继续创作。
