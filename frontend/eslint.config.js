import pluginVue from 'eslint-plugin-vue'
import js from '@eslint/js'
import tseslintParser from '@typescript-eslint/parser'

export default [
  js.configs.recommended,
  ...pluginVue.configs['flat/essential'],
  {
    files: ['**/*.ts'],
    languageOptions: {
      parser: tseslintParser,
    },
  },
  {
    files: ['**/*.vue'],
    languageOptions: {
      // vue-eslint-parser（插件自带）解析模板，script 内用 TS parser
      parserOptions: { parser: tseslintParser },
    },
  },
  {
    files: ['**/*.vue'],
    rules: {
      // 管理后台页面组件单词名（Users/Home/Login）是既有约定
      'vue/multi-word-component-names': 'off',
    },
  },
  {
    files: ['**/*.d.ts'],
    rules: {
      // 环境变量全局声明（declare const）按 TS 语义而非未使用变量
      'no-unused-vars': 'off',
    },
  },
  {
    ignores: ['dist/**', 'node_modules/**', 'auto-imports.d.ts', 'e2e/**', 'playwright-report/**', 'test-results/**'],
  },
]
