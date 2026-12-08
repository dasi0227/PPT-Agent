package com.dasi.ppt.agent.domain.shared.service;

import com.dasi.ppt.agent.domain.project.model.enumeration.FileType;
import com.networknt.schema.*;
import com.networknt.schema.Error;
import lombok.RequiredArgsConstructor;
import org.jsoup.nodes.Document;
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
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static com.dasi.ppt.agent.domain.shared.constant.SystemConstant.DECK_SCHEMA_PATH_FORMAT;
import static com.dasi.ppt.agent.domain.shared.exception.BusinessException.illegal;
import static com.dasi.ppt.agent.domain.shared.exception.BusinessException.invalid;

@Service
@RequiredArgsConstructor
public class SchemaService {

    private final ObjectMapper objectMapper;
    private final Map<FileType, Schema> schemas = new EnumMap<>(FileType.class);

    // 静态代码块，将所有预先制定好的 file schema 一次性加载为内存对象来处理
    {
        SchemaRegistryConfig schemaRegistryConfig = SchemaRegistryConfig.builder().errorMessageKeyword("errorMessage").build();
        SchemaRegistry schemaRegistry = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12, builder -> builder.schemaRegistryConfig(schemaRegistryConfig));
        for (FileType fileType : FileType.values()) {
            if (fileType.equals(FileType.HTML)) continue;
            ClassPathResource schemaResource = new ClassPathResource(DECK_SCHEMA_PATH_FORMAT.formatted(fileType.getValue()));
            try (InputStream input = schemaResource.getInputStream()) {
                schemas.put(fileType, schemaRegistry.getSchema(input));
            } catch (IOException ex) {
                throw new UncheckedIOException(ex);
            }
        }
    }

    public void validate(FileType fileType, byte[] content) {
        if (fileType == FileType.HTML) {
            String html = new String(content, StandardCharsets.UTF_8);
            Parser parser = Parser.htmlParser().setTrackErrors(1);
            Document document = parser.parseInput(html, "");
            if (!parser.getErrors().isEmpty()) {
                throw invalid(parser.getErrors().stream().map(ParseError::toString).collect(Collectors.joining("\n", "HTML 解析错误：\n", "")));
            }
            if (document.head().children().isEmpty() && document.body().children().isEmpty()) {
                throw invalid("HTML 文档缺少内容元素");
            }
        } else {
            try {
                List<Error> errors = schemas.get(fileType).validate(objectMapper.readTree(content));
                if (!errors.isEmpty()) {
                    throw invalid(errors.stream().map(Error::toString).collect(Collectors.joining("\n", "JSON Schema 错误：\n", "")));
                }
            } catch (JacksonException ex) {
                throw invalid(fileType.getValue() + " 文件的 JSON 格式有误");
            }
        }
    }

    public <T> T decode(FileType fileType, byte[] bytes, Class<T> documentType) {
        if (bytes == null) return null;
        try {
            JsonNode json = objectMapper.readTree(bytes);
            if (!schemas.get(fileType).validate(json).isEmpty()) {
                throw illegal("文稿文件格式无效：" + fileType.getValue());
            }
            return objectMapper.treeToValue(json, documentType);
        } catch (JacksonException ex) {
            throw illegal("文稿文件格式无效：" + fileType.getValue());
        }
    }
}
