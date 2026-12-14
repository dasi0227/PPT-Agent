package com.dasi.ppt.agent.interfaces.controller.file;

import com.dasi.ppt.agent.domain.project.service.AttachmentService;
import com.dasi.ppt.agent.domain.project.service.FileOpenService;
import com.dasi.ppt.agent.domain.project.service.ThumbnailService;
import com.dasi.ppt.agent.domain.shared.enumeration.ErrorCode;
import com.dasi.ppt.agent.domain.shared.exception.GatewayException;
import com.dasi.ppt.agent.interfaces.controller.IdVo;
import com.dasi.ppt.agent.interfaces.controller.file.dto.OpenProjectFileDto;
import com.dasi.ppt.agent.interfaces.controller.file.dto.UploadAttachmentDto;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.DigestUtils;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;

@Slf4j
@RestController
@RequiredArgsConstructor
public class FileController {

    private final AttachmentService attachmentService;
    private final ThumbnailService thumbnailService;
    private final FileOpenService fileOpenService;

    @GetMapping("/projects/{projectId}/slides/{slideId}/thumbnail")
    public ResponseEntity<byte[]> readThumbnail(@PathVariable String projectId, @PathVariable String slideId) {
        try {
            byte[] image = thumbnailService.readThumbnail(projectId, slideId);
            if (image == null) return ResponseEntity.notFound().build();
            return ResponseEntity.ok()
                    .contentType(MediaType.parseMediaType("image/webp"))
                    .cacheControl(CacheControl.noCache().cachePrivate())
                    .eTag(DigestUtils.md5DigestAsHex(image))
                    .body(image);
        } catch (GatewayException ex) {
            if (ex.getErrorCode() != ErrorCode.RENDER_UNAVAILABLE) {
                throw ex;
            }
            log.warn("缩略图渲染失败，项目 {}，幻灯片 {}", projectId, slideId, ex);
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).build();
        }
    }

    @GetMapping("/projects/{projectId:[a-zA-Z0-9_-]+}/attachments/{attachmentId:[a-zA-Z0-9_-]+}")
    public ResponseEntity<byte[]> readAttachment(@PathVariable String projectId, @PathVariable String attachmentId) {
        byte[] image = attachmentService.readAttachment(projectId, attachmentId);
        if (image == null) return ResponseEntity.notFound().build();
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_PNG)
                .body(image);
    }

    @PostMapping(value = "/attachments/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public IdVo uploadAttachment(@Valid @ModelAttribute UploadAttachmentDto request) throws IOException {
        return IdVo.builder()
                .id(attachmentService.uploadAttachment(request.getProjectId(), request.getFile().getBytes()))
                .build();
    }

    @PostMapping("/files/open")
    public void openFile(@Valid @RequestBody OpenProjectFileDto request) {
        fileOpenService.openFile(request.getProjectId(), request.getFileName());
    }
}
