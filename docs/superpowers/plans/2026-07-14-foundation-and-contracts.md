# 公共基线与契约 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 建立六名成员可以同时开发所需的干净 Git 基线、Spring Boot 后端、MySQL/Flyway 数据库基线、JWT 安全框架、OpenAPI 契约、前端请求层和统一验证入口。

**Architecture:** 保留现有 `admin-web/` Vue 3 SPA，新增 `backend/` Spring Boot 模块化单体，通过 `/api/v1` 和 JWT 通信。业务模块按目录、OpenAPI tag 和 Flyway 编号段隔离；1号维护后端公共能力和契约汇总，6号维护前端公共能力与验证脚本。

**Tech Stack:** JDK 17、Spring Boot 3.3.5、Maven、MySQL 8.0、Flyway、JJWT 0.12.6、Vue 3、Vite 6、Vitest 2、Element Plus、Docker Compose、OpenAPI 3.1。

## Global Constraints

- 所有业务接口使用 `/api/v1` 前缀，成功响应为 `{ "code": 0, "message": "success", "data": ... }`。
- 角色固定为 `ADMIN`、`STUDENT`、`TEACHER`；前端控制可见性，后端执行最终授权。
- 密码只保存 BCrypt 哈希；仓库不得保存真实密码、完整 JWT、数据库生产凭据或论文正文日志。
- 前端业务数据不得继续使用 `localStorage`；第一阶段仅允许用它保存访问令牌和当前用户会话。
- Flyway 已合并迁移不可修改。迁移编号段为：1号 `V001-V099`，2号 `V100-V199`，3号 `V200-V299`，4号 `V300-V399`，5号 `V400-V499`。
- 现有未提交的 `main.tex`、README 删除及 LaTeX 输出属于原工作区状态；实施时不得把它们加入本计划的提交。
- Task 1-6 在 `feature/1-foundation` 完成，Task 7-9 在 `feature/6-quality-deploy` 完成；两条分支分别测试后合并到 `develop`，禁止直接向 `master` 提交业务代码。

## Planned File Structure

```text
summer-practical-training/
  .gitignore
  compose.yaml
  scripts/verify.ps1
  admin-web/
    src/app/api/http.js
    src/app/auth/access.js
    src/app/auth/session.js
    src/app/**/__tests__/*.test.js
  backend/
    pom.xml
    src/main/java/com/team/paper/
      PaperSystemApplication.java
      common/api/ApiResponse.java
      common/error/*
      common/security/*
      health/HealthController.java
    src/main/resources/
      application.yml
      db/migration/V001__create_app_user.sql
    src/test/**
  docs/api/openapi.yaml
  docs/development/parallel-boundaries.md
  docs/development/quick-start.md
```

---

### Task 1: Git 基线和忽略规则

**Owner:** 1号

**Files:**
- Create: `.gitignore`
- Verify only: `CST328项目实训文档tex模板/02_概要设计/main.tex`
- Verify only: `README.md`

**Interfaces:**
- Consumes: 已确认的六人并行开发设计和当前 Git 状态。
- Produces: 不跟踪 IDE、LaTeX、Node 和 Maven 构建产物的仓库基线。

- [ ] **Step 1: 记录原工作区已有改动，避免误提交**

Run:

```powershell
git status --short
git diff -- CST328项目实训文档tex模板/02_概要设计/main.tex
git diff -- README.md
```

Expected: 能看到原有 `main.tex` 修改、README 删除以及 `.vscode`、LaTeX 输出；这些文件不进入本任务暂存区。

- [ ] **Step 2: 创建根目录忽略规则**

Create `.gitignore`:

```gitignore
# IDE
.vscode/
.idea/

# LaTeX intermediates
*.aux
*.fdb_latexmk
*.fls
*.log
*.out
*.synctex.gz
*.toc

# Java / Maven
backend/target/
*.class

# Node / Vite
admin-web/node_modules/
admin-web/dist/

# Local configuration and generated files
.env
*.local
storage/
```

- [ ] **Step 3: 验证忽略规则命中已知临时文件**

Run:

```powershell
git check-ignore -v .vscode
git check-ignore -v CST328项目实训文档tex模板/02_概要设计/main.aux
git check-ignore -v CST328项目实训文档tex模板/02_概要设计/main.synctex.gz
```

Expected: 三条命令均输出 `.gitignore` 中对应规则；`main.pdf` 不应被忽略。

- [ ] **Step 4: 只提交忽略规则**

Run:

```powershell
git add .gitignore
git diff --cached --name-only
git commit -m "chore: add repository ignore rules"
```

Expected: 暂存列表只有 `.gitignore`；提交成功。

---

### Task 2: Spring Boot 可启动基线

**Owner:** 1号

**Files:**
- Create: `backend/pom.xml`
- Create: `backend/src/main/java/com/team/paper/PaperSystemApplication.java`
- Create: `backend/src/main/resources/application.yml`
- Create: `backend/src/test/resources/application-test.yml`
- Test: `backend/src/test/java/com/team/paper/PaperSystemApplicationTest.java`

**Interfaces:**
- Consumes: JDK 17、MySQL 环境变量约定 `DB_URL`、`DB_USERNAME`、`DB_PASSWORD`。
- Produces: `com.team.paper` 根包、Maven 构建入口和后续模块共享的 Spring 容器。

- [ ] **Step 1: 编写会失败的上下文测试**

Create `backend/src/test/java/com/team/paper/PaperSystemApplicationTest.java`:

```java
package com.team.paper;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
class PaperSystemApplicationTest {
    @Test
    void contextLoads() {
    }
}
```

- [ ] **Step 2: 创建 Maven 工程描述**

Create `backend/pom.xml`:

