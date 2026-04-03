export interface ApiResponse<T = unknown> {
  code: number
  message?: string
  data: T
}

export interface PaginatedResponse<T> {
  code: number
  data: T[]
  meta: {
    total: number
    limit: number
    offset: number
  }
}

export interface UserInfo {
  id: number
  email: string
  displayName: string
}

export interface Device {
  id: number
  userId: number
  deviceName: string
  deviceModel: string
  androidVersion: string
  deviceToken: string
  isOnline: boolean
  lastSeenAt: string | null
  createdAt: string
}

export interface AppEvent {
  id: number
  deviceId: number
  packageName: string
  appName: string
  eventType: 'foreground' | 'background'
  durationSeconds: number
  occurredAt: string
}

export interface Screenshot {
  id: number
  deviceId: number
  fileKey: string
  fileUrl: string
  trigger: 'scheduled' | 'manual' | 'keyword'
  takenAt: string
}

export interface Location {
  id: number
  deviceId: number
  latitude: number
  longitude: number
  accuracy: number
  address: string | null
  recordedAt: string
}

export interface BlockRule {
  id: number
  deviceId: number
  ruleType: 'app' | 'keyword' | 'domain' | 'time'
  target: string
  scheduleStart: string | null
  scheduleEnd: string | null
  isActive: boolean
  createdAt: string
}

export interface AppUsageSummary {
  packageName: string
  appName: string
  totalSeconds: number
}

export interface BrowseHistoryEntry {
  id: number
  deviceId: number
  url: string
  title: string
  packageName: string
  visitedAt: string
}

export interface DeviceDetail extends Device {
  todayUsageSeconds: number
}

export interface HourlyUsage {
  hour: number
  minutes: number
}

export interface WsMessage {
  type: string
  deviceId?: number
  [key: string]: unknown
}

export interface RealtimeEvent {
  id: string
  wsType: string
  deviceId: number
  summary: string
  time: string
  icon: string
}
