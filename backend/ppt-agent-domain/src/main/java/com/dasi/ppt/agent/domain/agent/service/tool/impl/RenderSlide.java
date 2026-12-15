package com.dasi.ppt.agent.domain.agent.service.tool.impl;

import com.dasi.ppt.agent.domain.agent.repository.IAgentRepository;
import com.dasi.ppt.agent.domain.agent.service.prompt.impl.PreviewPrompt;
import com.dasi.ppt.agent.domain.agent.service.run.entity.RunState;
import com.dasi.ppt.agent.domain.agent.service.tool.Tool;
import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolError;
import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolStatus;
import com.dasi.ppt.agent.domain.shared.entity.Appearance;
import com.dasi.ppt.agent.domain.shared.entity.Constraint;
import com.dasi.ppt.agent.domain.shared.entity.Meta;
import com.dasi.ppt.agent.domain.shared.entity.Spec;
import com.dasi.ppt.agent.domain.shared.enumeration.ErrorCode;
import com.dasi.ppt.agent.domain.shared.exception.BusinessException;
import com.dasi.ppt.agent.domain.shared.exception.GatewayException;
import com.dasi.ppt.agent.domain.shared.gateway.IFileGateway;
import com.dasi.ppt.agent.domain.shared.gateway.IJevGateway;
import com.dasi.ppt.agent.domain.shared.gateway.IRenderGateway;
import com.dasi.ppt.agent.domain.shared.service.DeckService;
import com.dasi.ppt.agent.domain.shared.service.LockService;
import com.dasi.ppt.agent.domain.shared.service.PathService;
import com.dasi.ppt.agent.domain.shared.service.RenderService;
import com.dasi.ppt.agent.domain.shared.util.HashUtil;
import com.dasi.ppt.agent.domain.shared.util.IdUtil;
import com.fasterxml.jackson.annotation.JsonIgnore;
import io.github.premocloud.typesafe.ScoreAnswer;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.experimental.SuperBuilder;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

@Slf4j
@Component("render_slide")
@RequiredArgsConstructor
public class RenderSlide implements Tool<RenderSlide.Request> {

    private final IAgentRepository agentRepository;
    private final LockService lockService;
    private final TransactionTemplate transactionTemplate;
    private final RenderService renderService;
    private final IRenderGateway renderGateway;
    private final IJevGateway jevGateway;
    private final IFileGateway fileGateway;
    private final PathService pathService;
    private final DeckService deckService;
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
        String slideId = request.getSlideId();
        boolean needAssess = Boolean.TRUE.equals(request.getNeedAssess());
        RunState runState = request.getToolContext().getRunState();
        String projectId = runState.getRunInfo().getProjectId();
        if (!runState.getRunScope().getSlideIds().contains(slideId)) {
            return Response.builder()
                    .toolStatus(ToolStatus.FAILED)
                    .toolError(ToolError.OUT_OF_SCOPE)
                    .reason("当前授权范围不包含目标页面：" + slideId)
                    .correction("请先调用 request_privilege 申请渲染该页面的权限，或仅渲染已授权范围内的页面。")
                    .build();
        }

        // 2. 读取渲染输入和评分所需的资料
        IRenderGateway.RenderRequest renderRequest;
        synchronized (lockService.projectLock(projectId)) {
            renderRequest = transactionTemplate.execute(transactionStatus -> {
                Appearance appearance = agentRepository.findRenderAppearance(projectId);
                return renderService.getRenderRequest(projectId, slideId, appearance);
            });
        }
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
            meta = deckService.readMeta(projectId).getValue();
            constraint = deckService.readConstraint(projectId).getValue();
            spec = deckService.readSpec(projectId, slideId).getValue();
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

        // 4. 保存截图，以实际送渲染的 HTML 记录本轮渲染基准
        String screenshotId = IdUtil.genScreenshotId();
        Path screenshotPath = pathService.screenshot(projectId, screenshotId);
        fileGateway.createFile(screenshotPath, screenshot);
        String htmlHash = HashUtil.contentHash(renderRequest.getHtml().getBytes(StandardCharsets.UTF_8));
        runState.getRenderBaselines().put(slideId, htmlHash);

        // 5. 按需请求 JEV 评分，三项评分齐全才返回，评分失败不影响截图结果
        Response.Preview preview = null;
        if (needAssess) {
            // 5.1 准备页面资料和本次渲染的截图
            PreviewPrompt.Input previewInput = PreviewPrompt.Input.builder()
                    .meta(meta)
                    .constraint(constraint)
                    .spec(spec)
                    .html(renderRequest.getHtml())
                    .screenshot(screenshot)
                    .build();
            try {
                // 5.2 三项评分均有有效答案时才组装评分结果
                Map<String, ScoreAnswer> scores = jevGateway.call(previewPrompt.assemble(previewInput)).getScores();
                ScoreAnswer contentCoverage = scores.get(previewPrompt.CONTENT_COVERAGE);
                ScoreAnswer expressionClarity = scores.get(previewPrompt.EXPRESSION_CLARITY);
                ScoreAnswer requirementAdherence = scores.get(previewPrompt.REQUIREMENT_ADHERENCE);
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
