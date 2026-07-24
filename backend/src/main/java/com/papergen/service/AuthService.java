package com.papergen.service;

import com.papergen.common.BizException;
import com.papergen.domain.EnableStatus;
import com.papergen.domain.UserRole;
import com.papergen.dto.ChangePasswordRequest;
import com.papergen.dto.LoginRequest;
import com.papergen.dto.LoginResponse;
import com.papergen.dto.RegisterRequest;
import com.papergen.dto.UserView;
import com.papergen.entity.College;
import com.papergen.entity.SysUser;
import com.papergen.repository.CollegeRepository;
import com.papergen.repository.SysUserRepository;
import com.papergen.security.JwtService;
import com.papergen.security.LoginUser;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Map;

@Service
public class AuthService {
    private final SysUserRepository userRepository;
    private final CollegeRepository collegeRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(SysUserRepository userRepository,
                       CollegeRepository collegeRepository,
                       PasswordEncoder passwordEncoder,
                       JwtService jwtService) {
        this.userRepository = userRepository;
        this.collegeRepository = collegeRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    public LoginResponse login(LoginRequest req) {
        SysUser user = userRepository.findByUsername(req.getUsername().trim())
                .orElseThrow(() -> new BizException(401, "账号或密码错误"));
        if (user.getStatus() != EnableStatus.enabled) {
            throw new BizException(403, "账号已停用");
        }
        if (!passwordEncoder.matches(req.getPassword(), user.getPasswordHash())) {
            throw new BizException(401, "账号或密码错误");
        }
        String token = jwtService.createToken(user);
        return new LoginResponse(token, UserView.from(user));
    }

    public UserView me() {
        LoginUser login = LoginUser.require();
        SysUser user = userRepository.findById(login.getId())
                .orElseThrow(() -> new BizException(401, "未登录或登录已过期"));
        return UserView.from(user);
    }

    /** 注册页学院下拉：仅启用学院（无需登录） */
    public List<Map<String, Object>> listRegisterColleges() {
        return collegeRepository.findByStatus(EnableStatus.enabled).stream()
                .sorted(Comparator.comparing(College::getId))
                .map(c -> Map.<String, Object>of(
                        "id", c.getId(),
                        "name", c.getName(),
                        "code", c.getCode()))
                .toList();
    }

    /** 学生自助注册；教师/管理员只能由后台创建 */
    @Transactional
    public UserView register(RegisterRequest req) {
        String username = req.getUsername().trim();
        if (userRepository.existsByUsername(username)) {
            throw new BizException(422, "账号已存在");
        }
        College college = collegeRepository.findById(req.getCollegeId())
                .orElseThrow(() -> new BizException(404, "学院不存在"));
        if (college.getStatus() != EnableStatus.enabled) {
            throw new BizException(422, "学院已停用，无法注册");
        }

        SysUser u = new SysUser();
        u.setUsername(username);
        u.setPasswordHash(passwordEncoder.encode(req.getPassword()));
        u.setName(req.getName().trim());
        u.setRole(UserRole.student);
        u.setCollegeId(college.getId());
        u.setStatus(EnableStatus.enabled);
        return UserView.from(userRepository.save(u));
    }

    @Transactional
    public void changePassword(ChangePasswordRequest req) {
        LoginUser login = LoginUser.require();
        SysUser user = userRepository.findById(login.getId())
                .orElseThrow(() -> new BizException(401, "未登录或登录已过期"));
        if (!passwordEncoder.matches(req.getOldPassword(), user.getPasswordHash())) {
            throw new BizException(422, "原密码错误");
        }
        if (req.getOldPassword().equals(req.getNewPassword())) {
            throw new BizException(422, "新密码不能与原密码相同");
        }
        user.setPasswordHash(passwordEncoder.encode(req.getNewPassword()));
        userRepository.save(user);
    }
}
