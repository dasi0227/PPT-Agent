package com.dasi.ppt.agent.domain.agent.service.input.entity;

import com.dasi.ppt.agent.domain.agent.service.run.entity.RunScope;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserInstruction {
    private static final Pattern INLINE_REFERENCE = Pattern.compile(
            "\\\\([\\\\「])|「(skill|component|slide):([A-Za-z0-9_-]+)」");

    private String text;
    private RunScope scope;
    private List<InputReference> references;

    public List<InputReference> getReferences() {
        return Objects.requireNonNullElse(references, List.of());
    }

    /** 将正文中的行内引用转换为模型标签。 */
    public String toPromptText() {
        return toPromptText(text);
    }

    /** 转换仅持有指令正文的提示词输入。 */
    public static String toPromptText(String text) {
        // 1. 一次扫描同时处理转义和资源引用，避免将转义后的字面量再次解析
        return INLINE_REFERENCE.matcher(text).replaceAll(match -> {
            if (match.group(1) != null) {
                return Matcher.quoteReplacement(match.group(1));
            }
            String tag = match.group(2) + "_id";
            return "<" + tag + ">" + match.group(3) + "</" + tag + ">";
        });
    }
}
