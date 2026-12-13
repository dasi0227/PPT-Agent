package com.dasi.ppt.agent.domain.agent.service.tool.impl;

import com.dasi.ppt.agent.domain.agent.service.prompt.impl.PreviewPrompt;
import com.dasi.ppt.agent.domain.agent.service.run.entity.RunState;
import com.dasi.ppt.agent.domain.agent.service.tool.Tool;
import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolError;
import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolStatus;
import com.dasi.ppt.agent.domain.gateway.IFileGateway;
import com.dasi.ppt.agent.domain.gateway.IJevGateway;
import com.dasi.ppt.agent.domain.gateway.IRenderGateway;
import com.dasi.ppt.agent.domain.project.model.entity.Constraint;
import com.dasi.ppt.agent.domain.project.model.entity.Meta;
import com.dasi.ppt.agent.domain.project.model.entity.Spec;
import com.dasi.ppt.agent.domain.project.service.ThumbnailService;
import com.dasi.ppt.agent.domain.shared.enumeration.ErrorCode;
import com.dasi.ppt.agent.domain.shared.enumeration.FileType;
import com.dasi.ppt.agent.domain.shared.exception.BusinessException;
import com.dasi.ppt.agent.domain.shared.exception.GatewayException;
import com.dasi.ppt.agent.domain.shared.service.PathService;
import com.dasi.ppt.agent.domain.shared.service.SchemaService;
import com.dasi.ppt.agent.domain.shared.util.IdUtil;
import com.fasterxml.jackson.annotation.JsonIgnore;
import io.github.premocloud.typesafe.Score;
import io.github.premocloud.typesafe.ScoreAnswer;
import io.github.premocloud.typesafe.TypeSafeQuestion;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.experimental.SuperBuilder;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

@Slf4j
@Component("render_slide")
@RequiredArgsConstructor
public class RenderSlide implements Tool<RenderSlide.Request> {

    private static final String CONTENT_COVERAGE = "content_coverage";
    private static final String EXPRESSION_CLARITY = "expression_clarity";
    private static final String REQUIREMENT_ADHERENCE = "requirement_adherence";

    // 三道 0 至 3 分的打分题，四个等级自低到高排列
    private static final Map<String, TypeSafeQuestion> PREVIEW_QUESTIONS = Map.of(
            CONTENT_COVERAGE, Score.of(
                    "How fully does the slide present its intended message and required supporting material?",
                    "Misses the intended message or most of the required material",
                    "Covers part of the message with major gaps",
                    "Covers the message with minor gaps",
                    "Fully presents the message and all required supporting material"),
            EXPRESSION_CLARITY, Score.of(
                    "How easily can the audience understand the message from the wording, reading order, and visual hierarchy?",
                    "Confusing wording, reading order, or hierarchy; the message is hard to find",
                    "Understandable only with noticeable effort",
                    "Clear overall with minor friction",
                    "Immediately clear wording, reading order, and visual hierarchy"),
            REQUIREMENT_ADHERENCE, Score.of(
                    "How closely does the rendered slide follow the explicit requirements in meta, constraint, and spec that apply to this page?",
                    "Violates most of the applicable explicit requirements",
                    "Meets some requirements but misses key ones",
                    "Meets nearly all requirements with minor deviations",
                    "Follows all applicable explicit requirements"));

    private final ThumbnailService thumbnailService;
    private final IRenderGateway renderGateway;
    private final IJevGateway jevGateway;
    private final IFileGateway fileGateway;
    private final PathService pathService;
    private final SchemaService schemaService;
    private final PreviewPrompt previewPrompt;

    @Getter
    @SuperBuilder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Request extends Tool.ToolRequest {
        private String slideId;
        private Boolean needAssess;
    }

    @Getter
    @SuperBuilder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Response extends Tool.ToolResponse {
        @JsonIgnore
        private byte[] screenshot;
        private String screenshotId;
        private List<String> diagnostics;
        private Preview preview;

        @Getter
        @Builder
        @AllArgsConstructor
        @NoArgsConstructor
        public static class Preview {
            private double contentCoverage;
            private double expressionClarity;
            private double requirementAdherence;
        }
    }

