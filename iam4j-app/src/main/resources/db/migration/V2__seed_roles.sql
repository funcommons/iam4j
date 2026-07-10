-- ============================================================================
-- 六、初始化数据 (可选)
-- ============================================================================

-- 初始化系统角色（account_id=0 表示系统角色）
INSERT INTO iami_account_role (account_id, name, display_name, is_system, sort_order) VALUES
    (0, 'owner',         '所有者',  TRUE, 1),
    (0, 'legal_person',  '法人',    TRUE, 2),
    (0, 'member',        '成员',    TRUE, 3),
    (0, 'sales',         '销售',    TRUE, 4),
    (0, 'finance',       '财务',    TRUE, 5),
    (0, 'hr',            '人事',    TRUE, 6),
    (0, 'support',       '客服',    TRUE, 7);
