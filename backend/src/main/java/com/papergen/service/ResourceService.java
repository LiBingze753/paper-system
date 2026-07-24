package com.papergen.service;

import com.papergen.common.BizException;
import com.papergen.document.RichDocumentCodec;
import com.papergen.domain.PaperStatus;
import com.papergen.domain.UserRole;
import com.papergen.entity.Paper;
import com.papergen.entity.PaperChapter;
import com.papergen.entity.PaperResource;
import com.papergen.repository.PaperChapterRepository;
import com.papergen.repository.PaperRepository;
import com.papergen.repository.PaperResourceRepository;
import com.papergen.security.LoginUser;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class ResourceService {
    static final long MAX_IMAGE_BYTES = 5L * 1024 * 1024;
    private final PaperRepository paperRepository;
    private final PaperChapterRepository chapterRepository;
    private final PaperResourceRepository resourceRepository;
    private final RichDocumentCodec richDocumentCodec;
    private final Path storageRoot;

    public ResourceService(PaperRepository paperRepository,
                           PaperChapterRepository chapterRepository,
                           PaperResourceRepository resourceRepository,
                           RichDocumentCodec richDocumentCodec,
                           @Value("${PAPER_STORAGE_DIR:./storage}") String storageDirectory) {
        this.paperRepository = paperRepository;
        this.chapterRepository = chapterRepository;
        this.resourceRepository = resourceRepository;
        this.richDocumentCodec = richDocumentCodec;
        this.storageRoot = Path.of(storageDirectory).toAbsolutePath().normalize();
    }

    @Transactional
    public PaperResource upload(Long paperId, Long chapterId, MultipartFile file) {
        Paper paper = requireEditable(paperId);
        PaperChapter chapter = chapterRepository.findById(chapterId)
                .filter(value -> paper.getId().equals(value.getPaperId()))
                .orElseThrow(() -> new BizException(404, "章节不存在"));
        ValidatedImage image = validate(file);
        String storageKey = UUID.randomUUID() + image.extension();
        Path target = resolveStorageKey(storageKey);
        try {
            Files.createDirectories(storageRoot);
            Files.copy(file.getInputStream(), target, StandardCopyOption.REPLACE_EXISTING);
            deleteOnRollback(target);
        } catch (IOException e) {
            throw new BizException(500, "图片保存失败");
        }

        PaperResource resource = new PaperResource();
        resource.setPaperId(paper.getId());
        resource.setChapterId(chapter.getId());
        resource.setResourceType("image");
        resource.setOriginalName(file.getOriginalFilename());
        resource.setMimeType(image.mimeType());
        resource.setSizeBytes(file.getSize());
        resource.setStorageKey(storageKey);
        try {
            return resourceRepository.save(resource);
        } catch (RuntimeException e) {
            try { Files.deleteIfExists(target); } catch (IOException ignored) { }
            throw e;
        }
    }

    @Transactional(readOnly = true)
    public List<PaperResource> list(Long chapterId) {
        PaperChapter chapter = chapterRepository.findById(chapterId)
                .orElseThrow(() -> new BizException(404, "章节不存在"));
        requireVisible(chapter.getPaperId());
        return resourceRepository.findByChapterIdOrderByIdAsc(chapterId);
    }

    @Transactional(readOnly = true)
    public ResourceContent content(Long resourceId) {
        PaperResource resource = resourceRepository.findById(resourceId)
                .orElseThrow(() -> new BizException(404, "图片不存在"));
        requireVisible(resource.getPaperId());
        try {
            return new ResourceContent(Files.readAllBytes(resolveStorageKey(resource.getStorageKey())),
                    resource.getMimeType(), resource.getOriginalName());
        } catch (IOException e) {
            throw new BizException(404, "图片文件不存在");
        }
    }

    @Transactional
    public void delete(Long resourceId) {
        PaperResource resource = resourceRepository.findById(resourceId)
                .orElseThrow(() -> new BizException(404, "图片不存在"));
        requireEditable(resource.getPaperId());
        boolean referenced = chapterRepository.findByPaperIdOrderBySortOrderAsc(resource.getPaperId()).stream()
                .map(PaperChapter::getContentJson)
                .filter(content -> content != null && !content.isBlank())
                .anyMatch(content -> richDocumentCodec.resourceIds(content).contains(resourceId));
        if (referenced) {
            throw new BizException(409, "图片仍被正文引用，请先从正文中移除");
        }
        resourceRepository.delete(resource);
        deleteAfterCommit(resolveStorageKey(resource.getStorageKey()));
    }

    void preparePaperDeletion(Long paperId) {
        resourceRepository.findByPaperIdOrderByChapterIdAscIdAsc(paperId).stream()
                .map(PaperResource::getStorageKey)
                .filter(key -> key != null && !key.isBlank())
                .map(this::resolveStorageKey)
                .forEach(this::deleteAfterCommit);
    }

    private Paper requireEditable(Long paperId) {
        Paper paper = paperRepository.findByIdForUpdate(paperId)
                .orElseThrow(() -> new BizException(404, "论文不存在"));
        LoginUser login = LoginUser.require();
        if (login.getRole() != UserRole.student || !login.getId().equals(paper.getStudentId())) {
            throw new BizException(403, "无权修改该论文");
        }
        if ((paper.getStatus() != PaperStatus.draft && paper.getStatus() != PaperStatus.returned)
                || Boolean.TRUE.equals(paper.getLocked())) {
            throw new BizException(403, "论文当前为只读状态");
        }
        return paper;
    }

    private Paper requireVisible(Long paperId) {
        Paper paper = paperRepository.findById(paperId)
                .orElseThrow(() -> new BizException(404, "论文不存在"));
        LoginUser login = LoginUser.require();
        boolean allowed = login.getRole() == UserRole.admin
                || (login.getRole() == UserRole.student && login.getId().equals(paper.getStudentId()))
                || (login.getRole() == UserRole.teacher
                    && login.getId().equals(paper.getTeacherId())
                    && (paper.getStatus() == PaperStatus.submitted
                        || paper.getStatus() == PaperStatus.completed));
        if (!allowed) throw new BizException(403, "无权访问该图片");
        return paper;
    }

    private ValidatedImage validate(MultipartFile file) {
        if (file == null || file.isEmpty()) throw new BizException(400, "图片不能为空");
        if (file.getSize() > MAX_IMAGE_BYTES) throw new BizException(400, "图片不能超过5 MiB");
        String name = file.getOriginalFilename();
        if (name == null || name.isBlank() || name.length() > 255) {
            throw new BizException(400, "图片文件名无效");
        }
        byte[] header;
        try {
            header = file.getBytes();
        } catch (IOException e) {
            throw new BizException(400, "图片读取失败");
        }
        String declared = file.getContentType() == null ? "" : file.getContentType().toLowerCase(Locale.ROOT);
        if (isPng(header) && declared.equals("image/png")) return new ValidatedImage("image/png", ".png");
        if (isJpeg(header) && (declared.equals("image/jpeg") || declared.equals("image/jpg"))) {
            return new ValidatedImage("image/jpeg", ".jpg");
        }
        throw new BizException(400, "仅支持PNG或JPEG图片");
    }

    private Path resolveStorageKey(String storageKey) {
        if (storageKey == null || storageKey.isBlank()) throw new BizException(404, "图片文件不存在");
        Path resolved = storageRoot.resolve(storageKey).normalize();
        if (!resolved.startsWith(storageRoot)) throw new BizException(400, "非法存储路径");
        return resolved;
    }

    private void deleteOnRollback(Path path) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) return;
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status != TransactionSynchronization.STATUS_COMMITTED) deleteQuietly(path);
            }
        });
    }

    private void deleteAfterCommit(Path path) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            deleteQuietly(path);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                deleteQuietly(path);
            }
        });
    }

    private static void deleteQuietly(Path path) {
        try {
            Files.deleteIfExists(path);
        } catch (IOException ignored) {
            // Database state remains authoritative; orphan cleanup can safely retry later.
        }
    }

    private static boolean isPng(byte[] bytes) {
        byte[] signature = {(byte) 0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a};
        if (bytes.length < signature.length) return false;
        for (int i = 0; i < signature.length; i++) if (bytes[i] != signature[i]) return false;
        return true;
    }

    private static boolean isJpeg(byte[] bytes) {
        return bytes.length >= 3 && bytes[0] == (byte) 0xff && bytes[1] == (byte) 0xd8
                && bytes[2] == (byte) 0xff;
    }

    private record ValidatedImage(String mimeType, String extension) { }
    public record ResourceContent(byte[] bytes, String mimeType, String originalName) { }
}