```xml
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://maven.apache.org/POM/4.0.0 https://maven.apache.org/xsd/maven-4.0.0.xsd">
    <modelVersion>4.0.0</modelVersion>
    <parent>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-parent</artifactId>
        <version>3.3.5</version>
        <relativePath/>
    </parent>
    <groupId>com.team</groupId>
    <artifactId>paper-system</artifactId>
    <version>0.1.0-SNAPSHOT</version>
    <name>paper-system</name>
    <properties>
        <java.version>17</java.version>
        <jjwt.version>0.12.6</jjwt.version>
        <testcontainers.version>1.20.3</testcontainers.version>
    </properties>
    <dependencies>
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-web</artifactId>
        </dependency>
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-validation</artifactId>
        </dependency>
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-security</artifactId>
        </dependency>
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-data-jpa</artifactId>
        </dependency>
        <dependency>
            <groupId>org.flywaydb</groupId>
            <artifactId>flyway-core</artifactId>
        </dependency>
        <dependency>
            <groupId>org.flywaydb</groupId>
            <artifactId>flyway-mysql</artifactId>
        </dependency>
        <dependency>
            <groupId>com.mysql</groupId>
            <artifactId>mysql-connector-j</artifactId>
            <scope>runtime</scope>
        </dependency>
        <dependency>
            <groupId>io.jsonwebtoken</groupId>
            <artifactId>jjwt-api</artifactId>
            <version>${jjwt.version}</version>
        </dependency>
        <dependency>
            <groupId>io.jsonwebtoken</groupId>
            <artifactId>jjwt-impl</artifactId>
            <version>${jjwt.version}</version>
            <scope>runtime</scope>
        </dependency>
        <dependency>
            <groupId>io.jsonwebtoken</groupId>
            <artifactId>jjwt-jackson</artifactId>
            <version>${jjwt.version}</version>
            <scope>runtime</scope>
        </dependency>
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-test</artifactId>
            <scope>test</scope>
        </dependency>
        <dependency>
            <groupId>org.springframework.security</groupId>
            <artifactId>spring-security-test</artifactId>
            <scope>test</scope>
        </dependency>
        <dependency>
            <groupId>com.h2database</groupId>
            <artifactId>h2</artifactId>
            <scope>test</scope>
        </dependency>
        <dependency>
            <groupId>org.testcontainers</groupId>
            <artifactId>junit-jupiter</artifactId>
            <version>${testcontainers.version}</version>
            <scope>test</scope>
        </dependency>
        <dependency>
            <groupId>org.testcontainers</groupId>
            <artifactId>mysql</artifactId>
            <version>${testcontainers.version}</version>
            <scope>test</scope>
        </dependency>
    </dependencies>
    <build>
        <plugins>
            <plugin>
                <groupId>org.springframework.boot</groupId>
                <artifactId>spring-boot-maven-plugin</artifactId>
            </plugin>
        </plugins>
    </build>
</project>
```

- [ ] **Step 3: 运行测试并确认因应用入口缺失而失败**

Run:

```powershell
Set-Location backend
mvn -Dtest=PaperSystemApplicationTest test
```

Expected: FAIL，日志包含无法找到 `@SpringBootConfiguration`。

- [ ] **Step 4: 创建应用入口和配置**

Create `backend/src/main/java/com/team/paper/PaperSystemApplication.java`:

```java
package com.team.paper;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class PaperSystemApplication {
    public static void main(String[] args) {
        SpringApplication.run(PaperSystemApplication.class, args);
    }
}
```

Create `backend/src/main/resources/application.yml`:

```yaml
server:
  port: 8080
spring:
  application:
    name: paper-system
  datasource:
    url: ${DB_URL:jdbc:mysql://localhost:3306/paper_system?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai}
    username: ${DB_USERNAME:paper_user}
    password: ${DB_PASSWORD:paper_dev_password}
  jpa:
    hibernate:
      ddl-auto: validate
    open-in-view: false
  flyway:
    enabled: true
paper:
  security:
    jwt:
      secret: ${JWT_SECRET:paper-system-development-secret-32-bytes-minimum}
      ttl: PT2H
```

Create `backend/src/test/resources/application-test.yml`:

```yaml
spring:
  datasource:
    url: jdbc:h2:mem:paper_test;MODE=MySQL;DB_CLOSE_DELAY=-1
    username: sa
    password:
  jpa:
    hibernate:
      ddl-auto: none
  flyway:
    enabled: false
```

- [ ] **Step 5: 运行测试并提交**

Run:

```powershell
mvn -Dtest=PaperSystemApplicationTest test
Set-Location ..
git add backend/pom.xml backend/src
git commit -m "feat: bootstrap Spring Boot backend"
```

Expected: `Tests run: 1, Failures: 0, Errors: 0`，随后提交成功。

---

### Task 3: 统一响应和异常处理

**Owner:** 1号

**Files:**
- Create: `backend/src/main/java/com/team/paper/common/api/ApiResponse.java`
- Create: `backend/src/main/java/com/team/paper/common/error/ErrorCode.java`
- Create: `backend/src/main/java/com/team/paper/common/error/BusinessException.java`
- Create: `backend/src/main/java/com/team/paper/common/error/GlobalExceptionHandler.java`
- Create: `backend/src/main/java/com/team/paper/health/HealthController.java`
- Test: `backend/src/test/java/com/team/paper/common/api/ApiResponseTest.java`
- Test: `backend/src/test/java/com/team/paper/common/error/GlobalExceptionHandlerTest.java`
- Test: `backend/src/test/java/com/team/paper/health/HealthControllerTest.java`

**Interfaces:**
- Consumes: Spring MVC 和 `/api/v1` 约定。
- Produces: `ApiResponse.success(T)`、`BusinessException(HttpStatus, ErrorCode, String)` 和健康检查 `GET /api/v1/health`。

- [ ] **Step 1: 编写失败的响应对象测试**

Create `backend/src/test/java/com/team/paper/common/api/ApiResponseTest.java`:

```java
package com.team.paper.common.api;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ApiResponseTest {
    @Test
    void successUsesStableEnvelope() {
        ApiResponse<String> response = ApiResponse.success("ok");
        assertThat(response.code()).isZero();
        assertThat(response.message()).isEqualTo("success");
        assertThat(response.data()).isEqualTo("ok");
    }
}
```

Create `backend/src/test/java/com/team/paper/common/error/GlobalExceptionHandlerTest.java`:

```java
package com.team.paper.common.error;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import static org.assertj.core.api.Assertions.assertThat;

class GlobalExceptionHandlerTest {
    @Test
    void returnsConflictStatusAndStableErrorEnvelope() {
        GlobalExceptionHandler handler = new GlobalExceptionHandler();

        var response = handler.handleBusiness(new BusinessException(
                HttpStatus.CONFLICT,
                ErrorCode.CONFLICT,
                "论文版本已更新"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().code()).isEqualTo(1009);
        assertThat(response.getBody().message()).isEqualTo("论文版本已更新");
        assertThat(response.getBody().data()).isNull();
    }
}
```

