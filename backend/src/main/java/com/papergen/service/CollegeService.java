package com.papergen.service;

import com.papergen.common.BizException;
import com.papergen.domain.EnableStatus;
import com.papergen.dto.CollegeRequest;
import com.papergen.entity.College;
import com.papergen.repository.CollegeRepository;
import com.papergen.repository.PaperTemplateRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class CollegeService {
    private final CollegeRepository collegeRepository;
    private final PaperTemplateRepository templateRepository;

    public CollegeService(CollegeRepository collegeRepository, PaperTemplateRepository templateRepository) {
        this.collegeRepository = collegeRepository;
        this.templateRepository = templateRepository;
    }

    public List<College> list(EnableStatus status) {
        if (status == null) {
            return collegeRepository.findAll();
        }
        return collegeRepository.findByStatus(status);
    }

    @Transactional
    public College create(CollegeRequest req) {
        String code = req.getCode().trim().toUpperCase();
        if (collegeRepository.existsByCode(code)) {
            throw new BizException(422, "学院编码已存在");
        }
        College c = new College();
        c.setName(req.getName().trim());
        c.setCode(code);
        c.setStatus(req.getStatus());
        return collegeRepository.save(c);
    }

    @Transactional
    public College update(Long id, CollegeRequest req) {
        College c = collegeRepository.findById(id)
                .orElseThrow(() -> new BizException(404, "学院不存在"));
        String code = req.getCode().trim().toUpperCase();
        if (collegeRepository.existsByCodeAndIdNot(code, id)) {
            throw new BizException(422, "学院编码已存在");
        }
        c.setName(req.getName().trim());
        c.setCode(code);
        c.setStatus(req.getStatus());
        return collegeRepository.save(c);
    }

    @Transactional
    public void delete(Long id) {
        if (!collegeRepository.existsById(id)) {
            throw new BizException(404, "学院不存在");
        }
        if (templateRepository.existsByCollegeId(id)) {
            throw new BizException(422, "该学院下仍有模板，无法删除");
        }
        collegeRepository.deleteById(id);
    }

    public College requireEnabled(Long id) {
        College c = collegeRepository.findById(id)
                .orElseThrow(() -> new BizException(404, "学院不存在"));
        if (c.getStatus() != EnableStatus.enabled) {
            throw new BizException(422, "学院已停用，无法绑定新模板");
        }
        return c;
    }
}
