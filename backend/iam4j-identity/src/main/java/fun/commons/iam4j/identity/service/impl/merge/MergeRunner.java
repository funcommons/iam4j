package fun.commons.iam4j.identity.service.impl.merge;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 通用合并执行器 — 跑完一个策略后返回 moved 数 + skipped 列表。
 */
public final class MergeRunner<T> {

    public record Result(int moved, List<Map<String, Object>> skipped) {}

    public Result run(MergeStrategy<T> strategy, long sourceId, long targetId, String conflictStrategy) {
        List<Map<String, Object>> skipped = new ArrayList<>();
        int moved = 0;
        for (T row : strategy.listSource(sourceId)) {
            if (strategy.hasConflict(targetId, row)) {
                if (!strategy.handleConflict(targetId, row, conflictStrategy, skipped)) {
                    continue; // SKIP
                }
            }
            strategy.migrate(targetId, row);
            moved++;
        }
        strategy.deleteSource(sourceId);
        return new Result(moved, skipped);
    }

    /** SKIP 模式 — 加 skipped 条目，返回 false 表示不迁移。 */
    public static boolean skipWith(List<Map<String, Object>> skipped, String type, Map<String, Object> descriptor, String reason) {
        Map<String, Object> entry = new java.util.HashMap<>();
        entry.put("type", type);
        entry.putAll(descriptor);
        entry.put("reason", reason);
        skipped.add(entry);
        return false;
    }
}