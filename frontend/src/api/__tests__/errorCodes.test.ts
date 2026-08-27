import { describe, expect, it } from 'vitest'
import { ApiError, messageForCode } from '../errorCodes'

describe('ApiError', () => {
  it('isAuthError 识别 102xx 认证段', () => {
    expect(new ApiError(10200, 'x').isAuthError).toBe(true)
    expect(new ApiError(10299, 'x').isAuthError).toBe(true)
    expect(new ApiError(10300, 'x').isAuthError).toBe(false)
  })

  it('isForbidden 识别 103xx 权限段（v1.4.1 角色校验 10300）', () => {
    expect(new ApiError(10300, 'x').isForbidden).toBe(true)
    expect(new ApiError(10399, 'x').isForbidden).toBe(true)
    expect(new ApiError(10400, 'x').isForbidden).toBe(false)
  })

  it('携带 fieldErrors 与 traceId', () => {
    const e = new ApiError(10100, '参数错误', {
      fieldErrors: [{ field: 'phone', message: '格式不正确' }],
      traceId: 't-1',
      httpStatus: 200,
    })
    expect(e.fieldErrors).toHaveLength(1)
    expect(e.traceId).toBe('t-1')
    expect(e.httpStatus).toBe(200)
  })
})

describe('messageForCode', () => {
  it('已知错误码返回标准文案', () => {
    expect(messageForCode(10500)).toContain('频繁')
    expect(messageForCode(10401)).toContain('已存在')
  })

  it('未知错误码优先用后端 message 兜底', () => {
    expect(messageForCode(10999, '业务特殊错误')).toBe('业务特殊错误')
  })

  it('完全未知显示 code', () => {
    expect(messageForCode(10999)).toContain('10999')
  })
})
