package com.example.subject_competition_management_system.controller;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@CrossOrigin(origins = "*", maxAge = 3600)
@RestController
@RequestMapping("/api/files")
public class FileController {

    @Value("${app.upload.dir:uploads}")
    private String uploadDir;

    @Value("${app.upload.max-file-size-bytes:10485760}")
    private long maxFileSizeBytes;

    @Value("${app.upload.allowed-extensions:jpg,jpeg,png,gif,webp,pdf}")
    private String allowedExtensionsConfig;

    @Value("${app.upload.allowed-content-types:image/jpeg,image/png,image/gif,image/webp,application/pdf}")
    private String allowedContentTypesConfig;

    @PostMapping("/upload")
    public ResponseEntity<?> uploadFile(@RequestParam("file") MultipartFile file) {
        if (file.isEmpty()) {
            return ResponseEntity.badRequest().body("文件为空");
        }

        if (file.getSize() > maxFileSizeBytes) {
            return ResponseEntity.badRequest().body("文件大小超出限制");
        }

        try {
            String originalFilename = StringUtils.cleanPath(file.getOriginalFilename() == null ? "" : file.getOriginalFilename());
            if (originalFilename.contains("..")) {
                return ResponseEntity.badRequest().body("文件名不合法");
            }

            String extension = resolveExtension(originalFilename);
            if (extension.isEmpty() || !getAllowedExtensions().contains(extension)) {
                return ResponseEntity.badRequest().body("文件类型不支持");
            }

            String contentType = file.getContentType();
            if (contentType == null || !getAllowedContentTypes().contains(contentType.toLowerCase(Locale.ROOT))) {
                return ResponseEntity.badRequest().body("文件内容类型不支持");
            }

            Path uploadPath = Paths.get(uploadDir).toAbsolutePath().normalize();
            if (!Files.exists(uploadPath)) {
                Files.createDirectories(uploadPath);
            }

            String filename = UUID.randomUUID() + "." + extension;

            Path filePath = uploadPath.resolve(filename).normalize();
            if (!filePath.startsWith(uploadPath)) {
                return ResponseEntity.badRequest().body("文件路径不合法");
            }
            Files.copy(file.getInputStream(), filePath, StandardCopyOption.REPLACE_EXISTING);

            String fileUrl = "/api/files/view/" + filename;
            return ResponseEntity.ok(fileUrl);

        } catch (IOException e) {
            return ResponseEntity.internalServerError().body("文件上传失败: " + e.getMessage());
        }
    }

    @GetMapping("/view/{filename}")
    public ResponseEntity<byte[]> getFile(@PathVariable String filename) {
        try {
            Path uploadPath = Paths.get(uploadDir).toAbsolutePath().normalize();
            Path filePath = uploadPath.resolve(StringUtils.cleanPath(filename)).normalize();
            if (!filePath.startsWith(uploadPath) || !Files.isRegularFile(filePath)) {
                return ResponseEntity.notFound().build();
            }
            byte[] data = Files.readAllBytes(filePath);

            String contentType = Files.probeContentType(filePath);
            if (contentType == null) {
                contentType = MediaType.APPLICATION_OCTET_STREAM_VALUE;
            }

            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_TYPE, contentType)
                    .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + filePath.getFileName() + "\"")
                    .header("X-Content-Type-Options", "nosniff")
                    .body(data);
        } catch (IOException e) {
            return ResponseEntity.internalServerError().build();
        }
    }

    private String resolveExtension(String filename) {
        if (!StringUtils.hasText(filename) || !filename.contains(".")) {
            return "";
        }
        return filename.substring(filename.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
    }

    private Set<String> getAllowedExtensions() {
        return Arrays.stream(allowedExtensionsConfig.split(","))
                .map(String::trim)
                .filter(StringUtils::hasText)
                .map(value -> value.toLowerCase(Locale.ROOT))
                .collect(Collectors.toSet());
    }

    private Set<String> getAllowedContentTypes() {
        return Arrays.stream(allowedContentTypesConfig.split(","))
                .map(String::trim)
                .filter(StringUtils::hasText)
                .map(value -> value.toLowerCase(Locale.ROOT))
                .collect(Collectors.toSet());
    }
}
