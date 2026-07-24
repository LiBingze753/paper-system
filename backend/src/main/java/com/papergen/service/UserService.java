package com.papergen.service;

import com.papergen.common.BizException;
import com.papergen.domain.EnableStatus;
import com.papergen.domain.UserRole;
import com.papergen.dto.PasswordResetRequest;
import com.papergen.dto.StatusRequest;
import com.papergen.dto.UserCreateRequest;
import com.papergen.dto.UserUpdateRequest;
import com.papergen.dto.UserView;
import com.papergen.entity.SysUser;
import com.papergen.repository.CollegeRepository;
import com.papergen.repository.PaperRepository;
import com.papergen.repository.SysUserRepository;
import com.papergen.security.LoginUser;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;

@Service
public class UserService {
    private final SysUserRepository userRepository;
    private final CollegeRepository collegeRepository;
    private final PaperRepository paperRepository;
    private final PasswordEncoder passwordEncoder;

    public UserService(SysUserRepository userRepository,
                       CollegeRepository collegeRepository,
                       PaperRepository paperRepository,
                       PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.collegeRepository = collegeRepository;
        this.paperRepository = paperRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public List<UserView> list(UserRole role, Long collegeId, EnableStatus status) {
        List<SysUser> users;
        if (role != null && collegeId != null) {
            users = userRepository.findByRoleAndCollegeId(role, collegeId);
        } else if (role != null) {
            users = userRepository.findByRole(role);
        } else if (collegeId != null) {
            users = userRepository.findByCollegeId(collegeId);
        } else if (status != null) {
            users = userRepository.findByStatus(status);
        } else {
            users = userRepository.findAll();
        }
        return users.stream()
                .filter(u -> status == null || u.getStatus() == status)
                .sorted(Comparator.comparing(SysUser::getId))
                .map(UserView::from)
                .toList();
    }

    public UserView get(Long id) {
        return UserView.from(requireUser(id));
    }

    @Transactional
    public UserView create(UserCreateRequest req) {
        String username = req.getUsername().trim();
        if (userRepository.existsByUsername(username)) {
            throw new BizException(422, "账号已存在");
        }
        validateRoleCollege(req.getRole(), req.getCollegeId());
        SysUser u = new SysUser();
        u.setUsername(username);
        u.setPasswordHash(passwordEncoder.encode(req.getPassword()));
        u.setName(req.getName().trim());
        u.setRole(req.getRole());
        u.setCollegeId(req.getCollegeId());
        u.setStatus(req.getStatus() == null ? EnableStatus.enabled : req.getStatus());
        return UserView.from(userRepository.save(u));
    }

    @Transactional
    public UserView update(Long id, UserUpdateRequest req) {
        SysUser u = requireUser(id);
        validateRoleCollege(req.getRole(), req.getCollegeId());
        u.setName(req.getName().trim());
        u.setRole(req.getRole());
        u.setCollegeId(req.getCollegeId());
        if (req.getStatus() != null) {
            preventSelfDisable(id, req.getStatus());
            u.setStatus(req.getStatus());
        }
        return UserView.from(userRepository.save(u));
    }

    @Transactional
    public UserView updateStatus(Long id, StatusRequest req) {
        SysUser u = requireUser(id);
        preventSelfDisable(id, req.getStatus());
        u.setStatus(req.getStatus());
        return UserView.from(userRepository.save(u));
    }

    @Transactional
    public void resetPassword(Long id, PasswordResetRequest req) {
        SysUser u = requireUser(id);
        u.setPasswordHash(passwordEncoder.encode(req.getPassword()));
        userRepository.save(u);
    }

    @Transactional
    public void delete(Long id) {
        SysUser u = requireUser(id);
        LoginUser login = LoginUser.require();
        if (login.getId().equals(id)) {
            throw new BizException(422, "不能删除当前登录账号");
        }
        if (paperRepository.existsByStudentId(id) || paperRepository.existsByTeacherId(id)) {
            throw new BizException(422, "该用户仍有关联论文，无法删除");
        }
        userRepository.delete(u);
    }

    private SysUser requireUser(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new BizException(404, "用户不存在"));
    }

    private void validateRoleCollege(UserRole role, Long collegeId) {
        if (role == UserRole.admin) {
            return;
        }
        if (collegeId == null) {
            throw new BizException(422, "学生/教师必须绑定学院");
        }
        if (!collegeRepository.existsById(collegeId)) {
            throw new BizException(404, "学院不存在");
        }
    }

    private void preventSelfDisable(Long id, EnableStatus status) {
        if (status == EnableStatus.disabled && LoginUser.require().getId().equals(id)) {
            throw new BizException(422, "不能停用当前登录账号");
        }
    }
}
