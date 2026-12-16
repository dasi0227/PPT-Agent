package com.dasi.ppt.agent.domain.shared.service;

import com.dasi.ppt.agent.domain.shared.entity.Constraint;
import com.dasi.ppt.agent.domain.shared.entity.Deck;
import com.dasi.ppt.agent.domain.shared.entity.Document;
import com.dasi.ppt.agent.domain.shared.entity.Meta;
import com.dasi.ppt.agent.domain.shared.entity.Outline;
import com.dasi.ppt.agent.domain.shared.entity.Spec;
import com.dasi.ppt.agent.domain.shared.enumeration.ErrorCode;
import com.dasi.ppt.agent.domain.shared.enumeration.FileType;
import com.dasi.ppt.agent.domain.shared.gateway.IFileGateway;
import com.dasi.ppt.agent.domain.shared.util.HashUtil;
import com.networknt.schema.Error;
import com.networknt.schema.Schema;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SchemaRegistryConfig;
import com.networknt.schema.SpecificationVersion;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jsoup.parser.ParseError;
import org.jsoup.parser.Parser;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import static com.dasi.ppt.agent.domain.shared.exception.BusinessException.fail;
import static com.dasi.ppt.agent.domain.shared.exception.BusinessException.invalid;

@Slf4j
@Service
@RequiredArgsConstructor
public class DeckService {

    private final IFileGateway fileGateway;
    private final PathService pathService;
    private final ObjectMapper objectMapper;
    private final LockService lockService;
    private final Map<FileType, Schema> schemas = new EnumMap<>(FileType.class);

