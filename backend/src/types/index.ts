// ─── DB Row types (snake_case = DB column names) ───────────────────────────

export interface UserRow {
  id: number
  email: string
  password_hash: string
  display_name: string
  avatar_url: string | null
  is_active: number
  created_at: Date
  updated_at: Date
}

export interface DeviceRow {
  id: number
  user_id: number
  device_name: string
  device_model: string
  android_version: string
  device_token: string
  is_online: number
  last_seen_at: Date | null
  created_at: Date
}

export interface AppEventRow {
  id: number
  device_id: number
  package_name: string
  app_name: string
  event_type: 'foreground' | 'background'
  duration_seconds: number
  occurred_at: Date
  created_at: Date
}

export interface ScreenshotRow {
  id: number
  device_id: number
  file_key: string
  file_url: string
  trigger: 'scheduled' | 'manual' | 'keyword'
  taken_at: Date
  created_at: Date
}

export interface LocationRow {
  id: number
  device_id: number
  latitude: number
  longitude: number
  accuracy: number
  address: string | null
  recorded_at: Date
  created_at: Date
}

export interface BrowseHistoryRow {
  id: number
  device_id: number
  url: string
  title: string
  package_name: string
  visited_at: Date
  created_at: Date
}

export interface BlockRuleRow {
  id: number
  device_id: number
  rule_type: 'app' | 'keyword' | 'domain' | 'time'
  target: string
  schedule_start: string | null
  schedule_end: string | null
  is_active: number
  created_at: Date
  updated_at: Date
}

// ─── JWT ────────────────────────────────────────────────────────────────────

export interface JwtPayload {
  userId: number
  email: string
  iat?: number
  exp?: number
}

// ─── App-stats aggregate ────────────────────────────────────────────────────

export interface AppStatRow {
  package_name: string
  app_name: string
  total_seconds: number
}