- [ ] **Step 2: 运行测试确认类型尚不存在**

Run: `Set-Location backend; mvn -Dtest=ApiResponseTest,GlobalExceptionHandlerTest test`

Expected: FAIL，编译错误包含 `cannot find symbol ApiResponse` 或 `cannot find symbol GlobalExceptionHandler`。

- [ ] **Step 3: 实现响应和业务异常类型**

Create `backend/src/main/java/com/team/paper/common/api/ApiResponse.java`:

```java
package com.team.paper.common.api;

public record ApiResponse<T>(int code, String message, T data) {
    public static <T> ApiResponse<T> success(T data) {
        return new ApiResponse<>(0, "success", data);
    }

    public static ApiResponse<Void> failure(int code, String message) {
        return new ApiResponse<>(code, message, null);
    }
}
```

Create `backend/src/main/java/com/team/paper/common/error/ErrorCode.java`:

```java
package com.team.paper.common.error;

public enum ErrorCode {
    BAD_REQUEST(1000),
    UNAUTHORIZED(1001),
    FORBIDDEN(1003),
    NOT_FOUND(1004),
    CONFLICT(1009),
    INTERNAL_ERROR(1500);

    private final int code;

    ErrorCode(int code) {
        this.code = code;
    }

    public int code() {
        return code;
    }
}
```

Create `backend/src/main/java/com/team/paper/common/error/BusinessException.java`:

```java
package com.team.paper.common.error;

import org.springframework.http.HttpStatus;

public class BusinessException extends RuntimeException {
    private final HttpStatus status;
    private final ErrorCode errorCode;

    public BusinessException(HttpStatus status, ErrorCode errorCode, String message) {
        super(message);
        this.status = status;
        this.errorCode = errorCode;
    }

    public HttpStatus status() {
        return status;
    }

    public ErrorCode errorCode() {
        return errorCode;
    }
}
```

Create `backend/src/main/java/com/team/paper/common/error/GlobalExceptionHandler.java`:

```java
package com.team.paper.common.error;

import com.team.paper.common.api.ApiResponse;
import jakarta.validation.ConstraintViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {
    @ExceptionHandler(BusinessException.class)
    ResponseEntity<ApiResponse<Void>> handleBusiness(BusinessException exception) {
        return ResponseEntity.status(exception.status())
                .body(ApiResponse.failure(exception.errorCode().code(), exception.getMessage()));
    }

    @ExceptionHandler({MethodArgumentNotValidException.class, ConstraintViolationException.class})
    ResponseEntity<ApiResponse<Void>> handleValidation(Exception exception) {
        return ResponseEntity.badRequest()
                .body(ApiResponse.failure(ErrorCode.BAD_REQUEST.code(), "请求参数不合法"));
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ApiResponse<Void>> handleUnexpected(Exception exception) {
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiResponse.failure(ErrorCode.INTERNAL_ERROR.code(), "服务器内部错误"));
    }
}
```

- [ ] **Step 4: 增加健康检查及其失败测试**

Run: `mvn -Dtest=ApiResponseTest,GlobalExceptionHandlerTest test`

Expected: `Tests run: 2, Failures: 0, Errors: 0`。

Create `backend/src/test/java/com/team/paper/health/HealthControllerTest.java`:

```java
package com.team.paper.health;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = HealthController.class)
@AutoConfigureMockMvc(addFilters = false)
class HealthControllerTest {
    @Autowired
    private MockMvc mockMvc;

    @Test
    void returnsStableHealthEnvelope() throws Exception {
        mockMvc.perform(get("/api/v1/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.message").value("success"))
                .andExpect(jsonPath("$.data.status").value("UP"));
    }
}
```

Run: `mvn -Dtest=HealthControllerTest test`

Expected: FAIL，编译错误包含 `cannot find symbol HealthController`。

- [ ] **Step 5: 实现健康检查**

Create `backend/src/main/java/com/team/paper/health/HealthController.java`:

```java
package com.team.paper.health;

import com.team.paper.common.api.ApiResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/health")
public class HealthController {
    @GetMapping
    ApiResponse<Map<String, String>> health() {
        return ApiResponse.success(Map.of("status", "UP"));
    }
}
```

- [ ] **Step 6: 运行测试并提交**

Run:

```powershell
mvn -Dtest=ApiResponseTest,GlobalExceptionHandlerTest,HealthControllerTest test
Set-Location ..
git add backend/src/main/java/com/team/paper/common backend/src/main/java/com/team/paper/health backend/src/test/java/com/team/paper/common backend/src/test/java/com/team/paper/health
git commit -m "feat: add API envelope and exception handling"
```

Expected: `Tests run: 3, Failures: 0, Errors: 0`，随后提交成功。

---

### Task 4: JWT 安全基础

**Owner:** 1号

**Files:**
- Create: `backend/src/main/java/com/team/paper/common/security/Role.java`
- Create: `backend/src/main/java/com/team/paper/common/security/AuthenticatedUser.java`
- Create: `backend/src/main/java/com/team/paper/common/security/JwtProperties.java`
- Create: `backend/src/main/java/com/team/paper/common/security/JwtTokenService.java`
- Create: `backend/src/main/java/com/team/paper/common/security/JwtAuthenticationFilter.java`
- Create: `backend/src/main/java/com/team/paper/common/security/SecurityErrorHandler.java`
- Create: `backend/src/main/java/com/team/paper/common/security/SecurityConfig.java`
- Test: `backend/src/test/java/com/team/paper/common/security/JwtTokenServiceTest.java`
- Test: `backend/src/test/java/com/team/paper/common/security/SecurityErrorHandlerTest.java`

**Interfaces:**
- Consumes: `paper.security.jwt.secret`、`paper.security.jwt.ttl`。
- Produces: `issue(long userId, Role role)`、`parse(String token)`、Bearer JWT 到 Spring Security Authentication 的转换，以及统一 JSON 格式的 401/403 响应。

- [ ] **Step 1: 编写失败的令牌往返测试**

