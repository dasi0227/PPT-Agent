package com.dasi.ppt.agent.domain.agent.service.tool;

import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolType;
import com.networknt.schema.Schema;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SchemaRegistryConfig;
import com.networknt.schema.SpecificationVersion;
import org.springframework.ai.tool.definition.ToolDefinition;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Component
public class ToolRegistry {

    private static final String TOOL_DEFINITION_PATH_FORMAT = "tools/%s.json";

    private final Map<ToolType, ToolDefinition> toolDefinitions = new EnumMap<>(ToolType.class);
    private final Map<ToolType, Schema> toolSchemas = new EnumMap<>(ToolType.class);

    public ToolRegistry() {
        // 1. 统一配置 Schema 方言和自定义错误提示
        SchemaRegistryConfig config = SchemaRegistryConfig.builder().errorMessageKeyword("errorMessage").build();
        SchemaRegistry schemaRegistry = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12,
                builder -> builder.schemaRegistryConfig(config));

        // 2. 从同一份工具资源构建模型工具定义和参数校验 Schema
        for (ToolType toolType : ToolType.values()) {
            ClassPathResource toolResource = new ClassPathResource(TOOL_DEFINITION_PATH_FORMAT.formatted(toolType.getValue()));
            try (InputStream input = toolResource.getInputStream()) {
                JsonNode document = JsonMapper.shared().readTree(input);
                JsonNode inputSchema = document.required("inputSchema");
                ToolDefinition toolDefinition = ToolDefinition.builder()
                        .name(document.required("name").asString())
                        .description(document.required("description").asString())
                        .inputSchema(inputSchema.toString())
                        .build();
                toolDefinitions.put(toolType, toolDefinition);
                toolSchemas.put(toolType, schemaRegistry.getSchema(inputSchema));
            } catch (IOException ex) {
                throw new UncheckedIOException(ex);
            }
        }
    }

    /** 获取指定工具类型的工具定义。 */
    public ToolDefinition getToolDefinition(ToolType toolType) {
        return toolDefinitions.get(toolType);
    }

    /** 按枚举声明顺序获取指定工具的定义列表。 */
    public List<ToolDefinition> getToolDefinitions(Set<ToolType> toolTypes) {
        return toolDefinitions.entrySet().stream()
                .filter(entry -> toolTypes.contains(entry.getKey()))
                .map(Map.Entry::getValue)
                .toList();
    }

    /** 获取指定工具类型的参数校验 Schema。 */
    public Schema getToolSchema(ToolType toolType) {
        return toolSchemas.get(toolType);
    }
}
