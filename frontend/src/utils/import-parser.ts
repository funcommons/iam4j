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
}

/** 与后端创建用户校验一致的大陆手机号规则 */
const PHONE_RE = /^1[3-9]\d{9}$/

export function parseImportLines(text: string): ImportRow[] {
  const out: ImportRow[] = []
  text.split(/\r?\n/).forEach((raw, idx) => {
    const trimmed = raw.trim()
    if (!trimmed) return
    const [phone = '', roleId = '', ...rest] = trimmed.split(',').map((x) => x.trim())
    const remark = rest.join(',') || undefined
    let error: ImportRow['error']
    if (!PHONE_RE.test(phone)) error = 'phone'
    else if (!roleId) error = 'role'
    out.push({ line: idx + 1, phone, roleId, remark, valid: !error, error })
  })
  return out
}

/** 仅合法行的负载形态（对齐 BatchImportItem: { phone, role_id, remark? }） */
export function toImportPayload(rows: ImportRow[]): { phone: string; role_id: string; remark?: string }[] {
  return rows.filter((r) => r.valid).map((r) => ({
    phone: r.phone,
    role_id: r.roleId,
    ...(r.remark !== undefined ? { remark: r.remark } : {}),
  }))
}
