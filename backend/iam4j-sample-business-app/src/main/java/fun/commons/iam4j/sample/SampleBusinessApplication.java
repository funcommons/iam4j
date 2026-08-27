package fun.commons.iam4j.sample;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 业务方接入 iam4j 的样例应用。
 *
 * <p>三种模式示范（在本 application.yml 中都已激活）：
 * <ol>
 *   <li><b>mode=local + enable-api=false</b>：业务方 {@code @Autowired IamUserClient} 直调 Java 方法，
 *       无 HTTP 开销；本模块由 {@link fun.commons.iam4j.sample.service.SampleOrderService} 演示。</li>
 *   <li><b>业务方自提供 IamUserService</b>：{@link fun.commons.iam4j.sample.config.MyIamUserServiceImpl} 加
 *       {@code @Primary}，覆盖 iam4j-app 默认；体现业务方自定义实现替代 framework 默认。</li>
 *   <li><b>mode=remote / enable-api=true</b>：通过 application.yml 切换即生效，无需改代码。</li>
 * </ol>
 */
@SpringBootApplication(scanBasePackages = "fun.commons.iam4j")
public class SampleBusinessApplication {

    public static void main(String[] args) {
        SpringApplication.run(SampleBusinessApplication.class, args);
    }
}
