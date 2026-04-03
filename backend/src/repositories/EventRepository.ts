import { Pool, ResultSetHeader, RowDataPacket } from 'mysql2/promise'
import { AppEventRow, AppStatRow } from '../types'
import { sqlDatetimeLowerBound, sqlDatetimeUpperClause } from '../utils/dateRangeSql'

type EventRecord = AppEventRow & RowDataPacket
type StatRecord = AppStatRow & RowDataPacket

export interface EventFilter {
  deviceId?: number
  packageName?: string
  startDate?: string
  endDate?: string
  limit: number
  offset: number
}

export interface BulkEventInput {
  deviceId: number
  packageName: string
  appName: string
  eventType: 'foreground' | 'background'
  durationSeconds: number
  occurredAt: string
}

export class EventRepository {
  constructor(private readonly pool: Pool) {}

  async bulkInsert(events: BulkEventInput[]): Promise<number> {
    if (events.length === 0) return 0
    const values = events.map((e) => [
      e.deviceId,
      e.packageName,
      e.appName,
      e.eventType,
      e.durationSeconds,
      e.occurredAt,
    ])
    const [result] = await this.pool.query<ResultSetHeader>(
      `INSERT INTO app_events (device_id, package_name, app_name, event_type, duration_seconds, occurred_at)
       VALUES ?`,
      [values],
    )
    return result.affectedRows
  }

  async findMany(filter: EventFilter): Promise<{ rows: AppEventRow[]; total: number }> {
    const conditions: string[] = []
    const params: unknown[] = []

    if (filter.deviceId !== undefined) {
      conditions.push('device_id = ?')
      params.push(filter.deviceId)
    }
    if (filter.packageName) {
      conditions.push('package_name = ?')
      params.push(filter.packageName)
    }
    if (filter.startDate) {
      conditions.push('occurred_at >= ?')
      params.push(sqlDatetimeLowerBound(filter.startDate))
    }
    if (filter.endDate) {
      const upper = sqlDatetimeUpperClause('occurred_at', filter.endDate)
      conditions.push(upper.sql)
      params.push(upper.bound)
    }

    const where = conditions.length > 0 ? `WHERE ${conditions.join(' AND ')}` : ''

    const [[countRow]] = await this.pool.query<RowDataPacket[]>(
      `SELECT COUNT(*) AS total FROM app_events ${where}`,
      params,
    )
    const total = (countRow as { total: number }).total

    const [rows] = await this.pool.query<EventRecord[]>(
      `SELECT * FROM app_events ${where} ORDER BY occurred_at DESC LIMIT ? OFFSET ?`,
      [...params, filter.limit, filter.offset],
    )

    return { rows, total }
  }

  async appStats(deviceId: number, date: string): Promise<AppStatRow[]> {
    const [rows] = await this.pool.query<StatRecord[]>(
      `SELECT package_name, app_name,
              SUM(duration_seconds) AS total_seconds
       FROM app_events
       WHERE device_id = ? AND DATE(occurred_at) = ?
       GROUP BY package_name, app_name
       ORDER BY total_seconds DESC`,
      [deviceId, date],
    )
    return rows
  }

  async todayTotalSeconds(deviceId: number): Promise<number> {
    const [[row]] = await this.pool.query<RowDataPacket[]>(
      `SELECT COALESCE(SUM(duration_seconds), 0) AS total
       FROM app_events
       WHERE device_id = ? AND DATE(occurred_at) = CURDATE()`,
      [deviceId],
    )
    return (row as { total: number }).total
  }
}