    @Override
    public Response execute(Request request) {
        // 1. 解析上下文并校验当前页面是否在 Run 授权范围内
        String projectId = request.getToolContext().getProjectId();
        String slideId = request.getSlideId();
        boolean needAssess = Boolean.TRUE.equals(request.getNeedAssess());
        RunState runState = request.getToolContext().getRunState();
        if (!runState.getRunScope().getSlideIds().contains(slideId)) {
            return Response.builder()
                    .toolStatus(ToolStatus.FAILED)
                    .toolError(ToolError.OUT_OF_SCOPE)
                    .reason("当前授权范围不包含目标页面：" + slideId)
                    .correction("请先调用 request_privilege 申请渲染该页面的权限，或仅渲染已授权范围内的页面。")
                    .build();
        }

        // 2. 读取渲染输入和评分所需的资料
        IRenderGateway.RenderRequest renderRequest = thumbnailService.getRenderRequest(projectId, slideId);
        if (renderRequest == null) {
            return Response.builder()
                    .toolStatus(ToolStatus.FAILED)
                    .toolError(ToolError.NOT_FOUND)
                    .reason("页面不在当前大纲中或尚未创建 HTML：" + slideId)
                    .correction("请核对当前 outline 中的 slide_id，或先调用 edit_html 创建该页面的 HTML 后再渲染。")
                    .build();
        }

        Meta meta = null;
        Constraint constraint = null;
        Spec spec = null;
        if (needAssess) {
            meta = schemaService.decode(FileType.META, fileGateway.readFile(pathService.meta(projectId)), Meta.class);
            constraint = schemaService.decode(FileType.CONSTRAINT, fileGateway.readFile(pathService.constraint(projectId)), Constraint.class);
            spec = schemaService.decode(FileType.SPEC, fileGateway.readFile(pathService.slideSpec(projectId, slideId)), Spec.class);
        }

        // 3. 调用渲染网关生成截图与版面检查结果
        IRenderGateway.RenderResult renderResult;
        try {
            renderResult = renderGateway.render(renderRequest);
        } catch (GatewayException | BusinessException ex) {
            if (ex instanceof BusinessException business && business.getErrorCode() != ErrorCode.INVALID_ARGUMENT
                    || ex instanceof GatewayException gateway && gateway.getErrorCode() != ErrorCode.RENDER_UNAVAILABLE) {
                throw ex;
            }
            return Response.builder()
                    .toolStatus(ToolStatus.FAILED)
                    .toolError(ToolError.RENDER_FAILED)
                    .reason(ex.getMessage())
                    .correction("请根据 reason 检查页面 HTML 后重试；若为渲染服务暂时不可用，请稍后重试。")
                    .build();
        }
        byte[] screenshot = renderResult.getScreenshot();

        // 4. 保存截图，screenshot_id 随工具结果落库，作为截图索引
        String screenshotId = IdUtil.genScreenshotId();
        Path screenshotPath = pathService.screenshot(projectId, screenshotId);
        fileGateway.createFile(screenshotPath, screenshot);

        // 5. 按需请求 JEV 评分，三项评分齐全才返回，评分失败不影响截图结果
        Response.Preview preview = null;
        if (needAssess) {
            // 5.1 拼装评估文本并连同截图与三道打分题交给 JEV
            PreviewPrompt.Input previewInput = PreviewPrompt.Input.builder()
                    .meta(meta)
                    .constraint(constraint)
                    .spec(spec)
                    .html(renderRequest.getHtml())
                    .build();
            IJevGateway.JevRequest jevRequest = IJevGateway.JevRequest.builder()
                    .text(previewPrompt.assemble(previewInput))
                    .image(screenshot)
                    .questions(PREVIEW_QUESTIONS)
                    .build();
            try {
                // 5.2 三项评分均有有效答案时才组装评分结果
                Map<String, ScoreAnswer> scores = jevGateway.evaluate(jevRequest).getScores();
                ScoreAnswer contentCoverage = scores.get(CONTENT_COVERAGE);
                ScoreAnswer expressionClarity = scores.get(EXPRESSION_CLARITY);
                ScoreAnswer requirementAdherence = scores.get(REQUIREMENT_ADHERENCE);
                if (contentCoverage != null && expressionClarity != null && requirementAdherence != null) {
                    double coverage = contentCoverage.score();
                    double clarity = expressionClarity.score();
                    double adherence = requirementAdherence.score();
                    if (Double.isFinite(coverage) && coverage >= 0.0 && coverage <= 3.0
                            && Double.isFinite(clarity) && clarity >= 0.0 && clarity <= 3.0
                            && Double.isFinite(adherence) && adherence >= 0.0 && adherence <= 3.0) {
                        preview = Response.Preview.builder()
                                .contentCoverage(coverage)
                                .expressionClarity(clarity)
                                .requirementAdherence(adherence)
                                .build();
                    }
                }
            } catch (GatewayException ex) {
                if (ex.getErrorCode() != ErrorCode.JEV_CALL_FAILED) {
                    throw ex;
                }
                log.warn("页面评分失败，仅返回截图：slideId={}，原因：{}", slideId, ex.getMessage());
            }
        }

        // 6. 返回截图、版面检查结果与可选评分
        return Response.builder()
                .toolStatus(ToolStatus.COMPLETED)
                .screenshot(screenshot)
                .screenshotId(screenshotId)
                .diagnostics(renderResult.getLayoutIssues())
                .preview(preview)
                .build();
    }
}
