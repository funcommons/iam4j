package fun.commons.iam4j.identity.autoconfigure;

import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.OptimisticLockerInnerInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import com.fasterxml.jackson.databind.module.SimpleModule;
import fun.commons.framework4j.sensitive.serializer.SensitiveJsonSerializer;
import fun.commons.iam4j.identity.client.IamAccountClient;
import fun.commons.iam4j.identity.client.IamMembershipClient;
import fun.commons.iam4j.identity.client.IamPlatformClient;
import fun.commons.iam4j.identity.client.IamRealNameClient;
import fun.commons.iam4j.identity.client.IamUserClient;
import fun.commons.iam4j.identity.client.impl.LocalIamAccountClient;
import fun.commons.iam4j.identity.client.impl.LocalIamMembershipClient;
import fun.commons.iam4j.identity.client.impl.LocalIamPlatformClient;
import fun.commons.iam4j.identity.client.impl.LocalIamRealNameClient;
import fun.commons.iam4j.identity.client.impl.LocalIamUserClient;
import fun.commons.iam4j.identity.client.impl.RemoteIamAccountClient;
import fun.commons.iam4j.identity.client.impl.RemoteIamMembershipClient;
import fun.commons.iam4j.identity.client.impl.RemoteIamPlatformClient;
import fun.commons.iam4j.identity.client.impl.RemoteIamRealNameClient;
import fun.commons.iam4j.identity.client.impl.RemoteIamUserClient;
import fun.commons.iam4j.identity.kms.KmsClient;
import fun.commons.iam4j.identity.kms.LocalKmsClient;
import fun.commons.iam4j.identity.properties.IamIdentityProperties;
import fun.commons.iam4j.identity.service.IamAccountService;
import fun.commons.iam4j.identity.service.IamMembershipService;
import fun.commons.iam4j.identity.service.IamPlatformService;
import fun.commons.iam4j.identity.service.IamRealNameService;
import fun.commons.iam4j.identity.service.IamUserService;
import fun.commons.iam4j.identity.transport.HttpTransport;
import fun.commons.iam4j.identity.transport.impl.RestTemplateHttpTransport;
import lombok.extern.slf4j.Slf4j;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.util.Assert;
import org.springframework.web.client.RestTemplate;

@Slf4j
@org.springframework.context.annotation.Configuration
@org.springframework.boot.context.properties.EnableConfigurationProperties(IamIdentityProperties.class)
@MapperScan("fun.commons.iam4j.identity.mapper")
@ComponentScan(basePackages = "fun.commons.iam4j.identity")
public class IamIdentityAutoConfiguration {

    private final IamIdentityProperties properties;

    public IamIdentityAutoConfiguration(IamIdentityProperties properties) {
        this.properties = properties;
        log.info("[iam4j-identity] mode={} enableApi={}", properties.getMode(), properties.isEnableApi());
    }

    @Bean
    @ConditionalOnMissingBean(name = "identityRestTemplate")
    public RestTemplate identityRestTemplate() {
        return RestTemplateHttpTransport.buildRestTemplate(
                properties.getConnectTimeoutMs(),
                properties.getReadTimeoutMs()
        );
    }

    @Bean(name = "identityHttpTransport")
    @ConditionalOnMissingBean(name = "identityHttpTransport")
    public HttpTransport identityHttpTransport(RestTemplate identityRestTemplate) {
        return new RestTemplateHttpTransport(identityRestTemplate);
    }

    /**
     * 注入 framework4j {@code SensitiveJsonSerializer} 到 Jackson — 让 {@code @Sensitive} 注解在
     * controller response 序列化时自动脱敏。framework4j v1.1.1 自带的 {@code SensitiveAutoConfiguration}
     * 只处理 TypeHandler，未自动注册 Jackson module；这里补齐。
     */
    @Bean
    public org.springframework.boot.autoconfigure.jackson.Jackson2ObjectMapperBuilderCustomizer identitySensitiveJacksonCustomizer() {
        return builder -> {
            SimpleModule module = new SimpleModule("IdentitySensitiveModule");
            module.addSerializer(String.class, new SensitiveJsonSerializer());
            builder.modulesToInstall(module);
        };
    }