    // 创建 Bean 时一次性加载四类 JSON Schema，HTML 由 Jsoup 校验。
    {
        SchemaRegistryConfig config = SchemaRegistryConfig.builder().errorMessageKeyword("errorMessage").build();
        SchemaRegistry registry = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12,
                builder -> builder.schemaRegistryConfig(config));
        for (FileType fileType : FileType.values()) {
            if (fileType == FileType.HTML) continue;
            ClassPathResource resource = new ClassPathResource("schemas/" + fileType.getValue() + ".json");
            try (InputStream input = resource.getInputStream()) {
                schemas.put(fileType, registry.getSchema(input));
            } catch (IOException ex) {
                throw new UncheckedIOException(ex);
            }
        }
    }

    /** 读取项目的完整文稿。 */
    public Deck readDeck(String projectId) {
        return lockService.withProjectLock(projectId, () -> {
            // 1. 读取文稿资料和大纲
            Document<Meta> meta = readMeta(projectId);
            Document<Constraint> constraint = readConstraint(projectId);
            Document<Outline> outline = readOutline(projectId);

            // 2. 只组装大纲引用的页面，保留页序和缺失文件的空文档
            List<Deck.Slide> slides = new ArrayList<>();
            if (outline.getValue() != null) {
                for (String slideId : outline.getValue().slideIds()) {
                    slides.add(Deck.Slide.builder()
                            .slideId(slideId)
                            .spec(readSpec(projectId, slideId))
                            .html(readHtml(projectId, slideId))
                            .build());
                }
            }
            return Deck.builder().meta(meta).constraint(constraint).outline(outline).slides(slides).build();
        });
    }

    /** 读取项目元信息文档。 */
    public Document<Meta> readMeta(String projectId) {
        return read(pathService.meta(projectId), FileType.META, Meta.class);
    }

    /** 读取项目约束文档。 */
    public Document<Constraint> readConstraint(String projectId) {
        return read(pathService.constraint(projectId), FileType.CONSTRAINT, Constraint.class);
    }

    /** 读取项目大纲文档。 */
    public Document<Outline> readOutline(String projectId) {
        return read(pathService.outline(projectId), FileType.OUTLINE, Outline.class);
    }

    /** 读取指定幻灯片的规格文档。 */
    public Document<Spec> readSpec(String projectId, String slideId) {
        return read(pathService.slideSpec(projectId, slideId), FileType.SPEC, Spec.class);
    }

    /** 读取指定幻灯片的 HTML 文档。 */
    public Document<String> readHtml(String projectId, String slideId) {
        return read(pathService.slideHtml(projectId, slideId), FileType.HTML, String.class);
    }

    private <T> Document<T> read(Path path, FileType fileType, Class<T> type) {
        // 1. 源码、哈希和对象取自同一份原始字节
        byte[] bytes = fileGateway.readFile(path);
        if (bytes == null) return Document.<T>builder().build();
        String source = new String(bytes, StandardCharsets.UTF_8);
        Document.DocumentBuilder<T> document = Document.<T>builder()
                .source(source)
                .hash(HashUtil.contentHash(bytes));
        if (fileType == FileType.HTML) {
            return document.value(type.cast(source)).build();
        }

        // 2. 格式错误时保留原文供 read_deck 读取，访问 getContent() 时报告错误
        try {
            JsonNode json = objectMapper.readTree(bytes);
            if (schemas.get(fileType).validate(json).isEmpty()) {
                document.value(objectMapper.treeToValue(json, type));
            }
        } catch (JacksonException ex) {
            return document.build();
        }
        return document.build();
    }

    /** 校验目标文稿的基准内容哈希。 */
    public void checkBaseHash(String projectId, FileType fileType, String slideId, String baseHash) {
        Path path = pathService.document(projectId, fileType, slideId);
        byte[] bytes = fileGateway.readFile(path);
        if (!Objects.equals(baseHash, HashUtil.contentHash(bytes))) {
            throw fail(ErrorCode.CONTENT_CONFLICT);
        }
    }

    /** 校验指定幻灯片是否存在于当前大纲。 */
    public void checkSlideExist(String projectId, String slideId) {
        Outline outline = readOutline(projectId).getValue();
        if (outline == null || !outline.slideIds().contains(slideId)) {
            throw fail(ErrorCode.SLIDE_NOT_FOUND);
        }
    }

    /** 写入项目元信息文档。 */
    public Document<Meta> writeMeta(String projectId, Meta meta) {
        return write(pathService.meta(projectId), meta);
    }

    /** 写入项目约束文档。 */
    public Document<Constraint> writeConstraint(String projectId, Constraint constraint) {
        return write(pathService.constraint(projectId), constraint);
    }

    /** 写入项目大纲文档。 */
    public Document<Outline> writeOutline(String projectId, Outline outline) {
        return write(pathService.outline(projectId), outline);
    }

    /** 写入指定幻灯片的规格文档。 */
    public Document<Spec> writeSpec(String projectId, String slideId, Spec spec) {
        return write(pathService.slideSpec(projectId, slideId), spec);
    }

    /** 写入指定幻灯片的 HTML 文档。 */
    public Document<String> writeHtml(String projectId, String slideId, String html) {
        return write(pathService.slideHtml(projectId, slideId), html);
    }

    private <T> Document<T> write(Path path, T value) {
        // 1. HTML 按原文写入，其余文稿序列化为 JSON
        byte[] bytes = value instanceof String html ? html.getBytes(StandardCharsets.UTF_8) : objectMapper.writeValueAsBytes(value);
        fileGateway.replaceFile(path, bytes);

        // 2. 用同一份落盘字节构建文档快照
        return Document.<T>builder()
                .value(value)
                .source(new String(bytes, StandardCharsets.UTF_8))
                .hash(HashUtil.contentHash(bytes))
                .build();
    }

    /** 清理未被大纲引用的孤儿页面文件。 */
    public void cleanOrphanSlides(String projectId, Outline outline) {
        // 1. 大纲落盘后扫描项目目录
        Set<String> slideIds = outline.slideIds();
        Path directory = pathService.projectDirectory(projectId);
        List<String> names;
        try {
            names = fileGateway.listFileNames(directory);
        } catch (UncheckedIOException ex) {
            log.warn("大纲已保存，扫描孤儿页面失败，projectId={}", projectId, ex);
            return;
        }

        // 2. 清理大纲未引用的页面文件，失败时留待下次保存重试
        for (String name : names) {
            String slideId = pathService.slideIdFromFileName(name);
            if (slideId == null || slideIds.contains(slideId)) continue;
            try {
                fileGateway.deleteFile(directory.resolve(name));
            } catch (UncheckedIOException ex) {
                log.warn("大纲已保存，删除孤儿文件失败，projectId={}，file={}", projectId, name, ex);
            }
        }
    }

    /** 校验项目元信息结构。 */
    public void validateMeta(Meta meta) {
        validateJsonSchema(FileType.META, objectMapper.valueToTree(meta));
    }

    /** 校验项目约束结构。 */
    public void validateConstraint(Constraint constraint) {
        validateJsonSchema(FileType.CONSTRAINT, objectMapper.valueToTree(constraint));
    }

    /** 校验项目大纲结构与节点 ID 唯一性。 */
    public void validateOutline(Outline outline) {
        // 1. 校验大纲层级、节点字段和 ID 前缀
        validateJsonSchema(FileType.OUTLINE, objectMapper.valueToTree(outline));

        // 2. 按原始层级检查整份大纲，避免 ID 集合提前去重
        Set<String> nodeIds = new HashSet<>();
        validatePageIds(outline.getPages(), nodeIds);
        for (Outline.Chapter chapter : outline.getChapters()) {
            if (!nodeIds.add(chapter.getId())) {
                throw invalid("重复 chapter ID：" + chapter.getId());
            }
            validatePageIds(chapter.getPages(), nodeIds);
            for (Outline.Section section : chapter.getSections()) {
                if (!nodeIds.add(section.getId())) {
                    throw invalid("重复 section ID：" + section.getId());
                }
                validatePageIds(section.getPages(), nodeIds);
            }
        }
    }

    private void validatePageIds(List<Outline.Page> pages, Set<String> nodeIds) {
        for (Outline.Page page : pages) {
            if (!nodeIds.add(page.getId())) {
                throw invalid("重复 slide ID：" + page.getId());
            }
        }
    }

    /** 校验幻灯片规格结构。 */
    public void validateSpec(Spec spec) {
        validateJsonSchema(FileType.SPEC, objectMapper.valueToTree(spec));
    }

    /** 校验幻灯片 HTML 语法。 */
    public void validateHtml(String html) {
        Parser parser = Parser.htmlParser().setTrackErrors(1);
        parser.parseInput(html, "");
        if (!parser.getErrors().isEmpty()) {
            throw invalid(parser.getErrors().stream().map(ParseError::toString).collect(Collectors.joining("\n", "HTML 解析错误：\n", "")));
        }
    }

    private void validateJsonSchema(FileType fileType, JsonNode json) {
        List<Error> errors = schemas.get(fileType).validate(json);
        if (!errors.isEmpty()) {
            throw invalid(errors.stream().map(Error::toString).collect(Collectors.joining("\n", "JSON Schema 错误：\n", "")));
        }
    }
}
