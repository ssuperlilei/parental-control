import { Pool, ResultSetHeader, RowDataPacket } from 'mysql2/promise'
import { BlockRuleRow } from '../types'

type RuleRecord = BlockRuleRow & RowDataPacket

export interface CreateRuleInput {
  deviceId: number
  ruleType: 'app' | 'keyword' | 'domain' | 'time'
  target: string
  scheduleStart?: string | null
  scheduleEnd?: string | null
}

export class RuleRepository {
  constructor(private readonly pool: Pool) {}

  async findByDevice(deviceId: number): Promise<BlockRuleRow[]> {
    const [rows] = await this.pool.query<RuleRecord[]>(
      `SELECT * FROM block_rules WHERE device_id = ? ORDER BY created_at DESC`,
      [deviceId],
    )
    return rows
  }

  async findById(id: number): Promise<BlockRuleRow | null> {
    const [rows] = await this.pool.query<RuleRecord[]>(
      'SELECT * FROM block_rules WHERE id = ? LIMIT 1',
      [id],
    )
    return rows[0] ?? null
  }

  async create(input: CreateRuleInput): Promise<number> {
    const [result] = await this.pool.query<ResultSetHeader>(
      `INSERT INTO block_rules (device_id, rule_type, target, schedule_start, schedule_end)
       VALUES (?, ?, ?, ?, ?)`,
      [
        input.deviceId,
        input.ruleType,
        input.target,
        input.scheduleStart ?? null,
        input.scheduleEnd ?? null,
      ],
    )
    return result.insertId
  }

  async delete(id: number): Promise<boolean> {
    const [result] = await this.pool.query<ResultSetHeader>(
      'DELETE FROM block_rules WHERE id = ?',
      [id],
    )
    return result.affectedRows > 0
  }

  async setActive(id: number, isActive: boolean): Promise<void> {
    await this.pool.query('UPDATE block_rules SET is_active = ? WHERE id = ?', [
      isActive ? 1 : 0,
      id,
    ])
  }
}