    /**
     * KMS 客户端 — 默认 {@link LocalKmsClient}，首次启动生成 AES-256 随机密钥写到 {@code ~/.iam4j/kms.key}。
     * 生产请将本 bean 替换为 {@code @Primary AwsKmsClient} / {@code VaultKmsClient} 等实现。
     */
    @Bean
    @ConditionalOnMissingBean(KmsClient.class)
    public KmsClient kmsClient() {
        LocalKmsClient client = new LocalKmsClient();
        log.info("[iam4j-identity] KMS client active: {}", client.keyAlias());
        return client;
    }

    @Bean
    @ConditionalOnMissingBean
    public MybatisPlusInterceptor mybatisPlusInterceptor() {
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();
        PaginationInnerInterceptor pagination = new PaginationInnerInterceptor(DbType.POSTGRE_SQL);
        pagination.setOverflow(true);
        interceptor.addInnerInterceptor(pagination);
        interceptor.addInnerInterceptor(new OptimisticLockerInnerInterceptor());
        return interceptor;
    }

    /**
     * 显式激活 framework4j AccessTokenWebMvcConfig — 该类在 framework4j-accesstoken v1.1.1 未被
     * spring-autoconfigure.imports 列出（已知 framework4j bug），所以我们自己 @Bean 化，
     * 让 TokenInterceptor 注册到 {@code path-patterns: [/v1/**]}。
     * <p>framework4j 修好 import 后把这个 bean 删除即可。
     */
    /**
     * 显式激活 framework4j AccessTokenWebMvcConfig — 该类在 framework4j-accesstoken v1.1.1
     * 未被 spring-autoconfigure.imports 列出（framework4j bug），所以我们自己 @Bean 化，
     * 让 TokenInterceptor 注册到 {@code path-patterns: [/v1/**]}。
     * <p>framework4j 修好 import 后可删除此 bean。
     */
    @Bean(name = "identityAccessTokenWebMvcConfig")
    @org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication(
            type = org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication.Type.SERVLET)
    @org.springframework.boot.autoconfigure.condition.ConditionalOnBean(
            type = "fun.commons.framework4j.accesstoken.interceptor.TokenInterceptor")
    @org.springframework.boot.autoconfigure.condition.ConditionalOnProperty(
            prefix = "framework4j.access-token", name = "enabled", havingValue = "true")
    public org.springframework.web.servlet.config.annotation.WebMvcConfigurer identityAccessTokenWebMvcConfig(
            fun.commons.framework4j.accesstoken.interceptor.TokenInterceptor tokenInterceptor,
            fun.commons.framework4j.accesstoken.config.AccessTokenProperties properties) {
        return new org.springframework.web.servlet.config.annotation.WebMvcConfigurer() {
            @Override
            public void addInterceptors(org.springframework.web.servlet.config.annotation.InterceptorRegistry registry) {
                // path-patterns 为空（如 @TestPropertySource 显式覆盖关闭鉴权），跳过拦截器注册
                java.util.List<String> paths = properties.getPathPatterns();
                if (paths == null || paths.isEmpty()) {
                    log.info("[iam4j-identity] TokenInterceptor SKIPPED — framework4j.access-token.path-patterns empty (test disabled token)");
                    return;
                }
                var reg = registry.addInterceptor(tokenInterceptor).addPathPatterns(paths);
                if (!org.springframework.util.CollectionUtils.isEmpty(properties.getExcludePathPatterns())) {
                    reg.excludePathPatterns(properties.getExcludePathPatterns());
                }
                log.info("[iam4j-identity] TokenInterceptor registered for pathPatterns={}", paths);
            }
        };
    }

