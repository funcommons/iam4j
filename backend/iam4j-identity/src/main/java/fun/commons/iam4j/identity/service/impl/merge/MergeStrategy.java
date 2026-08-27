package fun.commons.iam4j.identity.service.impl.merge;

import java.util.List;
import java.util.Map;

/**
 * 用户合并策略 — 抽象 4 类数据（phone/email/bind/tag）的搬迁逻辑。
 *
 * <p>每个策略实现负责：
 * <ol>
 *   <li>列出 source 的所有数据行</li>
 *   <li>对每行：检测 target 是否冲突 → 决定 SKIP / OVERWRITE → insert 到 target</li>
 *   <li>软删 source 的所有行</li>
 * </ol>
 *
 * @param <T> 数据行 DO 类型
 */
public interface MergeStrategy<T> {

    /** 列出 source 用户的所有数据行。 */
    List<T> listSource(long sourceUserId);

    /**
     * 检测 target 是否已有冲突行。
     *
     * @return true 表示有冲突（默认 SKIP）；false 表示可迁移
     */
    boolean hasConflict(long targetUserId, T row);

    /**
     * 处理冲突 — SKIP 模式添加 skipped 条目并返回 false；OVERWRITE 模式删除 target 行后返回 true。
     *
     * @return true 表示继续迁移；false 表示跳过
     */
    boolean handleConflict(long targetUserId, T row, String strategy, List<Map<String, Object>> skipped);

    /** 迁移单行到 target — 实现 DO 字段重写（userId, id, isPrimary 等）+ insert。 */
    void migrate(long targetUserId, T row);

    /** 软删 source 用户的所有数据行。 */
    void deleteSource(long sourceUserId);

    /** skipped 条目的 type 标签（"PHONE" / "EMAIL" / ...）。 */
    String conflictType();

    /** 冲突条目里描述该行的字段（如 phone_hash / email）。 */
    Map<String, Object> conflictDescriptor(T row);
}