Create `backend/src/test/java/com/team/paper/common/security/JwtTokenServiceTest.java`:

```java
package com.team.paper.common.security;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

class JwtTokenServiceTest {
    @Test
    void issuesAndParsesUserIdentity() {
        Clock clock = Clock.fixed(Instant.parse("2026-07-14T00:00:00Z"), ZoneOffset.UTC);
        JwtProperties properties = new JwtProperties(
                "0123456789abcdef0123456789abcdef",
                Duration.ofHours(2));
        JwtTokenService service = new JwtTokenService(properties, clock);

        String token = service.issue(42L, Role.STUDENT);
        AuthenticatedUser user = service.parse(token);

        assertThat(user.userId()).isEqualTo(42L);
        assertThat(user.role()).isEqualTo(Role.STUDENT);
    }
}
```

- [ ] **Step 2: 运行测试确认安全类型尚不存在**

Run: `Set-Location backend; mvn -Dtest=JwtTokenServiceTest test`

Expected: FAIL，编译错误包含 `cannot find symbol JwtTokenService`。

- [ ] **Step 3: 实现角色、属性和令牌服务**

Create `backend/src/main/java/com/team/paper/common/security/Role.java`:

```java
package com.team.paper.common.security;

public enum Role {
    ADMIN,
    STUDENT,
    TEACHER
}
```

Create `backend/src/main/java/com/team/paper/common/security/AuthenticatedUser.java`:

```java
package com.team.paper.common.security;

public record AuthenticatedUser(long userId, Role role) {
}
```

Create `backend/src/main/java/com/team/paper/common/security/JwtProperties.java`:

```java
package com.team.paper.common.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties(prefix = "paper.security.jwt")
public record JwtProperties(String secret, Duration ttl) {
}
```

Create `backend/src/main/java/com/team/paper/common/security/JwtTokenService.java`:

```java
package com.team.paper.common.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.Date;

@Service
public class JwtTokenService {
    private final JwtProperties properties;
    private final Clock clock;
    private final SecretKey key;

    public JwtTokenService(JwtProperties properties, Clock clock) {
        this.properties = properties;
        this.clock = clock;
        this.key = Keys.hmacShaKeyFor(properties.secret().getBytes(StandardCharsets.UTF_8));
    }

    public String issue(long userId, Role role) {
        Instant now = clock.instant();
        return Jwts.builder()
                .subject(Long.toString(userId))
                .claim("role", role.name())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(properties.ttl())))
                .signWith(key)
                .compact();
    }

    public AuthenticatedUser parse(String token) {
        Claims claims = Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload();
        return new AuthenticatedUser(
                Long.parseLong(claims.getSubject()),
                Role.valueOf(claims.get("role", String.class)));
    }
}
```

- [ ] **Step 4: 运行令牌测试确认通过**

Run: `mvn -Dtest=JwtTokenServiceTest test`

Expected: `Tests run: 1, Failures: 0, Errors: 0`。

- [ ] **Step 5: 编写失败的安全错误响应测试**

Create `backend/src/test/java/com/team/paper/common/security/SecurityErrorHandlerTest.java`:

```java
package com.team.paper.common.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.InsufficientAuthenticationException;

import static org.assertj.core.api.Assertions.assertThat;

class SecurityErrorHandlerTest {
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final SecurityErrorHandler handler = new SecurityErrorHandler(objectMapper);

    @Test
    void writesUnauthorizedEnvelope() throws Exception {
        var response = new MockHttpServletResponse();
        handler.commence(
                new MockHttpServletRequest(),
                response,
                new InsufficientAuthenticationException("missing token"));

        JsonNode body = objectMapper.readTree(response.getContentAsByteArray());
        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(body.get("code").asInt()).isEqualTo(1001);
        assertThat(body.get("data").isNull()).isTrue();
    }

    @Test
    void writesForbiddenEnvelope() throws Exception {
        var response = new MockHttpServletResponse();
        handler.handle(
                new MockHttpServletRequest(),
                response,
                new AccessDeniedException("denied"));

        JsonNode body = objectMapper.readTree(response.getContentAsByteArray());
        assertThat(response.getStatus()).isEqualTo(403);
        assertThat(body.get("code").asInt()).isEqualTo(1003);
        assertThat(body.get("data").isNull()).isTrue();
    }
}
```

Run: `mvn -Dtest=SecurityErrorHandlerTest test`

Expected: FAIL，编译错误包含 `cannot find symbol SecurityErrorHandler`。

- [ ] **Step 6: 实现 Bearer 过滤器、错误处理器和安全配置**

Create `backend/src/main/java/com/team/paper/common/security/JwtAuthenticationFilter.java`:

```java
package com.team.paper.common.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {
    private final JwtTokenService tokenService;

    public JwtAuthenticationFilter(JwtTokenService tokenService) {
        this.tokenService = tokenService;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String authorization = request.getHeader("Authorization");
        if (authorization != null && authorization.startsWith("Bearer ")) {
            try {
                AuthenticatedUser user = tokenService.parse(authorization.substring(7));
                var authority = new SimpleGrantedAuthority("ROLE_" + user.role().name());
                var authentication = new UsernamePasswordAuthenticationToken(user, null, List.of(authority));
                SecurityContextHolder.getContext().setAuthentication(authentication);
            } catch (RuntimeException ignored) {
                SecurityContextHolder.clearContext();
            }
        }
        filterChain.doFilter(request, response);
    }
}
```

Create `backend/src/main/java/com/team/paper/common/security/SecurityErrorHandler.java`:

```java
package com.team.paper.common.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.team.paper.common.api.ApiResponse;
import com.team.paper.common.error.ErrorCode;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

@Component
public class SecurityErrorHandler implements AuthenticationEntryPoint, AccessDeniedHandler {
    private final ObjectMapper objectMapper;

    public SecurityErrorHandler(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response,
                         AuthenticationException exception) throws IOException, ServletException {
        write(response, HttpServletResponse.SC_UNAUTHORIZED,
                ApiResponse.failure(ErrorCode.UNAUTHORIZED.code(), "请先登录"));
    }

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response,
                       AccessDeniedException exception) throws IOException, ServletException {
        write(response, HttpServletResponse.SC_FORBIDDEN,
                ApiResponse.failure(ErrorCode.FORBIDDEN.code(), "无权访问"));
    }

    private void write(HttpServletResponse response, int status, ApiResponse<Void> body) throws IOException {
        response.setStatus(status);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        objectMapper.writeValue(response.getOutputStream(), body);
    }
}
```

