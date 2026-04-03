import mysql from 'mysql2/promise'
import { createClient, RedisClientType } from 'redis'

let pool: mysql.Pool
let redisClient: RedisClientType

export function getPool(): mysql.Pool {
  if (!pool) {
    pool = mysql.createPool({
      host: process.env.DB_HOST || 'localhost',
      port: Number(process.env.DB_PORT) || 3306,
      user: process.env.DB_USER || 'root',
      password: process.env.DB_PASSWORD || '',
      database: process.env.DB_NAME || 'parental_control',
      waitForConnections: true,
      connectionLimit: 10,
      timezone: '+00:00',
      decimalNumbers: true,
    })
  }
  return pool
}

/**
 * Ensures core tables exist (idempotent). DDL order matches FK deps; keep in sync with schema.sql.
 */
export async function ensureCoreSchema(): Promise<void> {
  const pool = getPool()
  const statements: string[] = [
    `CREATE TABLE IF NOT EXISTS users (
      id            INT UNSIGNED    NOT NULL AUTO_INCREMENT,
      email         VARCHAR(255)    NOT NULL UNIQUE,
      password_hash VARCHAR(255)    NOT NULL,
      display_name  VARCHAR(100)    NOT NULL,
      avatar_url    VARCHAR(500)    NULL,
      is_active     TINYINT(1)      NOT NULL DEFAULT 1,
      created_at    DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
      updated_at    DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
      PRIMARY KEY (id),
      INDEX idx_email (email)
    ) ENGINE=InnoDB`,
    `CREATE TABLE IF NOT EXISTS devices (
      id              INT UNSIGNED  NOT NULL AUTO_INCREMENT,
      user_id         INT UNSIGNED  NOT NULL,
      device_name     VARCHAR(100)  NOT NULL,
      device_model    VARCHAR(100)  NOT NULL DEFAULT '',
      android_version VARCHAR(20)   NOT NULL DEFAULT '',
      device_token    VARCHAR(255)  NOT NULL UNIQUE COMMENT 'FCM / unique pairing token',
      is_online       TINYINT(1)    NOT NULL DEFAULT 0,
      last_seen_at    DATETIME      NULL,
      created_at      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
      PRIMARY KEY (id),
      INDEX idx_user_id (user_id),
      CONSTRAINT fk_devices_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
    ) ENGINE=InnoDB`,
    `CREATE TABLE IF NOT EXISTS app_events (
      id               BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
      device_id        INT UNSIGNED    NOT NULL,
      package_name     VARCHAR(255)    NOT NULL,
      app_name         VARCHAR(255)    NOT NULL DEFAULT '',
      event_type       ENUM('foreground','background') NOT NULL,
      duration_seconds INT UNSIGNED    NOT NULL DEFAULT 0,
      occurred_at      DATETIME        NOT NULL,
      created_at       DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
      PRIMARY KEY (id),
      INDEX idx_device_date (device_id, occurred_at),
      INDEX idx_package (package_name),
      CONSTRAINT fk_events_device FOREIGN KEY (device_id) REFERENCES devices (id) ON DELETE CASCADE
    ) ENGINE=InnoDB`,
    `CREATE TABLE IF NOT EXISTS screenshots (
      id         INT UNSIGNED  NOT NULL AUTO_INCREMENT,
      device_id  INT UNSIGNED  NOT NULL,
      file_key   VARCHAR(500)  NOT NULL COMMENT 'OSS object key or local filename',
      file_url   VARCHAR(1000) NOT NULL,
      \`trigger\`  ENUM('scheduled','manual','keyword') NOT NULL DEFAULT 'scheduled',
      taken_at   DATETIME      NOT NULL,
      created_at DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
      PRIMARY KEY (id),
      INDEX idx_device_time (device_id, taken_at),
      CONSTRAINT fk_screenshots_device FOREIGN KEY (device_id) REFERENCES devices (id) ON DELETE CASCADE
    ) ENGINE=InnoDB`,
    `CREATE TABLE IF NOT EXISTS locations (
      id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
      device_id   INT UNSIGNED    NOT NULL,
      latitude    DECIMAL(10, 7)  NOT NULL,
      longitude   DECIMAL(10, 7)  NOT NULL,
      accuracy    FLOAT           NOT NULL DEFAULT 0 COMMENT 'meters',
      address     VARCHAR(500)    NULL,
      recorded_at DATETIME        NOT NULL,
      created_at  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
      PRIMARY KEY (id),
      INDEX idx_device_time (device_id, recorded_at),
      CONSTRAINT fk_locations_device FOREIGN KEY (device_id) REFERENCES devices (id) ON DELETE CASCADE
    ) ENGINE=InnoDB`,
    `CREATE TABLE IF NOT EXISTS browse_history (
      id           BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
      device_id    INT UNSIGNED    NOT NULL,
      url          VARCHAR(2000)   NOT NULL,
      title        VARCHAR(500)    NOT NULL DEFAULT '',
      package_name VARCHAR(255)    NOT NULL DEFAULT '',
      visited_at   DATETIME        NOT NULL,
      created_at   DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
      PRIMARY KEY (id),
      INDEX idx_device_time (device_id, visited_at),
      CONSTRAINT fk_browse_device FOREIGN KEY (device_id) REFERENCES devices (id) ON DELETE CASCADE
    ) ENGINE=InnoDB`,
    `CREATE TABLE IF NOT EXISTS block_rules (
      id             INT UNSIGNED  NOT NULL AUTO_INCREMENT,
      device_id      INT UNSIGNED  NOT NULL,
      rule_type      ENUM('app','keyword','domain','time') NOT NULL,
      target         VARCHAR(500)  NOT NULL COMMENT 'package name / keyword / domain / time-range label',
      schedule_start TIME          NULL COMMENT 'daily block start time, e.g. 22:00:00',
      schedule_end   TIME          NULL COMMENT 'daily block end time,   e.g. 08:00:00',
      is_active      TINYINT(1)    NOT NULL DEFAULT 1,
      created_at     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
      updated_at     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
      PRIMARY KEY (id),
      INDEX idx_device_active (device_id, is_active),
      CONSTRAINT fk_rules_device FOREIGN KEY (device_id) REFERENCES devices (id) ON DELETE CASCADE
    ) ENGINE=InnoDB`,
  ]
  for (const sql of statements) {
    await pool.query(sql)
  }
}

export async function getRedis(): Promise<RedisClientType> {
  if (!redisClient) {
    redisClient = createClient({
      socket: {
        host: process.env.REDIS_HOST || 'localhost',
        port: Number(process.env.REDIS_PORT) || 6379,
      },
      password: process.env.REDIS_PASSWORD || undefined,
    }) as RedisClientType

    redisClient.on('error', (err: Error) => console.error('[Redis]', err.message))
    await redisClient.connect()
    console.log('[Redis] Connected')
  }
  return redisClient
}
