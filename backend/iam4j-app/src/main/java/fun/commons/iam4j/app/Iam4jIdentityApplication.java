package fun.commons.iam4j.app;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * iam4j-identity 服务启动入口。
 *
 * <p>{@code scanBasePackages = "fun.commons.iam4j"} 覆盖：
 * <ul>
 *   <li>{@code fun.commons.iam4j.app} — 本模块默认 Service 实现（DefaultIamXxxServiceImpl）</li>
 *   <li>{@code fun.commons.iam4j.{identity,realname,thirdparty}.starter} — 各 starter AutoConfiguration</li>
 * </ul>
 *
 * <p>不再添加额外 {@code @ComponentScan} — 会与 {@code @SpringBootApplication} 冲突（只生效一个）。
 */
@Slf4j
@SpringBootApplication(scanBasePackages = "fun.commons.iam4j")
public class Iam4jIdentityApplication {

    public static void main(String[] args) {
        SpringApplication.run(Iam4jIdentityApplication.class, args);
    }
}
