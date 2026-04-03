import { Pool, ResultSetHeader, RowDataPacket } from 'mysql2/promise'
import { DeviceRow } from '../types'

type DeviceRecord = DeviceRow & RowDataPacket

export class DeviceRepository {
  constructor(private readonly pool: Pool) {}

  async findByUserId(userId: number): Promise<DeviceRow[]> {
    const [rows] = await this.pool.query<DeviceRecord[]>(
      'SELECT * FROM devices WHERE user_id = ? ORDER BY created_at DESC',
      [userId],
    )
    return rows
  }

  async findById(id: number): Promise<DeviceRow | null> {
    const [rows] = await this.pool.query<DeviceRecord[]>(
      'SELECT * FROM devices WHERE id = ? LIMIT 1',
      [id],
    )
    return rows[0] ?? null
  }

  async findByToken(token: string): Promise<DeviceRow | null> {
    const [rows] = await this.pool.query<DeviceRecord[]>(
      'SELECT * FROM devices WHERE device_token = ? LIMIT 1',
      [token],
    )
    return rows[0] ?? null
  }

  async tokenExists(token: string): Promise<boolean> {
    const [rows] = await this.pool.query<RowDataPacket[]>(
      'SELECT 1 FROM devices WHERE device_token = ? LIMIT 1',
      [token],
    )
    return rows.length > 0
  }

  async create(
    userId: number,
    deviceName: string,
    deviceModel: string,
    androidVersion: string,
    deviceToken: string,
  ): Promise<number> {
    const [result] = await this.pool.query<ResultSetHeader>(
      `INSERT INTO devices (user_id, device_name, device_model, android_version, device_token)
       VALUES (?, ?, ?, ?, ?)`,
      [userId, deviceName, deviceModel, androidVersion, deviceToken],
    )
    return result.insertId
  }

  async setOnlineStatus(id: number, isOnline: boolean): Promise<void> {
    await this.pool.query(
      'UPDATE devices SET is_online = ?, last_seen_at = NOW() WHERE id = ?',
      [isOnline ? 1 : 0, id],
    )
  }

  async delete(id: number, userId: number): Promise<boolean> {
    const [result] = await this.pool.query<ResultSetHeader>(
      'DELETE FROM devices WHERE id = ? AND user_id = ?',
      [id, userId],
    )
    return result.affectedRows > 0
  }

  async belongsToUser(deviceId: number, userId: number): Promise<boolean> {
    const [rows] = await this.pool.query<RowDataPacket[]>(
      'SELECT 1 FROM devices WHERE id = ? AND user_id = ? LIMIT 1',
      [deviceId, userId],
    )
    return rows.length > 0
  }
}
