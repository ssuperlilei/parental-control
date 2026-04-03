import request from './request'
import type { ApiResponse, Location, PaginatedResponse } from '@/types'

export function getLatestLocation(deviceId: number): Promise<ApiResponse<Location | null>> {
  return request.get(`/location/${deviceId}/latest`)
}

export function getLocationHistory(params: {
  deviceId: number
  startDate?: string
  endDate?: string
  limit?: number
  offset?: number
}): Promise<PaginatedResponse<Location>> {
  const { deviceId, ...rest } = params
  return request.get(`/location/${deviceId}/history`, { params: rest })
}
