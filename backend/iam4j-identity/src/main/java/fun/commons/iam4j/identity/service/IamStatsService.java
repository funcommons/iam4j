package fun.commons.iam4j.identity.service;

import fun.commons.iam4j.identity.dto.ConsoleStatsDto;

/** 控制台 Dashboard 统计 — 只读聚合。 */
public interface IamStatsService {

    ConsoleStatsDto consoleStats();
}
