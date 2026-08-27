/// <reference types="node" />
import { describe, it, expect } from 'vitest'
import { readFileSync, readdirSync, statSync } from 'node:fs'
import { join, dirname } from 'node:path'
import { fileURLToPath } from 'node:url'
import zh from '../zh-CN'
import en from '../en-US'

/**
 * locale 完整性守护 — 扫描 iam 控制台视图/路由/登录页引用的静态 i18n key,
 * 断言 zh-CN 与 en-US 双语字典均存在。
 * 模板字面量 key（动态拼接）用白名单展开。
 */

function flatten(obj: Record<string, unknown>, prefix = ''): Set<string> {
  const out = new Set<string>()
  for (const [k, v] of Object.entries(obj)) {
    const key = prefix ? `${prefix}.${k}` : k
    if (v && typeof v === 'object') {
      for (const sub of flatten(v as Record<string, unknown>, key)) out.add(sub)
    } else {
      out.add(key)
    }
  }
  return out
}

function collectVueFiles(dir: string): string[] {
  const out: string[] = []
  for (const name of readdirSync(dir)) {
    const full = join(dir, name)
    if (statSync(full).isDirectory()) {
      out.push(...collectVueFiles(full))
    } else if (name.endsWith('.vue') || name.endsWith('.ts')) {
      out.push(full)
    }
  }
  return out
}

const root = join(dirname(fileURLToPath(import.meta.url)), '../../../')
const scanDirs = [
  join(root, 'src/views/iam'),
  join(root, 'src/views/auth'),
  join(root, 'src/router'),
  join(root, 'src/layout'),
]

const SCOPES = ['iam', 'auth', 'router', 'common', 'api', 'app']

const extracted: Set<string> = new Set()
for (const dir of scanDirs) {
  for (const file of collectVueFiles(dir)) {
    const src = readFileSync(file, 'utf8')
    // 静态 key: t('xxx') / t("xxx") / i18n.global.t('xxx')
    for (const m of src.matchAll(/\bt\(\s*'([a-z0-9_.-]+)'/g)) {
      if (m[1]) extracted.add(m[1])
    }
    for (const m of src.matchAll(/\bt\(\s*"([a-z0-9_.-]+)"/g)) {
      if (m[1]) extracted.add(m[1])
    }
  }
}

// 模板字面量 key 的已知展开（视图内动态拼接）
for (const st of ['ACTIVE', 'PENDING', 'SUSPENDED', 'REMOVED', 'REJECTED']) {
  extracted.add(`iam.members-st.${st}`)
}
for (const role of ['SUPER_ADMIN', 'PLATFORM_ADMIN', 'ACCOUNT_ADMIN']) {
  extracted.add(`auth.role.${role}`)
}

const scoped = [...extracted].filter((k) => SCOPES.includes(k.split('.')[0] ?? ''))

describe('locale 完整性 — iam4j 控制台引用的 key 双语齐备', () => {
  it('扫描到了 key（防扫描路径失效导致空跑）', () => {
    expect(scoped.length).toBeGreaterThan(80)
  })

  const zhKeys = flatten(zh as Record<string, unknown>)
  const enKeys = flatten(en as Record<string, unknown>)

  it('zh-CN 无缺失', () => {
    const missing = scoped.filter((k) => !zhKeys.has(k))
    expect(missing).toEqual([])
  })

  it('en-US 无缺失', () => {
    const missing = scoped.filter((k) => !enKeys.has(k))
    expect(missing).toEqual([])
  })

  it('zh / en key 集合一致（防一侧漏加）', () => {
    const onlyZh = [...zhKeys].filter((k) => !enKeys.has(k))
    const onlyEn = [...enKeys].filter((k) => !zhKeys.has(k))
    expect({ onlyZh, onlyEn }).toEqual({ onlyZh: [], onlyEn: [] })
  })
})
