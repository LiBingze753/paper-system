package com.papergen.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.papergen.common.BizException;
import com.papergen.document.TemplateFormatCodec;
import com.papergen.document.TemplateStructureCodec;
import com.papergen.document.TemplateValidationException;
import com.papergen.domain.EnableStatus;
import com.papergen.domain.PaperType;
import com.papergen.domain.UserRole;
import com.papergen.dto.StatusRequest;
import com.papergen.dto.TemplateSaveRequest;
import com.papergen.entity.PaperTemplate;
import com.papergen.entity.TemplateVersion;
import com.papergen.repository.PaperTemplateRepository;
import com.papergen.repository.TemplateVersionRepository;
import com.papergen.security.LoginUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class TemplateService {
    private static final String FORMAL_COURSE_VERSION = "swufe-course-2026.1";

    private final PaperTemplateRepository templateRepository;
    private final TemplateVersionRepository versionRepository;
    private final CollegeService collegeService;
    private final ObjectMapper objectMapper;
    private final TemplateStructureCodec structureCodec;
    private final TemplateFormatCodec formatCodec;

    public TemplateService(PaperTemplateRepository templateRepository,
                           TemplateVersionRepository versionRepository,
                           CollegeService collegeService,
                           ObjectMapper objectMapper,
                           TemplateStructureCodec structureCodec,
                           TemplateFormatCodec formatCodec) {
        this.templateRepository = templateRepository;
        this.versionRepository = versionRepository;
        this.collegeService = collegeService;
        this.objectMapper = objectMapper;
        this.structureCodec = structureCodec;
        this.formatCodec = formatCodec;
    }

    public List<PaperTemplate> list() {
        return list(null, null, null);
    }

    public List<PaperTemplate> list(Long collegeId, PaperType paperType, EnableStatus status) {
        LoginUser user = LoginUser.require();
        List<PaperTemplate> visible;
        if (user.getRole() == UserRole.admin) {
            visible = templateRepository.findAll();
        } else {
            if (user.getCollegeId() == null) return List.of();
            visible = templateRepository.findByCollegeIdAndStatus(user.getCollegeId(), EnableStatus.enabled);
        }
        return visible.stream()
                .filter(template -> collegeId == null || collegeId.equals(template.getCollegeId()))
                .filter(template -> paperType == null || paperType == template.getPaperType())
                .filter(template -> status == null || status == template.getStatus())
                .toList();
    }

    public Map<String, Object> detail(Long id) {
        PaperTemplate t = getVisibleTemplate(id);
        TemplateVersion ver = versionRepository.findByTemplateIdAndVersionNo(t.getId(), t.getCurrentVersion())
                .orElseThrow(() -> new BizException(404, "当前模板版本不存在"));
        return toDetail(t, ver);
    }

    public List<TemplateVersion> versions(Long id) {
        getVisibleTemplate(id);
        return versionRepository.findByTemplateIdOrderByPublishedAtDesc(id);
    }

    public Map<String, Object> versionDetail(Long id, String versionNo) {
        PaperTemplate t = getVisibleTemplate(id);
        TemplateVersion ver = versionRepository.findByTemplateIdAndVersionNo(id, versionNo)
                .orElseThrow(() -> new BizException(404, "模板版本不存在"));
        return toDetail(t, ver);
    }

    @Transactional
    public Map<String, Object> create(TemplateSaveRequest req) {
        requireAdmin();
        collegeService.requireEnabled(req.getCollegeId());
        CanonicalTemplate canonical = canonical(req);

        PaperTemplate t = new PaperTemplate();
        t.setName(req.getName().trim());
        t.setCollegeId(req.getCollegeId());
        t.setPaperType(req.getPaperType());
        t.setStatus(req.getStatus() == null ? EnableStatus.enabled : req.getStatus());
        t.setCurrentVersion("1.0.0");
        t = templateRepository.save(t);

        TemplateVersion ver = new TemplateVersion();
        ver.setTemplateId(t.getId());
        ver.setVersionNo("1.0.0");
        ver.setStructureJson(canonical.structureJson());
        ver.setFormatJson(canonical.formatJson());
        ver.setPublishedAt(Instant.now());
        ver.setPublishedBy(LoginUser.require().getId());
        versionRepository.save(ver);
        return toDetail(t, ver);
    }

    @Transactional
    public Map<String, Object> publishNewVersion(Long id, TemplateSaveRequest req) {
        requireAdmin();
        PaperTemplate t = templateRepository.findById(id)
                .orElseThrow(() -> new BizException(404, "模板不存在"));
        collegeService.requireEnabled(req.getCollegeId());
        CanonicalTemplate canonical = canonical(req);

        if (t.getPaperType() == PaperType.course
                && FORMAL_COURSE_VERSION.equals(t.getCurrentVersion())) {
            throw new BizException(422, "正式课程论文模板由系统维护，不允许发布新版本");
        }
        String next = bumpVersion(t.getCurrentVersion());
        t.setName(req.getName().trim());
        t.setCollegeId(req.getCollegeId());
        t.setPaperType(req.getPaperType());
        if (req.getStatus() != null) {
            t.setStatus(req.getStatus());
        }
        t.setCurrentVersion(next);
        t = templateRepository.save(t);

        TemplateVersion ver = new TemplateVersion();
        ver.setTemplateId(t.getId());
        ver.setVersionNo(next);
        ver.setStructureJson(canonical.structureJson());
        ver.setFormatJson(canonical.formatJson());
        ver.setPublishedAt(Instant.now());
        ver.setPublishedBy(LoginUser.require().getId());
        // 历史版本只读：只新增，不改旧行
        versionRepository.save(ver);
        return toDetail(t, ver);
    }

    @Transactional
    public PaperTemplate updateStatus(Long id, StatusRequest req) {
        requireAdmin();
        PaperTemplate t = templateRepository.findById(id)
                .orElseThrow(() -> new BizException(404, "模板不存在"));
        t.setStatus(req.getStatus());
        return templateRepository.save(t);
    }

    private PaperTemplate getVisibleTemplate(Long id) {
        PaperTemplate t = templateRepository.findById(id)
                .orElseThrow(() -> new BizException(404, "模板不存在"));
        LoginUser user = LoginUser.require();
        if (user.getRole() == UserRole.admin) {
            return t;
        }
        if (t.getStatus() != EnableStatus.enabled) {
            throw new BizException(403, "权限不足");
        }
        if (user.getCollegeId() == null || !user.getCollegeId().equals(t.getCollegeId())) {
            throw new BizException(403, "权限不足");
        }
        return t;
    }

    private void requireAdmin() {
        if (LoginUser.require().getRole() != UserRole.admin) {
            throw new BizException(403, "权限不足");
        }
    }

    private Map<String, Object> toDetail(PaperTemplate t, TemplateVersion ver) {
        Map<String, Object> map = new HashMap<>();
        map.put("id", t.getId());
        map.put("name", t.getName());
        map.put("collegeId", t.getCollegeId());
        map.put("paperType", t.getPaperType());
        map.put("status", t.getStatus());
        map.put("currentVersion", t.getCurrentVersion());
        map.put("versionNo", ver.getVersionNo());
        map.put("structure", structureCodec.normalize(readTree(ver.getStructureJson())));
        map.put("format", formatCodec.toJsonNode(formatCodec.decode(readTree(ver.getFormatJson()))));
        map.put("publishedAt", ver.getPublishedAt().toString());
        map.put("updatedAt", t.getUpdatedAt().toString());
        return map;
    }

    private String toJson(JsonNode node) {
        try {
            return objectMapper.writeValueAsString(node);
        } catch (JsonProcessingException e) {
            throw new BizException(422, "JSON 格式非法");
        }
    }

    private CanonicalTemplate canonical(TemplateSaveRequest request) {
        try {
            JsonNode structure = structureCodec.normalize(request.getStructure());
            structureCodec.validateRequiredSections(structure, request.getPaperType());
            return new CanonicalTemplate(toJson(structure), formatCodec.encode(formatCodec.decode(request.getFormat())));
        } catch (TemplateValidationException exception) {
            throw new BizException(422, exception.getMessage());
        }
    }

    private JsonNode readTree(String json) {
        try {
            return objectMapper.readTree(json);
        } catch (JsonProcessingException e) {
            throw new BizException(500, "模板 JSON 损坏");
        }
    }

    static String bumpVersion(String version) {
        String[] parts = (version == null || version.isBlank() ? "1.0.0" : version).split("\\.");
        int major = parts.length > 0 ? parseInt(parts[0], 1) : 1;
        int minor = parts.length > 1 ? parseInt(parts[1], 0) : 0;
        int patch = parts.length > 2 ? parseInt(parts[2], 0) : 0;
        patch += 1;
        return major + "." + minor + "." + patch;
    }

    private static int parseInt(String s, int def) {
        try {
            return Integer.parseInt(s);
        } catch (NumberFormatException e) {
            return def;
        }
    }

    private record CanonicalTemplate(String structureJson, String formatJson) { }
}
