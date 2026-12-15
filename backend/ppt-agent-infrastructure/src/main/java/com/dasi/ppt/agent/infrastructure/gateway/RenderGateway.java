package com.dasi.ppt.agent.infrastructure.gateway;

import com.dasi.ppt.agent.domain.shared.entity.Appearance;
import com.dasi.ppt.agent.domain.shared.enumeration.ErrorCode;
import com.dasi.ppt.agent.domain.shared.exception.GatewayException;
import com.dasi.ppt.agent.domain.shared.gateway.IRenderGateway;
import com.dasi.ppt.agent.domain.shared.gateway.IRenderGateway.ExportRequest.ExportSlide;
import org.jsoup.Jsoup;
import org.jsoup.nodes.DataNode;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.springframework.util.FileSystemUtils;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.BufferedInputStream;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CancellationException;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

import static com.dasi.ppt.agent.domain.shared.exception.BusinessException.invalid;

@Component
public class RenderGateway implements IRenderGateway {

    private static final String NODE_EXECUTABLE = "node";
    private static final String WORKER_SCRIPT = "render-worker/worker.mjs";
    private static final int RENDER_TIMEOUT_SECONDS = 60;
    private static final Pattern CSS_REFERENCE = Pattern.compile("(?i)(?:url\\(\\s*|@import\\s+)[\"']?([^\"')\\s]+)");
    private static final Pattern URL_SCHEME_PREFIX = Pattern.compile("^[a-zA-Z][a-zA-Z0-9+.-]*:");

    private final ObjectMapper objectMapper;
    private final String baseCss;
    private final String decorations;

    public RenderGateway(ObjectMapper objectMapper) throws IOException {
        this.objectMapper = objectMapper;
        this.baseCss = new ClassPathResource("render/base.css").getContentAsString(StandardCharsets.UTF_8);
        this.decorations = new ClassPathResource("render/decorations.js").getContentAsString(StandardCharsets.UTF_8);
    }

