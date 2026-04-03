import { Pool, ResultSetHeader, RowDataPacket } from 'mysql2/promise'
import { UserRow } from '../types'

type UserRecord = UserRow & RowDataPacket

export class UserRepository {
  constructor(private readonly pool: Pool) {}

  async findByEmail(email: string): Promise<UserRow | null> {
    const [rows] = await this.pool.query<UserRecord[]>(
      'SELECT * FROM users WHERE email = ? AND is_active = 1 LIMIT 1',
      [email],
    )
    return rows[0] ?? null
  }

  async findById(id: number): Promise<UserRow | null> {
    const [rows] = await this.pool.query<UserRecord[]>(
      'SELECT * FROM users WHERE id = ? AND is_active = 1 LIMIT 1',
      [id],
    )
    return rows[0] ?? null
  }

  async create(email: string, passwordHash: string, displayName: string): Promise<number> {
    const [result] = await this.pool.query<ResultSetHeader>(
      'INSERT INTO users (email, password_hash, display_name) VALUES (?, ?, ?)',
      [email, passwordHash, displayName],
    )
    return result.insertId
  }

  async emailExists(email: string): Promise<boolean> {
    const [rows] = await this.pool.query<RowDataPacket[]>(
      'SELECT 1 FROM users WHERE email = ? LIMIT 1',
      [email],
    )
    return rows.length > 0
  }
}
