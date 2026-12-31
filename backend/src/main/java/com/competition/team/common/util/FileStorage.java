package com.competition.team.common.util;

import com.competition.team.common.exception.BusinessException;
import com.competition.team.common.exception.ErrorCode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Set;
import java.util.UUID;

/**
 * 本地文件存储:成果附件的上传与下载
 */
@Slf4j
@Component
public class FileStorage {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyy/MM/dd");

    /** 允许上传的扩展名白名单,避免上传可执行文件 */
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(
            "pdf", "doc", "docx", "ppt", "pptx", "xls", "xlsx", "csv", "txt", "md",
            "zip", "rar", "7z", "png", "jpg", "jpeg", "gif", "webp", "mp4");

    /** 单个附件大小上限,与 multipart 配置保持一致 */
    private static final long MAX_FILE_SIZE = 20L * 1024 * 1024;

    private final Path root;

    public FileStorage(@Value("${app.upload.dir:uploads}") String dir) {
        this.root = Paths.get(dir).toAbsolutePath().normalize();
        try {
            Files.createDirectories(root);
        } catch (IOException e) {
            throw new IllegalStateException("无法创建上传目录: " + root, e);
        }
        log.info("附件存储目录: {}", root);
    }

    /** 保存文件,返回相对存储路径 */
    public String store(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw BusinessException.of(ErrorCode.PARAM_ERROR, "上传文件不能为空");
        }
        String original = StringUtils.cleanPath(
                file.getOriginalFilename() == null ? "file" : file.getOriginalFilename());
        // 只保留文件名部分,杜绝路径穿越
        String safeName = original.contains("/") ? original.substring(original.lastIndexOf('/') + 1) : original;
        String extension = "";
        int dot = safeName.lastIndexOf('.');
        if (dot > 0 && dot < safeName.length() - 1) {
            extension = safeName.substring(dot).toLowerCase();
        }
        validateFile(extension, file.getSize());
        String relative = LocalDate.now().format(DAY) + "/" + UUID.randomUUID().toString().replace("-", "") + extension;
        Path target = resolve(relative);
        try (InputStream in = file.getInputStream()) {
            Files.createDirectories(target.getParent());
            Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            log.error("附件保存失败: {}", e.getMessage());
            throw BusinessException.of(ErrorCode.SERVER_ERROR, "附件保存失败");
        }
        return relative;
    }

    /** 保存原始字节内容,返回相对存储路径 */
    public String store(byte[] content, String originalName) {
        if (content == null || content.length == 0) {
            throw BusinessException.of(ErrorCode.PARAM_ERROR, "上传文件不能为空");
        }
        String safeName = originalName == null ? "file" : originalName;
        int slash = Math.max(safeName.lastIndexOf('/'), safeName.lastIndexOf('\\'));
        if (slash >= 0) {
            safeName = safeName.substring(slash + 1);
        }
        String extension = "";
        int dot = safeName.lastIndexOf('.');
        if (dot > 0 && dot < safeName.length() - 1) {
            extension = safeName.substring(dot).toLowerCase();
        }
        validateFile(extension, content.length);
        String relative = LocalDate.now().format(DAY) + "/" + UUID.randomUUID().toString().replace("-", "") + extension;
        Path target = resolve(relative);
        try {
            Files.createDirectories(target.getParent());
            Files.write(target, content);
        } catch (IOException e) {
            log.error("附件保存失败: {}", e.getMessage());
            throw BusinessException.of(ErrorCode.SERVER_ERROR, "附件保存失败");
        }
        return relative;
    }

    /** 读取文件资源 */
    public Resource load(String relativePath) {
        Path path = resolve(relativePath);
        if (!Files.exists(path)) {
            throw BusinessException.of(ErrorCode.NOT_FOUND, "附件不存在或已被删除");
        }
        try {
            Resource resource = new UrlResource(path.toUri());
            if (!resource.exists()) {
                throw BusinessException.of(ErrorCode.NOT_FOUND, "附件不存在或已被删除");
            }
            return resource;
        } catch (MalformedURLException e) {
            throw BusinessException.of(ErrorCode.SERVER_ERROR, "附件读取失败");
        }
    }

    /** 删除文件(忽略不存在) */
    public void delete(String relativePath) {
        if (relativePath == null || relativePath.isBlank()) {
            return;
        }
        try {
            Files.deleteIfExists(resolve(relativePath));
        } catch (IOException e) {
            log.warn("附件删除失败: {}", e.getMessage());
        }
    }

    /** 校验附件扩展名与大小 */
    private void validateFile(String extension, long size) {
        if (size > MAX_FILE_SIZE) {
            throw BusinessException.of(ErrorCode.PARAM_ERROR, "附件大小不能超过 20MB");
        }
        String ext = extension.startsWith(".") ? extension.substring(1) : extension;
        if (ext.isEmpty() || !ALLOWED_EXTENSIONS.contains(ext)) {
            throw BusinessException.of(ErrorCode.PARAM_ERROR,
                    "不支持的文件类型,仅支持 pdf、word、ppt、excel、csv、图片、压缩包等");
        }
    }

    private Path resolve(String relativePath) {
        Path path = root.resolve(relativePath).normalize();
        if (!path.startsWith(root)) {
            throw BusinessException.of(ErrorCode.PARAM_ERROR, "非法的文件路径");
        }
        return path;
    }
}
