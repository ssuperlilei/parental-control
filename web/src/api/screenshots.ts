import request from './request'
import type { PaginatedResponse, Screenshot } from '@/types'

export interface ScreenshotQuery {
  deviceId: number
  startDate?: string
  endDate?: string
  limit?: number
  offset?: number
}

export function getScreenshots(params: ScreenshotQuery): Promise<PaginatedResponse<Screenshot>> {
  return request.get('/screenshots', { params })
}
