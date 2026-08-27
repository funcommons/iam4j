import { describe, expect, it } from 'vitest'
import { parseImportLines, toImportPayload } from '@/utils/import-parser'

describe('parseImportLines — 批量导入解析', () => {
  it('常规行解析并保留原始行号（空行不计入但计入行号）', () => {
    const rows = parseImportLines('13800000001,11\n\n13900000002,12,备注X')
    expect(rows).toHaveLength(2)
    expect(rows[0]).toMatchObject({ line: 1, phone: '13800000001', roleId: '11', valid: true })
    expect(rows[1]).toMatchObject({ line: 3, phone: '13900000002', roleId: '12', remark: '备注X', valid: true })
  })

  it('CRLF / 首尾空白容错', () => {
    const rows = parseImportLines(' 13800000001 , 11 , a,b \r\n\r\n')
    expect(rows).toHaveLength(1)
    expect(rows[0]).toMatchObject({ phone: '13800000001', roleId: '11', remark: 'a,b', valid: true })
  })

  it('非法手机号 / 缺 role_id 标记原因且整体 valid=false', () => {
    const rows = parseImportLines('12345,11\n13800000001\n')
    expect(rows[0]).toMatchObject({ line: 1, valid: false, error: 'phone' })
    expect(rows[1]).toMatchObject({ line: 2, valid: false, error: 'role' })
  })

  it('全空输入 → 空数组', () => {
    expect(parseImportLines('')).toEqual([])
    expect(parseImportLines('\n \r\n')).toEqual([])
  })

  it('toImportPayload 只保留合法行并映射 snake_case', () => {
    const payload = toImportPayload(parseImportLines('13800000001,11\nbad,22\n13900000002,12,备注'))
    expect(payload).toEqual([
      { phone: '13800000001', role_id: '11' },
      { phone: '13900000002', role_id: '12', remark: '备注' },
    ])
  })
})
