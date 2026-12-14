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
            ClassPathResource resource = new ClassPathResource("deck/" + fileType.getValue() + ".json");
            try (InputStream input = resource.getInputStream()) {
                schemas.put(fileType, registry.getSchema(input));
            } catch (IOException ex) {
                throw new UncheckedIOException(ex);
            }
        }
    }

    public Deck readDeck(String projectId) {
        synchronized (lockService.projectLock(projectId)) {
            // 1. 读取文稿资料和大纲
            Document<Meta> meta = readMeta(projectId);
            Document<Constraint> constraint = readConstraint(projectId);
            Document<Outline> outline = readOutline(projectId);

            // 2. 只组装大纲引用的页面，保留页序和缺失文件的空文档
            List<Deck.Slide> slides = new ArrayList<>();
            if (outline.getContent() != null) {
                for (String slideId : outline.getContent().slideIds()) {
                    slides.add(Deck.Slide.builder()
                            .slideId(slideId)
                            .spec(readSpec(projectId, slideId))
                            .html(readHtml(projectId, slideId))
                            .build());
                }
            }
            return Deck.builder().meta(meta).constraint(constraint).outline(outline).slides(slides).build();
        }
    }

    public Document<Meta> readMeta(String projectId) {
        return read(pathService.meta(projectId), FileType.META, Meta.class);
    }

    public Document<Constraint> readConstraint(String projectId) {
        return read(pathService.constraint(projectId), FileType.CONSTRAINT, Constraint.class);
    }

    public Document<Outline> readOutline(String projectId) {
        return read(pathService.outline(projectId), FileType.OUTLINE, Outline.class);
    }

    public Document<Spec> readSpec(String projectId, String slideId) {
        return read(pathService.slideSpec(projectId, slideId), FileType.SPEC, Spec.class);
    }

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
            return document.content(type.cast(source)).build();
        }

        // 2. 格式错误时保留原文供 read_deck 读取，访问 getContent() 时报告错误
        try {
            JsonNode json = objectMapper.readTree(bytes);
            if (schemas.get(fileType).validate(json).isEmpty()) {
                document.content(objectMapper.treeToValue(json, type));
            }
        } catch (JacksonException ex) {
            return document.build();
        }
        return document.build();
    }

    public String writeMeta(String projectId, String baseHash, Meta meta) {
        return write(projectId, FileType.META, null, baseHash, meta);
    }

    public String writeConstraint(String projectId, String baseHash, Constraint constraint) {
        return write(projectId, FileType.CONSTRAINT, null, baseHash, constraint);
    }

    public String writeOutline(String projectId, String baseHash, Outline outline) {
        // 1. 大纲成功落盘后才可以删除页面
        String hash = write(projectId, FileType.OUTLINE, null, baseHash, outline);

        // 2. 每次保存都重试清理孤儿文件，清理失败不撤销已生效的大纲
        Set<String> slideIds = outline.slideIds();
        Path directory = pathService.projectDirectory(projectId);
        List<String> names;
        try {
            names = fileGateway.listFileNames(directory);
        } catch (UncheckedIOException ex) {
            log.warn("大纲已保存，扫描孤儿页面失败，projectId={}", projectId, ex);
            return hash;
        }
        for (String name : names) {
            String slideId = pathService.slideIdFromFileName(name);
            if (slideId == null || slideIds.contains(slideId)) continue;
            try {
                fileGateway.deleteFile(directory.resolve(name));
            } catch (UncheckedIOException ex) {
                log.warn("大纲已保存，删除孤儿文件失败，projectId={}，file={}", projectId, name, ex);
            }
        }
        return hash;
    }

    public String writeSpec(String projectId, String slideId, String baseHash, Spec spec) {
        return write(projectId, FileType.SPEC, slideId, baseHash, spec);
    }

    public String writeHtml(String projectId, String slideId, String baseHash, String html) {
        return write(projectId, FileType.HTML, slideId, baseHash, html);
    }

    private String write(String projectId, FileType fileType, String slideId, String baseHash, Object content) {
        // 1. 在调用方持有项目锁时重新读取磁盘基准
        Path path = pathService.document(projectId, fileType, slideId);
        byte[] before = fileGateway.readFile(path);
        if (!Objects.equals(baseHash, HashUtil.contentHash(before))) {
            throw fail(ErrorCode.CONTENT_CONFLICT);
        }

        // 2. 校验最终内容，按校验过的结构生成文件字节
        byte[] bytes;
        if (fileType == FileType.HTML) {
            String html = (String) content;
            validateHtml(html);
            bytes = html.getBytes(StandardCharsets.UTF_8);
        } else {
            JsonNode json = objectMapper.valueToTree(content);
            validateJson(fileType, json);
            bytes = objectMapper.writeValueAsBytes(json);
        }

        // 3. 保存单页内容时复核页面仍在当前大纲中
        if (fileType == FileType.SPEC || fileType == FileType.HTML) {
            Outline outline = readOutline(projectId).getContent();
            if (outline == null || !outline.slideIds().contains(slideId)) {
                throw fail(ErrorCode.SLIDE_NOT_FOUND);
            }
        }

        // 4. 原子替换文件并返回本次写入的哈希
        fileGateway.replaceFile(path, bytes);
        return HashUtil.contentHash(bytes);
    }

    public void validateMeta(Meta meta) {
        validateJson(FileType.META, objectMapper.valueToTree(meta));
    }

    public void validateConstraint(Constraint constraint) {
        validateJson(FileType.CONSTRAINT, objectMapper.valueToTree(constraint));
    }

    public void validateOutline(Outline outline) {
        validateJson(FileType.OUTLINE, objectMapper.valueToTree(outline));
    }

    public void validateSpec(Spec spec) {
        validateJson(FileType.SPEC, objectMapper.valueToTree(spec));
    }

    public void validateHtml(String html) {
        Parser parser = Parser.htmlParser().setTrackErrors(1);
        org.jsoup.nodes.Document document = parser.parseInput(html, "");
        if (!parser.getErrors().isEmpty()) {
            throw invalid(parser.getErrors().stream().map(ParseError::toString)
                    .collect(Collectors.joining("\n", "HTML 解析错误：\n", "")));
        }
        if (document.head().children().isEmpty() && document.body().children().isEmpty()) {
            throw invalid("HTML 文档缺少内容元素");
        }
    }

    private void validateJson(FileType fileType, JsonNode json) {
        List<Error> errors = schemas.get(fileType).validate(json);
        if (!errors.isEmpty()) {
            throw invalid(errors.stream().map(Error::toString)
                    .collect(Collectors.joining("\n", "JSON Schema 错误：\n", "")));
        }
    }
}
