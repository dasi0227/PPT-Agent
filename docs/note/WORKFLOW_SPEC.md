# Agent 工作流总体思路

[工作流与类职责](WORKFLOW.html) · [提示词拼装](ASSEMBLE.html)

Agent 受理用户需求后，结合项目内容、会话上下文和授权范围组织模型请求，在执行循环中调用工具、处理结果，并在需要时等待用户参与。执行过程和结果应可查询，状态变化应及时通知客户端。

## 文稿读取与保存

1. `read_deck` 按类型调用 `DeckService`，返回 `Document.source`，并按文件名记录 `Document.hash`。编辑已有文件时，工具先检查已读基准，再使用结构化内容。
2. 编辑工具检查当前授权并准备候选。基本信息、约束和大纲在审批前校验，按设置等待答复。等待期间不持有项目锁。工具完成授权与审批检查后，将定稿和所属 Run ID 交给 `ProjectService`。人工保存不传 Run ID。
3. `ProjectService` 取得项目锁，检查删除暂存目录和活动占用。工具写入排除当前 Run。`DeckService.readDeck`、项目删除、附件上传、导出和缩略图素材采集共用该锁。整稿读取直接访问文件。渲染和导出在释放锁后执行。
4. `DeckService` 在锁内重新读取磁盘字节，比较基准哈希。冲突返回 `CONTENT_CONFLICT`。校验定稿，保存规格和 HTML 时复核页面归属。每次通过校验后都执行单文件原子替换。保存大纲后清理孤儿页面，失败时留待下次保存大纲重试。
5. 文件落盘后，`ProjectService` 更新项目时间。更新 0 行时返回 `PROJECT_NOT_FOUND`，保留已落盘的文件。更新成功后释放锁并广播 `project_changed` 的 `content` 区域。工具用返回的哈希更新已读基准。大纲工具每次保存后都写回当前 Run 的授权范围，加入新增页，移除已删页及其读取基准。

## 保存与通知

- SSE 订阅直接使用路径中的项目 ID 和会话 ID 登记窗口连接。订阅、投递和关闭连接均无需查库。项目广播只匹配该项目的在线会话，会话通知投递到该会话的全部窗口。
- 文稿和项目外观保存成功后，`ProjectService` 构建 `Event.ProjectChanged`，通过 `publishProject` 广播 `project_changed`，刷新区域分别为 `content` 和 `appearance`。保存主题资产正文时，`AssetService` 查询引用该主题的项目 ID，事务提交后构建一次 `appearance` 事件并逐项目发布。
- 工具调用和结果、计划及操作写入成功后，调用方用写入返回的版本号和刷新区域构建 `Event.SessionChanged`，通过 `publishSession` 发送 `session_changed`。版本号转为十进制字符串。交互开始与结束时，`InteractionExecutor` 通过同一方法投递携带 Run ID 的 `Event.InteractionChanged`。
- 手动保存标题或 `RenameAction` 执行 `rename` 时，即使标题相同也写回并通知项目会话刷新列表。模型选择 `keep` 时，保留原标题，只发送操作状态通知。
- 项目删除事务提交并释放项目锁后，遍历在线会话，逐个移除该项目的订阅，再关闭成功移除的订阅所包含的连接。订阅登记与项目关闭可并发执行，遍历期间新登记的连接可能保留。删除后用旧 ID 发起的订阅仍可建立连接。

## 启动与历史

启动时恢复项目删除暂存目录，保留已落盘的文稿。会话检查点和历史继续支持回退、返回和继续创作。
