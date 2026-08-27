package fun.commons.iam4j.identity.boot;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * iam4j-identity 微服务独立启动入口。
 *
 * <p>合并自原 boot 模块 — 扫描 {@code fun.commons.iam4j.identity} 包，
 * 注册 IamUserClient / Controller / Service Bean。
 *
 * <p>Flyway 24 张表随应用启动自动迁移（{@code spring.flyway.locations=classpath:db/migration}）。
 */
@SpringBootApplication(scanBasePackages = "fun.commons.iam4j.identity")
public class IamIdentityApplication {

    public static void main(String[] args) {
        SpringApplication.run(IamIdentityApplication.class, args);
    }
}
