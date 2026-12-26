package com.example.demo.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.UUID;

/**
 * 文件上传：统一校验格式与体积，存放于本地 uploads 目录，对外以 /uploads/** 访问。
 */
@Service
public class UploadService {

    private static final List<String> ALLOWED = List.of("jpg", "jpeg", "png", "webp");
    private static final long MAX_BYTES = 10L * 1024 * 1024;

    @Value("${app.upload-dir:uploads}")
    private String uploadDir;

    public String save(MultipartFile file, String category) throws IOException {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("请选择需要上传的文件");
        }
        String original = file.getOriginalFilename() == null ? "file" : file.getOriginalFilename();
        String ext = original.contains(".")
                ? original.substring(original.lastIndexOf('.') + 1).toLowerCase()
                : "";
        if (!ALLOWED.contains(ext)) {
            throw new IllegalArgumentException("仅支持 jpg、png、webp 格式");
        }
        if (file.getSize() > MAX_BYTES) {
            throw new IllegalArgumentException("单张图片不能超过 10MB");
        }
        Path dir = Paths.get(uploadDir, category).toAbsolutePath().normalize();
        Files.createDirectories(dir);
        String name = UUID.randomUUID().toString().replace("-", "").substring(0, 12) + "." + ext;
        file.transferTo(dir.resolve(name).toFile());
        return "/uploads/" + category + "/" + name;
    }
}
