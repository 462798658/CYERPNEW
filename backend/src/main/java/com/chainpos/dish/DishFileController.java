package com.chainpos.dish;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/** 本地上传图片访问（只读、免登录，供 <img> 直接引用）。 */
@RestController
@RequestMapping("/api/files")
public class DishFileController {
    private final Path root;

    public DishFileController(@Value("${app.upload-dir:./data/uploads}") String uploadDir) {
        this.root = Paths.get(uploadDir).toAbsolutePath().normalize();
    }

    private static final java.util.Set<String> TYPES = java.util.Set.of("dish", "combo", "badge");

    @GetMapping("/{type}/{name:.+}")
    public ResponseEntity<Resource> file(@PathVariable String type, @PathVariable String name) {
        if (!TYPES.contains(type) || !name.matches("[A-Za-z0-9\\u4e00-\\u9fa5._-]+")) {
            return ResponseEntity.notFound().build();
        }
        Path target = root.resolve(type).resolve(name).normalize();
        if (!target.startsWith(root) || !Files.isRegularFile(target)) {
            return ResponseEntity.notFound().build();
        }
        try {
            byte[] data = Files.readAllBytes(target);
            MediaType mediaType = switch (ext(name)) {
                case "png" -> MediaType.IMAGE_PNG;
                case "webp" -> MediaType.parseMediaType("image/webp");
                default -> MediaType.IMAGE_JPEG;
            };
            return ResponseEntity.ok()
                    .contentType(mediaType)
                    .header(HttpHeaders.CACHE_CONTROL, "public, max-age=3600")
                    .body(new ByteArrayResource(data));
        } catch (Exception e) {
            return ResponseEntity.notFound().build();
        }
    }

    private String ext(String name) {
        int i = name.lastIndexOf('.');
        return i < 0 ? "" : name.substring(i + 1).toLowerCase();
    }
}
