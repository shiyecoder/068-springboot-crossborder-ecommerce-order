package com.grad.cross.controller;

import com.grad.cross.common.BizException;
import com.grad.cross.common.R;
import com.grad.cross.common.UserContext;
import com.grad.cross.entity.SysFile;
import com.grad.cross.mapper.SysFileMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 本地文件上传。
 *
 * 需求第 2 条：所有图片必须真实上传到项目内的 uploads/ 目录，返回站内相对路径，
 * 禁止外链、禁止 base64 占位，保证断网环境依然能显示。
 *
 * 落盘规则：uploads/<bizType>/yyyyMM/<uuid>.<ext>，同时写 sys_file 留档，
 * 返回 { url: "/uploads/xxx.jpg", name, size }，前端直接把 url 存进业务表。
 */
@RestController
@RequestMapping("/api/file")
@RequiredArgsConstructor
public class FileController {

    private static final List<String> ALLOW_EXT = List.of("jpg", "jpeg", "png", "webp", "gif");
    private static final long MAX_BYTES = 5L * 1024 * 1024;

    private final SysFileMapper fileMapper;

    @Value("${app.upload-dir:./uploads}")
    private String uploadDir;

    @PostMapping("/upload")
    public R<Map<String, Object>> upload(@RequestParam("file") MultipartFile file,
                                         @RequestParam(defaultValue = "common") String bizType) {
        if (file == null || file.isEmpty()) {
            throw new BizException(4000, "请选择要上传的图片");
        }
        if (file.getSize() > MAX_BYTES) {
            throw new BizException(4000, "图片不能超过 5MB");
        }
        String origin = file.getOriginalFilename() == null ? "image.jpg" : file.getOriginalFilename();
        String ext = origin.contains(".")
                ? origin.substring(origin.lastIndexOf('.') + 1).toLowerCase() : "jpg";
        if (!ALLOW_EXT.contains(ext)) {
            throw new BizException(4000, "只支持 jpg/jpeg/png/webp/gif 格式");
        }
        // bizType 只允许字母，避免 ../ 穿越目录
        String safeBiz = bizType.replaceAll("[^a-zA-Z]", "");
        if (safeBiz.isEmpty()) {
            safeBiz = "common";
        }
        String month = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMM"));
        String name = UUID.randomUUID().toString().replace("-", "") + "." + ext;
        Path dir = resolveUploadRoot().resolve(safeBiz).resolve(month);
        try {
            Files.createDirectories(dir);
            file.transferTo(dir.resolve(name).toFile());
        } catch (IOException e) {
            throw new BizException(5000, "图片保存失败：" + e.getMessage());
        }

        String url = "/uploads/" + safeBiz + "/" + month + "/" + name;
        SysFile rec = new SysFile();
        rec.setFileName(origin);
        rec.setFilePath(url);
        rec.setFileSize(file.getSize());
        rec.setFileType(ext);
        rec.setBizType(safeBiz);
        rec.setUploaderId(UserContext.get() == null ? null : UserContext.get().userId());
        rec.setCreateTime(LocalDateTime.now());
        fileMapper.insert(rec);

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("url", url);
        data.put("name", origin);
        data.put("size", file.getSize());
        data.put("id", rec.getId());
        return R.ok(data);
    }

    /**
     * 定位项目根的 uploads 目录。
     * 从 backend/ 启动时 ./uploads 指向 backend/uploads，需要向上找到项目根的 uploads；
     * 目录都不存在时直接用项目根（当前工作目录的上一级）并创建。
     */
    private Path resolveUploadRoot() {
        Path configured = Paths.get(uploadDir).toAbsolutePath().normalize();
        if (Files.isDirectory(configured)) {
            return configured;
        }
        Path dir = Paths.get("").toAbsolutePath().normalize();
        for (int i = 0; i < 3 && dir != null; i++) {
            Path candidate = dir.resolve(uploadDir).normalize();
            if (Files.isDirectory(candidate)) {
                return candidate;
            }
            dir = dir.getParent();
        }
        Path fallback = Paths.get("").toAbsolutePath().normalize().getParent().resolve("uploads");
        try {
            Files.createDirectories(fallback);
        } catch (IOException ignored) {
            // 创建失败时退回默认值，让上层报错更容易定位
            return configured;
        }
        return fallback;
    }
}
