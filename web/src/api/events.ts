import request from './request'
import type { ApiResponse, AppUsageSummary, AppEvent, PaginatedResponse } from '@/types'

export function getAppStats(
  deviceId: number,
  date: string,
): Promise<ApiResponse<AppUsageSummary[]>> {
  return request.get('/events/app-stats', { params: { deviceId, date } })
}

export function getEvents(params: {
  deviceId: number
  startDate?: string
  endDate?: string
  limit?: number
  offset?: number
}): Promise<PaginatedResponse<AppEvent>> {
  return request.get('/events', { params })
}
