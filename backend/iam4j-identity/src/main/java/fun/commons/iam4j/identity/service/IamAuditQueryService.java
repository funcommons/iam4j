package fun.commons.iam4j.identity.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import fun.commons.iam4j.identity.dto.AuditLogDto;
import fun.commons.iam4j.identity.dto.AuditLogQuery;

/** 统一审计查询 — 跨 ACCOUNT/REALNAME/MEMBERSHIP/PLATFORM/CONSOLE 五源只读。 */
public interface IamAuditQueryService {

    /** 分页查询（page 缺省 1，size 缺省 20） */
    IPage<AuditLogDto> search(AuditLogQuery query);
}