Create `backend/src/main/java/com/team/paper/common/security/SecurityConfig.java`:

```java
package com.team.paper.common.security;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import java.time.Clock;

@Configuration
@EnableConfigurationProperties(JwtProperties.class)
public class SecurityConfig {
    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http,
                                            JwtAuthenticationFilter jwtAuthenticationFilter,
                                            SecurityErrorHandler securityErrorHandler) throws Exception {
        return http
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers("/api/v1/health", "/api/v1/auth/login").permitAll()
                        .anyRequest().authenticated())
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint(securityErrorHandler)
                        .accessDeniedHandler(securityErrorHandler))
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)
                .build();
    }
}
```

- [ ] **Step 7: 运行全部后端测试并提交**

Run:

```powershell
mvn test
Set-Location ..
git add backend/src/main/java/com/team/paper/common/security backend/src/test/java/com/team/paper/common/security
git commit -m "feat: add JWT security foundation"
```

Expected: Maven 输出 `BUILD SUCCESS`，随后提交成功。

---

### Task 5: MySQL、Flyway 和本地运行环境

**Owner:** 1号

**Files:**
- Create: `compose.yaml`
- Create: `.env.example`
- Create: `backend/src/main/resources/db/migration/V001__create_app_user.sql`
- Test: `backend/src/test/java/com/team/paper/database/FlywayMigrationTest.java`

**Interfaces:**
- Consumes: 数据库名 `paper_system`、开发用户 `paper_user`。
- Produces: MySQL 8.0 服务、`app_user` 基表和其他成员可继续追加的 Flyway 迁移链。

- [ ] **Step 1: 编写 MySQL 迁移集成测试**

Create `backend/src/test/java/com/team/paper/database/FlywayMigrationTest.java`:

```java
package com.team.paper.database;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Testcontainers
class FlywayMigrationTest {
    @Container
    static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.0")
            .withDatabaseName("paper_system")
            .withUsername("paper_user")
            .withPassword("paper_test_password");

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", MYSQL::getJdbcUrl);
        registry.add("spring.datasource.username", MYSQL::getUsername);
        registry.add("spring.datasource.password", MYSQL::getPassword);
        registry.add("spring.flyway.enabled", () -> true);
    }

    @Autowired
    JdbcTemplate jdbcTemplate;

    @Test
    void createsAppUserTable() {
        Integer count = jdbcTemplate.queryForObject(
                "select count(*) from information_schema.tables where table_schema = database() and table_name = 'app_user'",
                Integer.class);
        assertThat(count).isEqualTo(1);
    }
}
```

- [ ] **Step 2: 运行测试确认迁移尚不存在**

Run: `Set-Location backend; mvn -Dtest=FlywayMigrationTest test`

Expected: FAIL，断言显示 `expected: 1 but was: 0`。本测试要求本机 Docker 正常运行。

- [ ] **Step 3: 创建首个不可变迁移**

Create `backend/src/main/resources/db/migration/V001__create_app_user.sql`:

```sql
CREATE TABLE app_user (
    id BIGINT NOT NULL AUTO_INCREMENT,
    username VARCHAR(64) NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    display_name VARCHAR(100) NOT NULL,
    role VARCHAR(20) NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uk_app_user_username UNIQUE (username),
    CONSTRAINT chk_app_user_role CHECK (role IN ('ADMIN', 'STUDENT', 'TEACHER'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
```

- [ ] **Step 4: 创建本地 MySQL Compose 配置**

Create `.env.example`:

```dotenv
MYSQL_ROOT_PASSWORD=paper_root_dev_password
MYSQL_DATABASE=paper_system
MYSQL_USER=paper_user
MYSQL_PASSWORD=paper_dev_password
JWT_SECRET=replace-with-at-least-32-random-bytes
```

Create `compose.yaml`:

```yaml
services:
  mysql:
    image: mysql:8.0
    container_name: paper-system-mysql
    environment:
      MYSQL_ROOT_PASSWORD: ${MYSQL_ROOT_PASSWORD:-paper_root_dev_password}
      MYSQL_DATABASE: ${MYSQL_DATABASE:-paper_system}
      MYSQL_USER: ${MYSQL_USER:-paper_user}
      MYSQL_PASSWORD: ${MYSQL_PASSWORD:-paper_dev_password}
    ports:
      - "3306:3306"
    volumes:
      - paper-mysql-data:/var/lib/mysql
    healthcheck:
      test: ["CMD-SHELL", "mysqladmin ping -h localhost -p$$MYSQL_ROOT_PASSWORD"]
      interval: 5s
      timeout: 5s
      retries: 20

volumes:
  paper-mysql-data:
```

- [ ] **Step 5: 重新运行迁移测试并提交**

Run:

```powershell
mvn -Dtest=FlywayMigrationTest test
Set-Location ..
docker compose config
git add compose.yaml .env.example backend/src/main/resources/db/migration backend/src/test/java/com/team/paper/database
git commit -m "feat: add MySQL and Flyway baseline"
```

Expected: 迁移测试通过，`docker compose config` 退出码为0，随后提交成功。

---

### Task 6: OpenAPI 契约和六人并行边界

**Owner:** 1号维护根契约；2～5号审核各自命名空间；6号审核前端可消费性。

**Files:**
- Create: `docs/api/openapi.yaml`
- Create: `docs/development/parallel-boundaries.md`

**Interfaces:**
- Consumes: `/api/v1`、统一响应、三角色和模块 M01-M11。
- Produces: 可校验的 OpenAPI 根契约、每名成员的接口前缀和迁移编号段。

- [ ] **Step 1: 创建最小可运行 OpenAPI 文档**

Create `docs/api/openapi.yaml`:

