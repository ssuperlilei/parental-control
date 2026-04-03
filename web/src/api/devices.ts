import request from './request'
import type { ApiResponse, Device, DeviceDetail } from '@/types'

export function getDevices(): Promise<ApiResponse<Device[]>> {
  return request.get('/devices')
}

export function getDevice(id: number): Promise<ApiResponse<Device>> {
  return request.get(`/devices/${id}`)
}

export function createDevice(payload: Omit<Device, 'id' | 'userId' | 'isOnline' | 'lastSeenAt' | 'createdAt'>): Promise<ApiResponse<Device>> {
  return request.post('/devices', payload)
}

export function updateDevice(id: number, payload: Partial<Device>): Promise<ApiResponse<Device>> {
  return request.patch(`/devices/${id}`, payload)
}

export function deleteDevice(id: number): Promise<ApiResponse<null>> {
  return request.delete(`/devices/${id}`)
}

export function lockDevice(id: number): Promise<ApiResponse<{ delivered: boolean }>> {
  return request.post(`/devices/${id}/lock`)
}

export function getDeviceDetail(id: number): Promise<ApiResponse<DeviceDetail>> {
  return request.get(`/devices/${id}`)
}
