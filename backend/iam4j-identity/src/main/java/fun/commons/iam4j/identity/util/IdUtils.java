package fun.commons.iam4j.identity.util;

import fun.commons.framework4j.id.generator.SnowflakeDistributor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * 雪花 ID 工具 — 委托 framework4j-id 的 SnowflakeDistributor。
 *
 * <p>所有 iami_* 表主键统一用 Long 雪花 ID（接口层序列化为 String）。
 */
@Component
public class IdUtils {

    private static SnowflakeDistributor distributor;

    @Autowired
    public void setDistributor(SnowflakeDistributor d) {
        IdUtils.distributor = d;
    }

    public static long nextId() {
        if (distributor == null) {
            throw new IllegalStateException("SnowflakeDistributor not initialized — IamIdentityAutoConfiguration must register");
        }
        return distributor.nextId();
    }
}