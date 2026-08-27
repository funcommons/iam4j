package fun.commons.iam4j.identity.service;

import fun.commons.iam4j.identity.dto.PlatformCredentialDto;

import java.util.List;

/**
 * 平台接入凭证服务（P1-3）— 签发 / 轮换 / 吊销 / 列表。
 *
 * <p>安全语义：明文 secret 仅在签发与轮换响应中返回一次（存储侧只有 SHA-256）；
 * 一平台同时至多一张 ACTIVE（已存在时签发拒绝，需走轮换）；吊销幂等拒绝重复。
 * scopes / callback_domains 目前作为白名单数据源存储，运行时强校验随协议层
 * （Outbox/平台 token）接入后启用——当前由接入方按约定消费。
 */
public interface IamPlatformCredentialService {

    /** 签发（平台已有 ACTIVE 凭证时抛 STATE_CONFLICT，需走 rotate） */
    PlatformCredentialDto issue(Long platformId, PlatformCredentialDto.IssueRequest req, long operatorId);

    /** 轮换：新签一张 ACTIVE 并吊销旧凭证（rotated_from_id 链），返回新明文 secret */
    PlatformCredentialDto rotate(Long credentialId, long operatorId);

    /** 吊销（幂等拒绝：已吊销再吊销抛 STATE_CONFLICT） */
    PlatformCredentialDto revoke(Long credentialId, long operatorId);

    List<PlatformCredentialDto> listByPlatform(Long platformId);
}
