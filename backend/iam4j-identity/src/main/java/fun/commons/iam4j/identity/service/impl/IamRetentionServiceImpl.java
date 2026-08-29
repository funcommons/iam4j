package fun.commons.iam4j.identity.service.impl;

import fun.commons.iam4j.identity.dto.ErrorCode;
import fun.commons.iam4j.identity.entity.IamUserDO;
import fun.commons.iam4j.identity.exception.IamBizException;
import fun.commons.iam4j.identity.mapper.IamUserEmailMapper;
import fun.commons.iam4j.identity.mapper.IamUserMapper;
import fun.commons.iam4j.identity.mapper.IamUserPhoneMapper;
import fun.commons.iam4j.identity.mapper.IamUserThirdPartyBindMapper;
import fun.commons.iam4j.identity.properties.IamRetentionProperties;
import fun.commons.iam4j.identity.service.IamRetentionService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.List;

@Slf4j
@Service
public class IamRetentionServiceImpl implements IamRetentionService {

    private static final String ANONYMIZED_NICKNAME = "已注销用户";

    private final IamUserMapper userMapper;
    private final IamUserPhoneMapper phoneMapper;
    private final IamUserEmailMapper emailMapper;
    private final IamUserThirdPartyBindMapper bindMapper;
    private final IamRetentionProperties properties;

    public IamRetentionServiceImpl(IamUserMapper userMapper,
                                   IamUserPhoneMapper phoneMapper,
                                   IamUserEmailMapper emailMapper,
                                   IamUserThirdPartyBindMapper bindMapper,
                                   IamRetentionProperties properties) {
        this.userMapper = userMapper;
        this.phoneMapper = phoneMapper;
        this.emailMapper = emailMapper;
        this.bindMapper = bindMapper;
        this.properties = properties;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int anonymizeExpiredCancelledUsers() {
        if (!properties.isEnabled()) {
            // 显式开关：合规策略参数未经业务确认前拒绝执行
            throw new IamBizException(ErrorCode.STATE_CONFLICT, "retention");
        }
        OffsetDateTime cutoff = OffsetDateTime.now().minusDays(properties.getAnonymizeAfterDays());
        List<IamUserDO> candidates =
                userMapper.selectExpiredCancelled(cutoff, properties.getBatchSize());

        int processed = 0;
        for (IamUserDO user : candidates) {
            anonymize(user);
            processed++;
        }
        if (processed > 0) {
            log.info("[retention] anonymized {} expired cancelled users (cutoff={})", processed, cutoff);
        }
        return processed;
    }

    private void anonymize(IamUserDO user) {
        // 物理删除加密 PII 与外部身份关联（手机/邮箱/三方绑定）
        phoneMapper.delete(new LambdaQueryWrapper<fun.commons.iam4j.identity.entity.IamUserPhoneDO>()
                .eq(fun.commons.iam4j.identity.entity.IamUserPhoneDO::getUserId, user.getId()));
        emailMapper.delete(new LambdaQueryWrapper<fun.commons.iam4j.identity.entity.IamUserEmailDO>()
                .eq(fun.commons.iam4j.identity.entity.IamUserEmailDO::getUserId, user.getId()));
        bindMapper.delete(new LambdaQueryWrapper<fun.commons.iam4j.identity.entity.IamUserThirdPartyBindDO>()
                .eq(fun.commons.iam4j.identity.entity.IamUserThirdPartyBindDO::getUserId, user.getId()));

        // 用户行保留（审计/外键引用完整性），仅抹去可识别信息；updated_at 刷新 → 幂等
        IamUserDO patch = new IamUserDO();
        patch.setId(user.getId());
        patch.setNickname(ANONYMIZED_NICKNAME);
        patch.setAvatarUrl("");
        userMapper.updateById(patch);
    }
}
