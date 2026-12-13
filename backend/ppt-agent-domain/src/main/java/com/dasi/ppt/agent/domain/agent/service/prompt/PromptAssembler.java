package com.dasi.ppt.agent.domain.agent.service.prompt;

import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

public abstract class PromptAssembler<I, O> {

    protected static String loadFileContent(String filePath) {
        try {
            String markdown = new ClassPathResource("prompts/" + filePath).getContentAsString(StandardCharsets.UTF_8);
            // 跳过两行 --- 之间的 YAML 头部
            return markdown.split("(?m)^---$", 3)[2].strip();
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    protected static String wrapContentInTag(String tag, String content) {
        String escaped = content.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
        return "<" + tag + ">\n" + escaped + "\n</" + tag + ">";
    }

    public abstract O assemble(I input);
}
