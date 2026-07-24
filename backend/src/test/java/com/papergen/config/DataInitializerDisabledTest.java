package com.papergen.config;

import com.papergen.repository.SysUserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:no_demo_data;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "spring.jpa.hibernate.ddl-auto=validate",
        "app.demo-data.enabled=false",
        "app.jwt.secret=test-only-jwt-secret-key-with-at-least-32-bytes"
})
class DataInitializerDisabledTest {
    @Autowired
    SysUserRepository userRepository;

    @Test
    void freshDatabaseDoesNotReceiveKnownDemoCredentialsByDefault() {
        assertThat(userRepository.count()).isZero();
    }
}
