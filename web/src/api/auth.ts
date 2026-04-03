import request from './request'
import type { ApiResponse, UserInfo } from '@/types'

export interface LoginPayload {
  email: string
  password: string
}

export interface LoginResult {
  accessToken: string
  refreshToken: string
  user: UserInfo
}

export function login(payload: LoginPayload): Promise<ApiResponse<LoginResult>> {
  return request.post('/auth/login', payload)
}

export function register(payload: { email: string; password: string; displayName: string }): Promise<ApiResponse<null>> {
  return request.post('/auth/register', payload)
}

export function getMe(): Promise<ApiResponse<UserInfo>> {
  return request.get('/auth/me')
}

export function logout(): Promise<ApiResponse<null>> {
  return request.post('/auth/logout')
}