```yaml
openapi: 3.1.0
info:
  title: 在线论文文档自动生成系统 API
  version: 0.1.0
servers:
  - url: /api/v1
tags:
  - name: Foundation
  - name: AccountTemplate
  - name: PaperEditor
  - name: ReferenceExport
  - name: ReviewHistory
paths:
  /health:
    get:
      tags: [Foundation]
      operationId: getHealth
      responses:
        '200':
          description: 服务正常
          content:
            application/json:
              schema:
                $ref: '#/components/schemas/HealthResponse'
components:
  securitySchemes:
    bearerAuth:
      type: http
      scheme: bearer
      bearerFormat: JWT
  schemas:
    HealthData:
      type: object
      required: [status]
      properties:
        status:
          type: string
          const: UP
    HealthResponse:
      type: object
      required: [code, message, data]
      properties:
        code:
          type: integer
          const: 0
        message:
          type: string
          const: success
        data:
          $ref: '#/components/schemas/HealthData'
    ErrorResponse:
      type: object
      required: [code, message, data]
      properties:
        code:
          type: integer
          minimum: 1
        message:
          type: string
          minLength: 1
        data:
          type: 'null'
```

- [ ] **Step 2: 校验 OpenAPI 文件**

Run:

```powershell
npx --yes @redocly/cli@1.25.5 lint docs/api/openapi.yaml
```

Expected: 输出 `Woohoo! Your API description is valid.`，退出码为0。

- [ ] **Step 3: 写明不可重叠的成员边界**

Create `docs/development/parallel-boundaries.md`:

```markdown
# 六人并行边界

| 成员 | 后端包 | 前端模块 | OpenAPI tag | Flyway 编号 |
|---|---|---|---|---|
| 1号 | `common`、`health` | 无业务模块 | `Foundation` | `V001-V099` |
| 2号 | `auth`、`college`、`template` | `account-template` | `AccountTemplate` | `V100-V199` |
| 3号 | `paper` | `paper-editor` | `PaperEditor` | `V200-V299` |
| 4号 | `reference`、`export` | `reference-export` | `ReferenceExport` | `V300-V399` |
| 5号 | `review` | `review-history` | `ReviewHistory` | `V400-V499` |
| 6号 | 无业务 Repository | `app`、`shared` | 审核全部 tag | 不创建迁移 |

## 合并规则

1. 每个接口必须先写入 OpenAPI，再编写前后端实现。
2. 每个模块只能直接访问自己的 Repository；跨模块通过 Service 接口调用。
3. 修改 `backend/pom.xml`、后端安全配置或公共响应必须由1号审核。
4. 修改 `admin-web/package.json`、顶层路由、请求层或公共布局必须由6号审核。
5. 已合并的 Flyway 文件不允许改写，只能在本人的编号段内新增迁移。
6. 2～5号在公共基线合并前使用 Mock；Mock 的字段名必须与 OpenAPI 完全一致。
```

- [ ] **Step 4: 提交契约**

Run:

```powershell
git add docs/api/openapi.yaml docs/development/parallel-boundaries.md
git commit -m "docs: define API and parallel development boundaries"
```

Expected: 提交成功，2～5号可以从该提交创建各自功能分支。

---

### Task 7: 前端测试基线、会话和 HTTP 请求层

**Owner:** 6号

**Files:**
- Modify: `admin-web/package.json`
- Modify: `admin-web/vite.config.js`
- Modify generated: `admin-web/package-lock.json`
- Create: `admin-web/src/app/auth/session.js`
- Create: `admin-web/src/app/api/http.js`
- Test: `admin-web/src/app/api/__tests__/http.test.js`

**Interfaces:**
- Consumes: `/api/v1`、Bearer JWT、统一响应结构。
- Produces: `saveSession`、`getSession`、`clearSession`、`request` 和 `ApiError`，供所有前端模块使用。

- [ ] **Step 1: 安装固定测试依赖并增加脚本**

Run:

```powershell
Set-Location admin-web
npm install --save-dev vitest@2.1.9 jsdom@25.0.1
npm pkg set scripts.test="vitest run"
```

Expected: `package.json` 出现 `"test": "vitest run"`，`package-lock.json` 同步更新。

- [ ] **Step 2: 配置 Vitest**

Replace `admin-web/vite.config.js` with:

```js
import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

export default defineConfig({
  plugins: [vue()],
  server: {
    port: 5173,
    open: true,
  },
  test: {
    environment: 'jsdom',
    clearMocks: true,
  },
})
```

- [ ] **Step 3: 编写失败的 HTTP 层测试**

Create `admin-web/src/app/api/__tests__/http.test.js`:

```js
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiError, request } from '../http'
import { getSession, saveSession } from '../../auth/session'

describe('request', () => {
  beforeEach(() => localStorage.clear())

  it('adds bearer token and returns response data', async () => {
    saveSession({ token: 'token-123', user: { id: 7, role: 'STUDENT' } })
    const fetchImpl = vi.fn().mockResolvedValue({
      ok: true,
      status: 200,
      json: async () => ({ code: 0, message: 'success', data: { status: 'UP' } }),
    })

    const data = await request('/health', { fetchImpl })

    expect(data).toEqual({ status: 'UP' })
    expect(fetchImpl).toHaveBeenCalledWith('/api/v1/health', expect.objectContaining({
      headers: expect.objectContaining({ Authorization: 'Bearer token-123' }),
    }))
  })

  it('clears session on unauthorized response', async () => {
    saveSession({ token: 'expired', user: { id: 7, role: 'STUDENT' } })
    const fetchImpl = vi.fn().mockResolvedValue({
      ok: false,
      status: 401,
      json: async () => ({ code: 1001, message: '登录已失效', data: null }),
    })

    await expect(request('/papers', { fetchImpl })).rejects.toBeInstanceOf(ApiError)
    expect(getSession()).toBeNull()
  })
})
```

- [ ] **Step 4: 运行测试确认模块尚不存在**

Run: `npm test -- src/app/api/__tests__/http.test.js`

Expected: FAIL，错误包含 `Failed to resolve import "../http"`。

- [ ] **Step 5: 实现会话存储**

Create `admin-web/src/app/auth/session.js`:

```js
const SESSION_KEY = 'pps_session'

export function saveSession(session) {
  localStorage.setItem(SESSION_KEY, JSON.stringify(session))
}

export function getSession() {
  const raw = localStorage.getItem(SESSION_KEY)
  if (!raw) return null
  try {
    const session = JSON.parse(raw)
    return session?.token && session?.user ? session : null
  } catch {
    return null
  }
}

export function clearSession() {
  localStorage.removeItem(SESSION_KEY)
}
```

