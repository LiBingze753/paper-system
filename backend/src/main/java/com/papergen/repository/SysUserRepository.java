package com.papergen.repository;

import com.papergen.domain.EnableStatus;
import com.papergen.domain.UserRole;
import com.papergen.entity.SysUser;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SysUserRepository extends JpaRepository<SysUser, Long> {
    Optional<SysUser> findByUsername(String username);
    boolean existsByUsername(String username);
    boolean existsByUsernameAndIdNot(String username, Long id);
    List<SysUser> findByRole(UserRole role);
    List<SysUser> findByCollegeId(Long collegeId);
    List<SysUser> findByRoleAndCollegeId(UserRole role, Long collegeId);
    List<SysUser> findByStatus(EnableStatus status);
    List<SysUser> findByRoleAndStatusAndCollegeIdOrderByNameAsc(UserRole role,
                                                                EnableStatus status,
                                                                Long collegeId);
}
