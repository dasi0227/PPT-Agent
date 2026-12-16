package com.dasi.ppt.agent.domain.agent.service.action;

import com.dasi.ppt.agent.domain.agent.service.action.enumeration.ActionType;
import com.networknt.schema.Schema;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.EnumMap;
import java.util.Map;

@Component
public class ActionRegistry {

    private static final String OUTPUT_SCHEMA_PATH_FORMAT = "actions/%s.json";

    private final Map<ActionType, Schema> outputSchemas = new EnumMap<>(ActionType.class);

    public ActionRegistry() {
        // 1. 统一配置模型输出 Schema 的方言
        SchemaRegistry schemaRegistry = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12);

        // 2. 按操作类型加载并缓存模型输出 Schema
        for (ActionType actionType : ActionType.values()) {
            ClassPathResource schemaResource = new ClassPathResource(OUTPUT_SCHEMA_PATH_FORMAT.formatted(actionType.getValue()));
            try (InputStream input = schemaResource.getInputStream()) {
                outputSchemas.put(actionType, schemaRegistry.getSchema(input));
            } catch (IOException ex) {
                throw new UncheckedIOException(ex);
            }
        }
    }

    /** 获取指定操作类型的模型输出 Schema。 */
    public Schema getOutputSchema(ActionType actionType) {
        return outputSchemas.get(actionType);
    }
}