- [ ] **Step 6: 实现统一 HTTP 请求层**

Create `admin-web/src/app/api/http.js`:

```js
import { clearSession, getSession } from '../auth/session'

const API_BASE_URL = import.meta.env.VITE_API_BASE_URL || '/api/v1'

export class ApiError extends Error {
  constructor(status, code, message) {
    super(message)
    this.name = 'ApiError'
    this.status = status
    this.code = code
  }
}

export async function request(path, options = {}) {
  const { method = 'GET', body, headers = {}, fetchImpl = fetch } = options
  const session = getSession()
  const requestHeaders = { ...headers }
  if (body !== undefined) requestHeaders['Content-Type'] = 'application/json'
  if (session?.token) requestHeaders.Authorization = `Bearer ${session.token}`

  const response = await fetchImpl(`${API_BASE_URL}${path}`, {
    method,
    headers: requestHeaders,
    body: body === undefined ? undefined : JSON.stringify(body),
  })
  const payload = await response.json()

  if (response.status === 401) clearSession()
  if (!response.ok || payload.code !== 0) {
    throw new ApiError(response.status, payload.code, payload.message || '请求失败')
  }
  return payload.data
}
```

- [ ] **Step 7: 运行测试和构建并提交**

Run:

```powershell
npm test -- src/app/api/__tests__/http.test.js
npm run build
Set-Location ..
git add admin-web/package.json admin-web/package-lock.json admin-web/vite.config.js admin-web/src/app
git commit -m "feat: add frontend session and HTTP foundation"
```

Expected: Vitest 输出 `2 passed`，Vite 构建成功，随后提交成功。

---

### Task 8: 可测试的角色路由守卫

**Owner:** 6号

**Files:**
- Create: `admin-web/src/app/auth/access.js`
- Test: `admin-web/src/app/auth/__tests__/access.test.js`
- Modify: `admin-web/src/router/index.js`
- Create: `admin-web/src/views/ForbiddenView.vue`

**Interfaces:**
- Consumes: 现有 `currentUser()`；兼容旧的 `admin/student/teacher` 小写角色。
- Produces: `resolveRouteAccess(to, user)`；新路由元数据统一使用大写角色。

- [ ] **Step 1: 编写角色守卫失败测试**

Create `admin-web/src/app/auth/__tests__/access.test.js`:

```js
import { describe, expect, it } from 'vitest'
import { resolveRouteAccess } from '../access'

describe('resolveRouteAccess', () => {
  it('allows public routes', () => {
    expect(resolveRouteAccess({ meta: { public: true } }, null)).toBe(true)
  })

  it('redirects anonymous users to login', () => {
    expect(resolveRouteAccess({ fullPath: '/papers', meta: {} }, null)).toEqual({
      path: '/login',
      query: { redirect: '/papers' },
    })
  })

  it('accepts legacy lowercase role and denies a mismatched role', () => {
    expect(resolveRouteAccess({ meta: { roles: ['ADMIN'] } }, { role: 'admin' })).toBe(true)
    expect(resolveRouteAccess({ meta: { roles: ['ADMIN'] } }, { role: 'student' })).toEqual({ path: '/forbidden' })
  })
})
```

- [ ] **Step 2: 运行测试确认访问模块不存在**

Run: `Set-Location admin-web; npm test -- src/app/auth/__tests__/access.test.js`

Expected: FAIL，错误包含 `Failed to resolve import "../access"`。

- [ ] **Step 3: 实现纯函数守卫**

Create `admin-web/src/app/auth/access.js`:

```js
function normalizeRole(role) {
  return typeof role === 'string' ? role.toUpperCase() : ''
}

export function resolveRouteAccess(to, user) {
  if (to.meta.public) return true
  if (!user?.username && !user?.id) {
    return { path: '/login', query: { redirect: to.fullPath || '/' } }
  }
  const roles = to.meta.roles || []
  if (roles.length > 0 && !roles.map(normalizeRole).includes(normalizeRole(user.role))) {
    return { path: '/forbidden' }
  }
  return true
}
```

- [ ] **Step 4: 增加无权限页**

Create `admin-web/src/views/ForbiddenView.vue`:

```vue
<template>
  <main class="forbidden">
    <h1>无权访问</h1>
    <p>当前账号没有访问该功能的权限。</p>
    <router-link to="/templates">返回首页</router-link>
  </main>
</template>

<style scoped>
.forbidden {
  max-width: 520px;
  margin: 80px auto;
  padding: 32px;
  text-align: center;
}
</style>
```

- [ ] **Step 5: 改造路由配置，统一角色值**

Replace `admin-web/src/router/index.js` with:

```js
import { createRouter, createWebHashHistory } from 'vue-router'
import { resolveRouteAccess } from '../app/auth/access'
import { currentUser } from '../store/db'

const routes = [
  {
    path: '/login',
    name: 'login',
    component: () => import('../views/LoginView.vue'),
    meta: { public: true },
  },
  {
    path: '/forbidden',
    name: 'forbidden',
    component: () => import('../views/ForbiddenView.vue'),
  },
  {
    path: '/',
    component: () => import('../layouts/AdminLayout.vue'),
    children: [
      { path: '', redirect: '/templates' },
      {
        path: 'colleges',
        name: 'colleges',
        component: () => import('../views/CollegeView.vue'),
        meta: { roles: ['ADMIN'] },
      },
      {
        path: 'templates',
        name: 'templates',
        component: () => import('../views/TemplateListView.vue'),
        meta: { roles: ['ADMIN', 'STUDENT', 'TEACHER'] },
      },
      {
        path: 'templates/:id',
        name: 'template-detail',
        component: () => import('../views/TemplateDetailView.vue'),
        meta: { roles: ['ADMIN', 'STUDENT', 'TEACHER'] },
      },
      {
        path: 'templates-new',
        name: 'template-new',
        component: () => import('../views/TemplateEditView.vue'),
        meta: { roles: ['ADMIN'] },
      },
      {
        path: 'templates/:id/edit',
        name: 'template-edit',
        component: () => import('../views/TemplateEditView.vue'),
        meta: { roles: ['ADMIN'] },
      },
    ],
  },
]

const router = createRouter({
  history: createWebHashHistory(),
  routes,
})

router.beforeEach((to) => resolveRouteAccess(to, currentUser()))

export default router
```

