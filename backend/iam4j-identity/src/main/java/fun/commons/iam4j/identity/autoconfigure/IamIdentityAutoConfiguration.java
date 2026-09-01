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
import fun.commons.iam4j.identity.properties.IamAuthProperties;
import fun.commons.iam4j.identity.properties.IamIdentityProperties;
import fun.commons.iam4j.identity.properties.IamOutboxProperties;
import fun.commons.iam4j.identity.properties.IamRetentionProperties;
import fun.commons.iam4j.identity.service.IamAccountService;
import fun.commons.iam4j.identity.service.IamMembershipService;
import fun.commons.iam4j.identity.service.IamOperatorService;
import fun.commons.iam4j.identity.service.IamPlatformService;
import fun.commons.iam4j.identity.service.IamRealNameService;
import fun.commons.iam4j.identity.service.IamUserService;
import fun.commons.iam4j.identity.transport.HttpTransport;
import fun.commons.iam4j.identity.transport.impl.RestTemplateHttpTransport;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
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
@org.springframework.boot.context.properties.EnableConfigurationProperties(
        {IamIdentityProperties.class, IamAuthProperties.class, IamRetentionProperties.class,
        IamOutboxProperties.class})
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
        RestTemplate rt = RestTemplateHttpTransport.buildRestTemplate(
                properties.getConnectTimeoutMs(),
                properties.getReadTimeoutMs()
        );
        // R2 出站签名：mode=remote 且配置了接入密钥时，全部远端调用自动注入 S2S 签名四头
        if ("remote".equals(properties.getMode())
                && properties.getRemoteAccessKey() != null && !properties.getRemoteAccessKey().isBlank()
                && properties.getRemoteSecret() != null && !properties.getRemoteSecret().isBlank()) {
            rt.getInterceptors().add(new fun.commons.iam4j.identity.transport.impl.S2sSignatureInterceptor(
                    properties.getRemoteAccessKey(), properties.getRemoteSecret()));
            log.info("[iam4j-identity] S2S signature interceptor active (remote-access-key={})",
                    properties.getRemoteAccessKey());
        }
        return rt;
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

    // framework4j v1.1.1 时代 AccessTokenWebMvcConfig 未进 AutoConfiguration.imports（已知 bug），
    // 此处曾手工注册 TokenInterceptor 兜底。v1.4.x 框架已自行注册（且空 path-patterns 自动跳过），
    // 该 workaround 已删除 — 保留说明防止回退。

    /**
     * 操作员凭证播种 — 启动时按 iam4j.auth 配置 insert-or-refresh iami_operator
     * （配置侧不落明文，只存 SHA-256）。仅 enable-api=true（控制台开放）时需要。
     */
    @Bean
    @ConditionalOnProperty(name = "iam4j.identity.enable-api", havingValue = "true")
    public org.springframework.boot.ApplicationRunner operatorSeeder(IamOperatorService operatorService) {
        return args -> {
            operatorService.seedFromConfig();
            log.info("[iam4j-identity] console operator credentials ready");
        };
    }

    /**
     * Outbox 内置调度（可选）— iam4j.outbox.internal-scheduler=true 才注册；
     * 默认走外部 crontab 调 dispatch 端点。@EnableScheduling 仅在此 opt-in 生效。
     */
    @Bean
    @ConditionalOnProperty(name = "iam4j.outbox.internal-scheduler", havingValue = "true")
    public fun.commons.iam4j.identity.schedule.IamOutboxInternalScheduler iamOutboxInternalScheduler(
            ObjectProvider<fun.commons.iam4j.identity.service.IamOutboxService> outboxService,
            IamOutboxProperties outboxProperties) {
        return new fun.commons.iam4j.identity.schedule.IamOutboxInternalScheduler(
                outboxService.getIfAvailable(), outboxProperties);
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