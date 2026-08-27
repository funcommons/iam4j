/**
 * 批量导入行解析（members 批量导入等 `a,b[,c]` 行式文本）。
 *
 * 每行格式: phone,role_id[,remark]；空行静默跳过，其余行逐行给出校验结果，
 * 供导入对话框预览表标红非法行（P2-2：文件上传与粘贴共用同一解析）。
 */

export interface ImportRow {
  /** 原始行号（1 起，含空行计数） */
  line: number
  phone: string
  roleId: string
  remark?: string
  valid: boolean
  /** invalid 时的人类可读原因 key（配合 i18n） */
  error?: 'phone' | 'role'
  /** 角色来源：行内显式 ID / 别名解析 / 默认角色兜底 */
  roleSource?: 'explicit' | 'alias' | 'default'
}

/** 与后端创建用户校验一致的大陆手机号规则 */
const PHONE_RE = /^1[3-9]\d{9}$/

export interface ParseOptions {
  /** 角色别名表：display_name / name / role_id → role_id（人性化：行内可写角色名） */
  roleAlias?: Record<string, string>
  /** 行内未指定角色时的默认角色 id（配合「默认角色」下拉） */
  defaultRoleId?: string
}

export function parseImportLines(text: string, opts?: ParseOptions): ImportRow[] {
  const alias = opts?.roleAlias ?? {}
  const fallback = opts?.defaultRoleId?.trim() ?? ''
  const out: ImportRow[] = []
  text.split(/\r?\n/).forEach((raw, idx) => {
    const trimmed = raw.trim()
    if (!trimmed) return
    const [phone = '', roleRaw = '', ...rest] = trimmed.split(',').map((x) => x.trim())
    const remark = rest.join(',') || undefined
    let error: ImportRow['error']
    let roleId = ''
    let roleSource: ImportRow['roleSource']
    if (!PHONE_RE.test(phone)) {
      error = 'phone'
    } else if (!roleRaw) {
      if (fallback) {
        roleId = fallback
        roleSource = 'default'
      } else {
        error = 'role'
      }
    } else if (/^\d+$/.test(roleRaw)) {
      roleId = roleRaw
      roleSource = 'explicit'
    } else if (alias[roleRaw]) {
      roleId = alias[roleRaw]
      roleSource = 'alias'
    } else {
      error = 'role'
    }
    out.push({ line: idx + 1, phone, roleId, remark, valid: !error, error, roleSource })
  })
  return out
}

/** 仅合法行的负载形态（对齐 BatchImportItem: { phone, role_id, remark? }） */
export function toImportPayload(rows: ImportRow[]): { phone: string; role_id: string; remark?: string }[] {
  return rows.filter((r) => r.valid && r.roleId).map((r) => ({
    phone: r.phone,
    role_id: r.roleId,
    ...(r.remark !== undefined ? { remark: r.remark } : {}),
  }))
}
