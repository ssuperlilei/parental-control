import request from './request'
import type { ApiResponse, BlockRule } from '@/types'

export interface CreateRulePayload {
  deviceId: number
  ruleType: 'app' | 'keyword' | 'domain' | 'time'
  target: string
  scheduleStart?: string
  scheduleEnd?: string
}

export function createRule(payload: CreateRulePayload): Promise<ApiResponse<BlockRule>> {
  return request.post('/rules', payload)
}

export function getRules(deviceId: number): Promise<ApiResponse<BlockRule[]>> {
  return request.get(`/rules/${deviceId}`)
}

export function toggleRule(id: number, isActive: boolean): Promise<ApiResponse<null>> {
  return request.patch(`/rules/${id}/toggle`, { isActive })
}

export function deleteRule(id: number): Promise<ApiResponse<null>> {
  return request.delete(`/rules/${id}`)
}
