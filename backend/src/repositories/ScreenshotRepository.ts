import { Pool, ResultSetHeader, RowDataPacket } from 'mysql2/promise'
import { ScreenshotRow } from '../types'
import { sqlDatetimeLowerBound, sqlDatetimeUpperClause } from '../utils/dateRangeSql'

type ScreenshotRecord = ScreenshotRow & RowDataPacket

export class ScreenshotRepository {
  constructor(private readonly pool: Pool) {}

  async create(
    deviceId: number,
    fileKey: string,
    fileUrl: string,
    trigger: 'scheduled' | 'manual' | 'keyword',
    takenAt: string,
  ): Promise<number> {
    const [result] = await this.pool.query<ResultSetHeader>(
      `INSERT INTO screenshots (device_id, file_key, file_url, \`trigger\`, taken_at)
       VALUES (?, ?, ?, ?, ?)`,
      [deviceId, fileKey, fileUrl, trigger, takenAt],
    )
    return result.insertId
  }

  async findMany(
    deviceId: number,
    startDate?: string,
    endDate?: string,
    limit = 20,
    offset = 0,
  ): Promise<{ rows: ScreenshotRow[]; total: number }> {
    const conditions = ['device_id = ?']
    const params: unknown[] = [deviceId]

    if (startDate) {
      conditions.push('taken_at >= ?')
      params.push(sqlDatetimeLowerBound(startDate))
    }
    if (endDate) {
      const upper = sqlDatetimeUpperClause('taken_at', endDate)
      conditions.push(upper.sql)
      params.push(upper.bound)
    }

    const where = `WHERE ${conditions.join(' AND ')}`

    const [[countRow]] = await this.pool.query<RowDataPacket[]>(
      `SELECT COUNT(*) AS total FROM screenshots ${where}`,
      params,
    )
    const total = (countRow as { total: number }).total

    const [rows] = await this.pool.query<ScreenshotRecord[]>(
      `SELECT * FROM screenshots ${where} ORDER BY taken_at DESC LIMIT ? OFFSET ?`,
      [...params, limit, offset],
    )

    return { rows, total }
  }

  async findById(id: number): Promise<ScreenshotRow | null> {
    const [rows] = await this.pool.query<ScreenshotRecord[]>(
      'SELECT * FROM screenshots WHERE id = ? LIMIT 1',
      [id],
    )
    return rows[0] ?? null
  }

  async delete(id: number): Promise<boolean> {
    const [result] = await this.pool.query<ResultSetHeader>(
      'DELETE FROM screenshots WHERE id = ?',
      [id],
    )
    return result.affectedRows > 0
  }
}
