# 项目结构总体思路

[模块与目录](STRUCTURE.html)

项目按接口、领域和基础设施划分职责：接口负责请求与响应，领域负责业务规则与流程编排，基础设施负责具体技术能力。共享能力只在确有共同职责时复用。

## 会话与消息

- `project/service/SessionService` 通过 `IProjectRepository` 直接查询项目会话列表、创建会话和修改标题。创建时用一条 `INSERT ... SELECT` 关联项目，插入行数为零时返回 `PROJECT_NOT_FOUND`。
- `agent/service/history` 按当前分支和历史序号 `seq` 查询可见消息，负责历史分页、执行详情和检查点恢复。
- `agent/service/context` 按 `context_position` 组装参与模型请求的消息，负责上下文估算和压缩。压缩保留历史正文及原有顺序。

## 实时通知

- 业务服务和执行器决定发布时机与范围，构建 `domain/shared/sse/Event` 中的具体事件。事件通过 `eventName()` 提供名称，其字段组成 SSE 的 JSON 数据。
- `domain/shared/sse/EventPublisher` 只声明四个方法。`publishSession(sessionId, event)` 和 `publishProject(projectId, event)` 接收已构建的 `Event`，分别投递到目标会话和目标项目。`closeSession(sessionId)` 和 `closeProject(projectId)` 关闭对应范围的连接。
- `HistoryController` 将请求路径中的项目 ID 和会话 ID 直接传给 `SseEventPublisher.subscribe`。`interfaces/sse/SseEventPublisher` 实现 `EventPublisher`，负责管理连接、序列化和投递事件。订阅、投递和关闭连接均无需查库。
- 内存中按会话 ID 保存项目 ID 和该会话的全部窗口连接。会话事件直接定位会话，项目广播和项目关闭按项目 ID 匹配在线会话。最后一个窗口断开时移除该会话的订阅。

## 文稿模型

- `shared/entity/Document<T>` 表示一个文件。`content` 是解析结果，`source` 是 UTF-8 原文，`hash` 是同一份原始字节的 SHA-256 小写十六进制摘要。缺失时三个字段均为 `null`。JSON 损坏时仍可读取原文和哈希，访问结构化内容会抛出 `ILLEGAL_STATE`。
- `shared/entity/Deck` 聚合基本信息、约束、大纲和按大纲顺序排列的 `List<Deck.Slide>`。每个 `Slide` 由页面 ID、规格文档和 HTML 文档组成。页面文件缺失时保留该页。整稿没有独立文件或哈希。
- `Meta`、`Constraint`、`Outline`、`Spec` 位于 `shared/entity`。HTML 使用 `String`。`FileType`、`OutlineNodeType`、`SlidePurpose`、`SlideElementType` 位于 `shared/enumeration`。

## 文稿读写

`shared/service/DeckService` 通过 `PathService` 解析路径，使用 `IFileGateway` 操作文件。服务创建时加载 `resources/deck/` 中的四份 JSON Schema，HTML 使用 Jsoup 校验。服务不查询数据库，不接收 Run ID。

| 内容 | 读取 | 写入 | 校验 |
| --- | --- | --- | --- |
| 整稿 | `readDeck` | — | — |
| 基本信息 | `readMeta` | `writeMeta` | `validateMeta` |
| 约束 | `readConstraint` | `writeConstraint` | `validateConstraint` |
| 大纲 | `readOutline` | `writeOutline` | `validateOutline` |
| 页面规格 | `readSpec` | `writeSpec` | `validateSpec` |
| HTML | `readHtml` | `writeHtml` | `validateHtml` |

单文件读取返回 `Document<T>`。写入接收项目 ID、基准哈希和最终内容，单页读写额外接收页面 ID。每次写入都原子替换文件并返回实际文件哈希。校验方法只处理传入的内容，可在审批前调用。

`project/service/ProjectService` 协调人工与工具保存，负责加锁、检查删除暂存与活动占用、更新时间和通知，也按用户设置打开指定文稿文件。导出、缩略图和评分按需读取文件。改名、更新项目时间和保存外观都根据更新结果判断项目是否存在，不单独查询。

`ProjectController`、`ReviewPpt`、`HandoffAction` 和 `SuggestAction` 直接调用 `DeckService.readDeck`。该方法持项目锁读取文件，项目目录缺失时返回空文稿。接口响应沿用内容与哈希分列的结构。读取附件和打开文稿文件也直接访问项目目录，按文件是否存在返回结果。

## 文件落盘

保存文稿、上传附件和回写缩略图共用项目锁，写入前不查询项目是否存在。文件操作直接使用本地调用方提供的项目 ID，接口限制其为单个目录名。项目已删除时，迟到的写入仍可能重新创建目录。

`FileGateway` 在目标目录创建临时文件，写完后刷盘，原子替换目标并同步目录。大纲先落盘，再清理未引用的页面规格和 HTML。整稿读取只遍历大纲引用的页面。每次保存大纲都执行清理。清理失败记录日志，已保存的大纲继续生效。
