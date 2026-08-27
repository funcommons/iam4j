/**
 * /dev 演示页域类型（灵感广场等 demo 自带数据形态）。
 * 与 iam4j 业务 API 无关，独立于 src/api/types.ts。
 */

export type WorkType = 'video' | 'image'
export type WorkStatus = 'processing' | 'success' | 'failed' | 'discarded'

export interface AuthorVO {
  id: string
  name: string
  avatar: string
  department?: string
}

// 作品基础信息（灵感广场返回类型）
export interface WorkInfoVO {
  id: string
  type: WorkType
  status: WorkStatus
  thumbnail: string
  url?: string
  prompt: string
  modelId?: string
  modelName: string
  tags: string[]
  cost?: number
  finishedAt?: string
  isShared: boolean
  shareTitle?: string
  shareId?: string
  author?: AuthorVO
  likes?: number
  favorites?: number
  comments?: number
  isLiked?: boolean
  isFavorite?: boolean
  createdAt: string
}

// 作品详情（继承 WorkInfoVO）
export interface WorkDetailVO extends WorkInfoVO {
  aspectRatio: string
  resolution: string
  duration?: number
  referenceMode?: 'frames' | 'subject'
  referenceImageUrls?: string[]
  remark?: string
  externalTaskId?: string
  checkTime?: string
  taskSubmittedAt?: string
  externalResult?: unknown
  checkCount?: number
  errorMessage?: string // 失败原因
  generationTime?: number // 生成耗时 (毫秒)
  updatedAt?: string
}