- [ ] **Step 6: 运行前端测试和构建并提交**

Run:

```powershell
npm test
npm run build
Set-Location ..
git add admin-web/src/app/auth admin-web/src/router/index.js admin-web/src/views/ForbiddenView.vue
git commit -m "feat: add testable role route guard"
```

Expected: Vitest 全部通过，Vite 构建成功，随后提交成功。

---

### Task 9: 一键验证、启动文档和并行交接

**Owner:** 6号编写；1号审核并在 `develop` 执行。

**Files:**
- Create: `scripts/verify.ps1`
- Create: `docs/development/quick-start.md`

**Interfaces:**
- Consumes: Maven 后端、Vitest/Vite 前端、OpenAPI 文件。
- Produces: 统一验证入口和六名成员共同使用的启动步骤。

- [ ] **Step 1: 同步1号的后端和契约基线**

Run on `feature/6-quality-deploy`:

```powershell
git status --short
git merge --no-ff feature/1-foundation -m "merge: sync backend foundation for verification"
```

Expected: 合并前工作区为空；合并后6号分支包含 `backend/`、`compose.yaml` 和 `docs/api/openapi.yaml`。

- [ ] **Step 2: 创建一键验证脚本**

Create `scripts/verify.ps1`:

```powershell
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot

Push-Location (Join-Path $root 'backend')
try {
    & mvn test
    if ($LASTEXITCODE -ne 0) { throw "Backend tests failed with exit code $LASTEXITCODE" }
} finally {
    Pop-Location
}

Push-Location (Join-Path $root 'admin-web')
try {
    & npm ci
    if ($LASTEXITCODE -ne 0) { throw "npm ci failed with exit code $LASTEXITCODE" }
    & npm test
    if ($LASTEXITCODE -ne 0) { throw "Frontend tests failed with exit code $LASTEXITCODE" }
    & npm run build
    if ($LASTEXITCODE -ne 0) { throw "Frontend build failed with exit code $LASTEXITCODE" }
} finally {
    Pop-Location
}

& npx --yes '@redocly/cli@1.25.5' lint (Join-Path $root 'docs/api/openapi.yaml')
if ($LASTEXITCODE -ne 0) { throw "OpenAPI lint failed with exit code $LASTEXITCODE" }

Write-Host 'All foundation checks passed.'
```

- [ ] **Step 3: 创建开发启动文档**

Create `docs/development/quick-start.md`:

````markdown
# 开发环境快速启动

## 前置软件

- JDK 17
- Maven 3.9+
- Node.js 20 和 npm
- Docker Desktop 或 Docker Engine with Compose

## 启动数据库

```powershell
Copy-Item .env.example .env
docker compose up -d mysql
docker compose ps
```

`paper-system-mysql` 状态变为 `healthy` 后再启动后端。

## 启动后端

```powershell
Set-Location backend
mvn spring-boot:run
```

访问 `http://localhost:8080/api/v1/health`，响应的 `code` 为 `0`，`data.status` 为 `UP`。

## 启动前端

```powershell
Set-Location admin-web
npm ci
npm run dev
```

浏览器访问 `http://localhost:5173/#/login`。

## 提交前验证

在仓库根目录运行：

```powershell
powershell -ExecutionPolicy Bypass -File scripts/verify.ps1
```

只有脚本输出 `All foundation checks passed.` 才可以提交合并请求。

## 并行开工

- 2号从最新 `develop` 创建 `feature/2-account-template`。
- 3号从最新 `develop` 创建 `feature/3-paper-editor`。
- 4号从最新 `develop` 创建 `feature/4-reference-export`。
- 5号从最新 `develop` 创建 `feature/5-review-history`。
- 6号继续在 `feature/6-quality-deploy` 维护前端公共层和验证。
- 接口先改 `docs/api/openapi.yaml`，数据库只在本人编号段新增 Flyway 文件。
````

- [ ] **Step 4: 执行完整验证**

Run:

```powershell
powershell -ExecutionPolicy Bypass -File scripts/verify.ps1
```

Expected: 后端 Maven 测试通过、前端 Vitest 通过、Vite 构建成功、OpenAPI 校验通过，最后输出 `All foundation checks passed.`。

- [ ] **Step 5: 检查提交范围并提交**

Run:

```powershell
git status --short
git add scripts/verify.ps1 docs/development/quick-start.md
git diff --cached --check
git commit -m "docs: add foundation verification workflow"
```

Expected: 暂存内容只有验证脚本和快速启动文档；提交成功。

- [ ] **Step 6: 合并到 develop 后建立六人分支**

Run on the integration worktree after all Task 1-9 commits are reviewed:

```powershell
git switch develop
git merge --no-ff feature/1-foundation -m "merge: foundation and shared contracts"
git merge --no-ff feature/6-quality-deploy -m "merge: frontend quality foundation"
git branch feature/2-account-template
git branch feature/3-paper-editor
git branch feature/4-reference-export
git branch feature/5-review-history
git log --oneline --decorate -10
```

Expected: `develop` 包含本计划全部提交，2～5号功能分支均指向同一公共基线；`feature/6-quality-deploy` 已合并并继续用于后续质量工作。分支由对应成员自行推送并设置上游。

## Final Acceptance Checklist

- [ ] `git status --short` 不包含本计划之外的暂存文件。
- [ ] `GET /api/v1/health` 返回统一成功响应。
- [ ] JWT 测试证明 `userId` 和 `Role` 可以签发并解析。
- [ ] Testcontainers 在 MySQL 8.0 上成功执行 `V001__create_app_user.sql`。
- [ ] `docs/api/openapi.yaml` 通过 Redocly lint。
- [ ] 前端 HTTP 层为请求加入 Bearer Token，并在 401 时清除会话。
- [ ] 路由守卫兼容旧小写角色，同时以大写角色作为新契约。
- [ ] 后端测试、前端测试、前端构建和契约校验均由 `scripts/verify.ps1` 一次完成。
- [ ] 2～5号拿到独立目录、OpenAPI tag 和 Flyway 编号段，可以在不修改公共文件的情况下并行开发。
