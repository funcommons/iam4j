import { describe, expect, it } from 'vitest'
import { formatOffsetDateTime, formatTimestamp } from '../date'

describe('formatTimestamp', () => {
  it('空值返回 -', () => {
    expect(formatTimestamp(null)).toBe('-')
    expect(formatTimestamp(undefined)).toBe('-')
    expect(formatTimestamp('')).toBe('-')
  })

  it('非法数值返回 -', () => {
    expect(formatTimestamp('abc')).toBe('-')
    expect(formatTimestamp(0)).toBe('-')
    expect(formatTimestamp(-5)).toBe('-')
  })

  it('毫秒数字符串也能解析', () => {
    expect(formatTimestamp('1718660400000')).toContain('2024')
  })

  it('合法时间戳返回本地时间字符串', () => {
    const s = formatTimestamp(1718660400000)
    expect(s).toMatch(/\d{4}/)
    expect(s).not.toBe('-')
  })
})

describe('formatOffsetDateTime', () => {
  it('空值返回 -', () => {
    expect(formatOffsetDateTime(null)).toBe('-')
    expect(formatOffsetDateTime(undefined)).toBe('-')
  })

  it('ISO 字符串转本地时间', () => {
    expect(formatOffsetDateTime('2024-06-18T00:00:00+08:00')).toMatch(/2024/)
  })

  it('无法解析的字符串原样返回', () => {
    expect(formatOffsetDateTime('not-a-date')).toBe('not-a-date')
  })
})
