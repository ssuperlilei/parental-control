import request from './request'
import type { BrowseHistoryEntry, PaginatedResponse } from '@/types'

export function getBrowseHistory(params: {
  deviceId: number
  startDate?: string
  endDate?: string
  limit?: number
  offset?: number
}): Promise<PaginatedResponse<BrowseHistoryEntry>> {
  return request.get('/browse-history', { params })
}
