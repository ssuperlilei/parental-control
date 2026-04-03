import { Pool, ResultSetHeader, RowDataPacket } from 'mysql2/promise'
import { LocationRow } from '../types'
import { sqlDatetimeLowerBound, sqlDatetimeUpperClause } from '../utils/dateRangeSql'

type LocationRecord = LocationRow & RowDataPacket

export class LocationRepository {
  constructor(private readonly pool: Pool) {}

  async create(
    deviceId: number,
    latitude: number,
    longitude: number,
    accuracy: number,
    address: string | null,
    recordedAt: string,
  ): Promise<number> {
    const [result] = await this.pool.query<ResultSetHeader>(
      `INSERT INTO locations (device_id, latitude, longitude, accuracy, address, recorded_at)
       VALUES (?, ?, ?, ?, ?, ?)`,
      [deviceId, latitude, longitude, accuracy, address, recordedAt],
    )
    return result.insertId
  }

  async findLatest(deviceId: number): Promise<LocationRow | null> {
    const [rows] = await this.pool.query<LocationRecord[]>(
      `SELECT * FROM locations WHERE device_id = ? ORDER BY recorded_at DESC LIMIT 1`,
      [deviceId],
    )
    return rows[0] ?? null
  }

  async findHistory(
    deviceId: number,
    startDate?: string,
    endDate?: string,
    limit = 100,
    offset = 0,
  ): Promise<{ rows: LocationRow[]; total: number }> {
    const conditions = ['device_id = ?']
    const params: unknown[] = [deviceId]

    if (startDate) {
      conditions.push('recorded_at >= ?')
      params.push(sqlDatetimeLowerBound(startDate))
    }
    if (endDate) {
      const upper = sqlDatetimeUpperClause('recorded_at', endDate)
      conditions.push(upper.sql)
      params.push(upper.bound)
    }

    const where = `WHERE ${conditions.join(' AND ')}`

    const [[countRow]] = await this.pool.query<RowDataPacket[]>(
      `SELECT COUNT(*) AS total FROM locations ${where}`,
      params,
    )
    const total = (countRow as { total: number }).total

    const [rows] = await this.pool.query<LocationRecord[]>(
      `SELECT * FROM locations ${where} ORDER BY recorded_at DESC LIMIT ? OFFSET ?`,
      [...params, limit, offset],
    )

    return { rows, total }
  }
}