    @Override
    public RenderResult render(RenderRequest request) {
        // 1. 创建本次截图的工作目录
        Path directory;
        try {
            directory = Files.createTempDirectory("ppt-render-");
        } catch (IOException ex) {
            throw new GatewayException(ErrorCode.RENDER_UNAVAILABLE, "无法创建渲染工作目录", ex);
        }
        try {
            // 2. 组装单页 HTML、样式和装饰参数，写入 worker 请求
            Appearance appearance = request.getAppearance();
            String css = styles(appearance.getThemeCss());
            Map<String, Object> frame = commonFrame(request.getTotalPages(), request.getDeckTitle(), appearance);
            frame.put("slide_id", request.getSlideId());
            frame.put("ordinal", request.getPageNumber());
            frame.put("chapter", request.getChapterTitle() == null ? null : Map.of("title", request.getChapterTitle()));
            Path screenshotPath = directory.resolve("slide.png");
            Map<String, Object> renderJob = Map.of("type", "snapshot",
                    "html", html(request.getHtml(), css),
                    "frame", frame,
                    "styles", css,
                    "decorations_js", decorations,
                    "screenshot_path", screenshotPath.toString());
            Path requestPath = directory.resolve("request.json");
            Files.write(requestPath, objectMapper.writeValueAsBytes(renderJob));

            // 3. 等待 worker 退出，超时或中断时回收进程树
            Path responsePath = directory.resolve("response.json");
            Process process = workerProcess("--job", requestPath.toString()).redirectOutput(responsePath.toFile()).start();
            try {
                if (!process.waitFor(RENDER_TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                    throw new IOException("渲染进程超时");
                }
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                throw new CancellationException();
            } finally {
                if (process.isAlive()) {
                    process.descendants().forEach(ProcessHandle::destroyForcibly);
                    process.destroyForcibly();
                }
            }

            // 4. 解析 worker 响应并返回截图和版面检查结果
            byte[] response = Files.readAllBytes(responsePath);
            if (response.length == 0) throw new IOException("渲染进程未返回结果");
            JsonNode workerResponse;
            try {
                workerResponse = objectMapper.readTree(response);
            } catch (JacksonException ex) {
                throw new GatewayException(ErrorCode.RENDER_UNAVAILABLE, "无法解析渲染进程返回的结果", ex);
            }
            if (!workerResponse.path("ok").asBoolean()) {
                throw new GatewayException(ErrorCode.RENDER_UNAVAILABLE, workerResponse.path("error").asString("渲染失败"));
            }
            JsonNode diagnostics = workerResponse.path("diagnostics");
            List<String> issues = new ArrayList<>();
            for (String diagnosticField : List.of("out_of_bounds", "text_clipping", "failed_resources", "console_errors")) {
                for (JsonNode diagnostic : diagnostics.path(diagnosticField)) {
                    issues.add(diagnosticField + ": " + diagnostic.toString());
                }
            }
            return RenderResult.builder()
                    .screenshot(Files.readAllBytes(screenshotPath))
                    .layoutIssues(issues)
                    .build();
        } catch (IOException ex) {
            throw new GatewayException(ErrorCode.RENDER_UNAVAILABLE, "无法取得页面截图", ex);
        } finally {
            FileSystemUtils.deleteRecursively(directory.toFile());
        }
    }

    @Override
    public byte[] compress(byte[] screenshot) {
        try {
            // 1. 解码渲染器返回的截图
            BufferedImage source = ImageIO.read(new ByteArrayInputStream(screenshot));
            if (source == null) {
                throw new GatewayException(ErrorCode.RENDER_UNAVAILABLE, "无法解码页面截图");
            }

            // 2. 将 16:9 画布缩放为固定尺寸的缩略图
            BufferedImage thumbnail = new BufferedImage(512, 288, BufferedImage.TYPE_INT_ARGB);
            Graphics2D graphics = thumbnail.createGraphics();
            try {
                graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                graphics.drawImage(source, 0, 0, thumbnail.getWidth(), thumbnail.getHeight(), null);
            } finally {
                graphics.dispose();
            }

            // 3. 编码为 WebP
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            if (!ImageIO.write(thumbnail, "webp", output)) {
                throw new GatewayException(ErrorCode.RENDER_UNAVAILABLE, "WebP 编码器不可用");
            }
            return output.toByteArray();
        } catch (IOException ex) {
            throw new GatewayException(ErrorCode.RENDER_UNAVAILABLE, "无法生成页面缩略图", ex);
        }
    }

    @Override
    public ExportResult export(ExportRequest request) {
        // 1. 组装整稿公共样式、装饰参数和各页 HTML
        Appearance appearance = request.getAppearance();
        String css = styles(appearance.getThemeCss());
        List<Map<String, Object>> pages = new ArrayList<>();
        for (ExportSlide slide : request.getSlides()) {
            Map<String, Object> page = new LinkedHashMap<>();
            page.put("id", slide.getSlideId());
            page.put("title", slide.getTitle());
            page.put("chapter", slide.getChapterTitle());
            page.put("html", html(slide.getHtml(), css));
            pages.add(page);
        }
        Map<String, Object> frame = commonFrame(pages.size(), request.getDeckTitle(), appearance);
        Map<String, Object> exportJob = Map.of("format", request.getFormat().getValue(), "title", request.getProjectName(),
                "frame", frame, "pages", pages,
                "styles", css, "decorations_js", decorations);

        // 2. 启动导出进程并写入请求
        Process process;
        try {
            process = workerProcess("--export").start();
        } catch (IOException ex) {
            throw new GatewayException(ErrorCode.RENDER_UNAVAILABLE, "无法生成导出文件", ex);
        }
        boolean streamTransferred = false;
        try {
            try (OutputStream stdin = process.getOutputStream()) {
                objectMapper.writeValue(stdin, exportJob);
            }
            // 3. 读取长度前缀和 JSON 文件信息，将剩余成品流交给调用方
            DataInputStream exportStream = new DataInputStream(new BufferedInputStream(process.getInputStream()));
            int headerLength = exportStream.readInt();
            if (headerLength < 0) throw new IOException("无效的导出文件头长度");
            byte[] header = exportStream.readNBytes(headerLength);
            if (header.length != headerLength) throw new IOException("导出文件头不完整");
            JsonNode exportHeader = objectMapper.readTree(header);
            ExportResult result = ExportResult.builder()
                    .filename(exportHeader.required("filename").asString())
                    .size(exportHeader.required("size").asLong())
                    .content(exportStream)
                    .build();
            streamTransferred = true;
            return result;
        } catch (IOException | JacksonException ex) {
            throw new GatewayException(ErrorCode.RENDER_UNAVAILABLE, "无法生成导出文件", ex);
        } finally {
            if (!streamTransferred) process.destroy();
        }
    }

    private String html(String sourceHtml, String css) {
        Document document = Jsoup.parse(sourceHtml);
        document.outputSettings().prettyPrint(false);
        document.select("link#base-link, link#theme-link, link[href$=/common/base.css], link[href$=/common/tokens.css]").remove();
        Element base = document.selectFirst("base[href]");
        boolean remoteBase = base != null && base.attr("href").matches("(?i)^(?:https?:)?//.+");
        for (Element element : document.select("[src], [href], [poster], object[data], [style], style")) {
            for (String attribute : List.of("src", "href", "poster")) {
                if (element.hasAttr(attribute)) checkReference(element.attr(attribute), remoteBase);
            }
            if (element.normalName().equals("object")) checkReference(element.attr("data"), remoteBase);
            String inlineCss = element.normalName().equals("style") ? element.data() : element.attr("style");
            checkCssReferences(inlineCss, remoteBase);
        }
        checkCssReferences(css, remoteBase);
        document.head().prependElement("style").appendChild(new DataNode(css));
        // 同一份页面既会进入本地离线播放器，也会进入 worker 的隔离 iframe。
        document.head().prependElement("meta").attr("http-equiv", "Content-Security-Policy").attr("content",
                "default-src https: http: data: blob:; script-src https: http: data: blob: 'unsafe-inline'; "
                + "style-src https: http: data: 'unsafe-inline'; object-src 'none'; base-uri https: http:");
        return "<!doctype html>" + document.selectFirst("html").outerHtml();
    }

    private void checkCssReferences(String css, boolean remoteBase) {
        CSS_REFERENCE.matcher(css).results()
                .forEach(match -> checkReference(match.group(1), remoteBase));
    }

    private void checkReference(String reference, boolean remoteBase) {
        String url = reference.strip();
        if (url.isEmpty() || url.startsWith("#")) return;
        if (url.regionMatches(true, 0, "file:", 0, 5)
                || url.matches("^[A-Za-z]:[/\\\\].*") || url.startsWith("\\\\")
                || (!remoteBase && !url.startsWith("//") && !URL_SCHEME_PREFIX.matcher(url).find())) {
            throw invalid("幻灯片引用了无法随文稿导出的文件：" + url);
        }
    }

    private String styles(String themeCss) {
        String css = themeCss == null ? baseCss : baseCss + "\n" + themeCss;
        return css.replaceAll("(?i)</style", "<\\\\/style");
    }

    private Map<String, Object> commonFrame(int totalPages, String deckTitle, Appearance appearance) {
        Map<String, Object> frame = new LinkedHashMap<>();
        frame.put("canvas", Map.of("width", 1920, "height", 1080, "aspect_ratio", "16:9"));
        frame.put("total", totalPages);
        frame.put("deck_title", deckTitle);
        frame.put("decorations", appearance.getPositions());
        byte[] logo = appearance.getLogo();
        frame.put("logo", logo == null ? null : Map.of("src", "data:image/png;base64," + Base64.getEncoder().encodeToString(logo)));
        return frame;
    }

    private ProcessBuilder workerProcess(String... arguments) {
        List<String> command = new ArrayList<>(List.of(NODE_EXECUTABLE, Path.of(WORKER_SCRIPT).toAbsolutePath().toString()));
        command.addAll(List.of(arguments));
        ProcessBuilder builder = new ProcessBuilder(command).redirectError(ProcessBuilder.Redirect.INHERIT);
        if ("1".equals(System.getenv("PPT_RENDER_ELECTRON"))) {
            builder.environment().put("ELECTRON_RUN_AS_NODE", "1");
        }
        return builder;
    }
}
