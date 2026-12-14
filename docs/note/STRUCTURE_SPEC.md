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
- `Outline.slideIds()` 按页序返回页面 ID。`nodeIds()` 收集章、节和页的全部 ID，供 `EditOutline` 判断模型引用的已有 ID 是否属于当前大纲。
- `Outline` 的 `chapterTitlesBySlideId()`、`sectionTitlesBySlideId()` 和 `pageTitlesBySlideId()` 分别按页面 ID 返回章、节和页标题。每次调用都按大纲页序生成一张包含全部页面的 `LinkedHashMap`。没有所属章或节时，对应标题为 `null`。渲染使用章标题，导出同时使用页标题和章标题。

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

单文件读取返回 `Document<T>`。单页读写额外接收页面 ID。保存时由 `ProjectService` 显式调用 `DeckService` 的以下方法。

- `checkBaseHash(projectId, fileType, slideId, baseHash)` 重新读取目标文件，比较原始字节的哈希与提交基准。非页面文件的 `slideId` 传 `null`，文件缺失时哈希为 `null`。
- `validateXxx` 只校验传入的内容，工具也可在审批前用它校验提案。`validateOutline` 先按 Schema 校验大纲结构和 ID 前缀，再遍历所有章、节和页，检查整份大纲内的 ID 唯一性。人工保存、模型提案和审批修订稿共用这套规则。
- `checkSlideExist(projectId, slideId)` 检查当前大纲是否引用目标页，仅用于保存规格和 HTML。
- `writeXxx` 接收项目 ID、单页文件所需的页面 ID 和定稿，负责序列化、原子替换单个文件并返回实际写入字节的哈希。
- `cleanOrphanSlides(projectId, outline)` 在大纲成功落盘后清理未引用的页面文件。

`project/service/ProjectService` 协调人工与工具保存，持项目锁检查删除暂存与活动占用，依次执行上述检查、写入和必要的清理，再更新项目时间。成功后释放锁并通知会话。导出、缩略图和评分按需读取文件。改名、更新项目时间和保存外观都根据更新结果判断项目是否存在，不单独查询。

`ProjectController`、`ReviewPpt`、`HandoffAction` 和 `SuggestAction` 直接调用 `DeckService.readDeck`。该方法持项目锁读取文件，项目目录缺失时返回空文稿。接口响应沿用内容与哈希分列的结构。读取附件也直接访问项目目录，按文件是否存在返回结果。

`OpenProjectFileDto` 校验项目 ID，对 `fileName` 只保留 `@NotNull`。`FileController` 直接调用 `project/service/FileOpenService.openFile`。该服务先用 `PathService.isProjectFile` 校验原始文件名，再从 `SettingService` 读取打开方式。将文件名拼接到项目根目录后，直接调用 `IDesktopGateway.openFile`。不预查文件属性，同名目录也会交给系统处理。文件缺失等原因导致打开命令失败时，统一返回 `FILE_OPEN_FAILED`。

`PathService` 用同一个私有预编译正则校验文稿文件名和提取幻灯片 ID。`GitGateway` 筛选暂存文件时复用 `PathService.isProjectFile`。

## 幻灯片渲染、缩略图与导出

`project/service/RenderService` 将文稿标题、主题 CSS、装饰位置和 Logo 组装为 `shared/entity/Appearance`。`RenderRequest` 和 `ExportRequest` 都通过 `appearance` 字段持有外观。批量渲染时，同一批次的页面共用一个 `Appearance` 实例。

- `getRenderRequest(projectId, slideId)` 供 `RenderSlide` 和缩略图使用。根据大纲确定页码、总页数和章节标题，只读取目标页的 HTML。项目、大纲、目标页或 HTML 缺失时返回空值。
- `getRenderRequests(projectId, deck)` 供 `ReviewPpt` 使用。审查提示词和截图共用已读取的 `Deck`，无需逐页重读文稿。存在可渲染页时，每批只查询一次项目外观，按需读取一次主题和 Logo。跳过缺少 HTML 的页，保留大纲中的原页码和总页数。工具按顺序调用 `IRenderGateway.render`。
- `exportProject(projectId, exportFormat)` 供 `ExportController` 使用。持项目锁检查项目、删除暂存和活动占用，按大纲顺序采集页面标题、章节标题和 HTML。释放锁后拒绝空文稿和缺少 HTML 的页面，完整文稿交给 `IRenderGateway.export` 导出并返回文件流。

`FileController` 调用 `RenderService.getThumbnail(projectId, slideId)`。服务按项目和页面记录完整渲染请求的哈希，其中包含 `appearance`。哈希匹配且文件存在时直接读取 `.runtime/thumbnails/{slide_id}.webp`。否则在项目锁外调用 `IRenderGateway.render` 获取 1920 × 1080 的 PNG 截图，再调用 `compress(byte[] screenshot)`。`RenderGateway` 在 Java 中将截图缩放为 512 × 288 并编码为 WebP，压缩时不再调用渲染进程。转换成功后，`RenderService` 持项目锁替换缩略图并更新内存中的哈希。

## 文件落盘

保存文稿、上传附件和回写缩略图共用项目锁，写入前不查询项目是否存在。文件操作直接使用本地调用方提供的项目 ID，接口限制其为单个目录名。项目已删除时，迟到的写入仍可能重新创建目录。

`FileGateway` 在目标目录创建临时文件，写完后刷盘。新建文件时用硬链接发布，再删除临时文件名。替换时用原子移动发布，只在写入或移动失败时清理临时文件。发布成功后同步目录。删除文件时仅在实际删除后同步父目录。

大纲先落盘，再清理未引用的页面规格和 HTML。整稿读取只遍历大纲引用的页面。每次保存大纲都执行清理。清理失败记录日志，已保存的大纲继续生效。