    @Bean
    @ConditionalOnProperty(name = "iam4j.identity.mode", havingValue = "local", matchIfMissing = true)
    public IamUserClient localIamUserClient(IamUserService userService) {
        Assert.notNull(userService,
                "[iam4j-identity] mode=local requires IamUserService bean");
        return new LocalIamUserClient(userService);
    }

    @Bean
    @ConditionalOnProperty(name = "iam4j.identity.mode", havingValue = "remote")
    public IamUserClient remoteIamUserClient(HttpTransport identityHttpTransport) {
        String url = properties.getRemoteUrl();
        Assert.hasText(url, "[iam4j-identity] mode=remote requires iam4j.identity.remote-url");
        return new RemoteIamUserClient(url, identityHttpTransport);
    }

    @Bean
    @ConditionalOnProperty(name = "iam4j.identity.mode", havingValue = "local", matchIfMissing = true)
    public IamPlatformClient localIamPlatformClient(IamPlatformService platformService) {
        Assert.notNull(platformService,
                "[iam4j-identity] mode=local requires IamPlatformService bean");
        return new LocalIamPlatformClient(platformService);
    }

    @Bean
    @ConditionalOnProperty(name = "iam4j.identity.mode", havingValue = "remote")
    public IamPlatformClient remoteIamPlatformClient(HttpTransport identityHttpTransport) {
        String url = properties.getRemoteUrl();
        Assert.hasText(url, "[iam4j-identity] mode=remote requires iam4j.identity.remote-url");
        return new RemoteIamPlatformClient(url, identityHttpTransport);
    }

    @Bean
    @ConditionalOnProperty(name = "iam4j.identity.mode", havingValue = "local", matchIfMissing = true)
    public IamAccountClient localIamAccountClient(IamAccountService accountService) {
        Assert.notNull(accountService,
                "[iam4j-identity] mode=local requires IamAccountService bean");
        return new LocalIamAccountClient(accountService);
    }

    @Bean
    @ConditionalOnProperty(name = "iam4j.identity.mode", havingValue = "remote")
    public IamAccountClient remoteIamAccountClient(HttpTransport identityHttpTransport) {
        String url = properties.getRemoteUrl();
        Assert.hasText(url, "[iam4j-identity] mode=remote requires iam4j.identity.remote-url");
        return new RemoteIamAccountClient(url, identityHttpTransport);
    }

    @Bean
    @ConditionalOnProperty(name = "iam4j.identity.mode", havingValue = "local", matchIfMissing = true)
    public IamRealNameClient localIamRealNameClient(IamRealNameService realNameService) {
        Assert.notNull(realNameService, "[iam4j-identity] mode=local requires IamRealNameService bean");
        return new LocalIamRealNameClient(realNameService);
    }

    @Bean
    @ConditionalOnProperty(name = "iam4j.identity.mode", havingValue = "remote")
    public IamRealNameClient remoteIamRealNameClient(HttpTransport identityHttpTransport) {
        String url = properties.getRemoteUrl();
        Assert.hasText(url, "[iam4j-identity] mode=remote requires iam4j.identity.remote-url");
        return new RemoteIamRealNameClient(url, identityHttpTransport);
    }

    @Bean
    @ConditionalOnProperty(name = "iam4j.identity.mode", havingValue = "local", matchIfMissing = true)
    public IamMembershipClient localIamMembershipClient(IamMembershipService membershipService) {
        Assert.notNull(membershipService, "[iam4j-identity] mode=local requires IamMembershipService bean");
        return new LocalIamMembershipClient(membershipService);
    }

    @Bean
    @ConditionalOnProperty(name = "iam4j.identity.mode", havingValue = "remote")
    public IamMembershipClient remoteIamMembershipClient(HttpTransport identityHttpTransport) {
        String url = properties.getRemoteUrl();
        Assert.hasText(url, "[iam4j-identity] mode=remote requires iam4j.identity.remote-url");
        return new RemoteIamMembershipClient(url, identityHttpTransport);
    }
}