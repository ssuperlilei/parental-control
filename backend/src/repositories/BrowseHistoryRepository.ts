import { Pool, ResultSetHeader, RowDataPacket } from 'mysql2/promise'
import { BrowseHistoryRow } from '../types'
import { sqlDatetimeLowerBound, sqlDatetimeUpperClause } from '../utils/dateRangeSql'

type BrowseRecord = BrowseHistoryRow & RowDataPacket

export interface BrowseHistoryInput {
  deviceId: number
  url: string
  title: string
  packageName: string
  visitedAt: string
}

export class BrowseHistoryRepository {
  constructor(private readonly pool: Pool) {}

  async bulkInsert(rows: BrowseHistoryInput[]): Promise<number> {
    if (rows.length === 0) return 0
    const values = rows.map((r) => [
      r.deviceId,
      r.url.slice(0, 2000),
      r.title.slice(0, 500),
      r.packageName.slice(0, 255),
      r.visitedAt,
    ])
    const [result] = await this.pool.query<ResultSetHeader>(
      `INSERT INTO browse_history (device_id, url, title, package_name, visited_at)
       VALUES ?`,
      [values],
    )
    return result.affectedRows
  }

  async findMany(
    deviceId: number,
    startDate?: string,
    endDate?: string,
    limit = 50,
    offset = 0,
  ): Promise<{ rows: BrowseHistoryRow[]; total: number }> {
    const conditions = ['device_id = ?']
    const params: unknown[] = [deviceId]

    if (startDate) {
      conditions.push('visited_at >= ?')
      params.push(sqlDatetimeLowerBound(startDate))
    }
    if (endDate) {
      const upper = sqlDatetimeUpperClause('visited_at', endDate)
      conditions.push(upper.sql)
      params.push(upper.bound)
    }

    const where = `WHERE ${conditions.join(' AND ')}`

    const [[countRow]] = await this.pool.query<RowDataPacket[]>(
      `SELECT COUNT(*) AS total FROM browse_history ${where}`,
      params,
    )
    const total = (countRow as { total: number }).total

    const [rows] = await this.pool.query<BrowseRecord[]>(
      `SELECT * FROM browse_history ${where} ORDER BY visited_at DESC LIMIT ? OFFSET ?`,
      [...params, limit, offset],
    )

    return { rows, total }
  }
}
