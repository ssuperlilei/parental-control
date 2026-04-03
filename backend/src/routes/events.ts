import { Router, Response } from 'express'
import { getPool } from '../database/db'
import { EventRepository, BulkEventInput } from '../repositories/EventRepository'
import { DeviceRepository } from '../repositories/DeviceRepository'
import { authenticate, AuthRequest } from '../middleware/auth'
import { authenticateDevice, DeviceRequest } from '../middleware/deviceAuth'
import { broadcastToParent } from '../ws'
import type { AppEventRow, AppStatRow } from '../types'

const router = Router()

/** JSON shape expected by the Vue console (camelCase). Raw SQL rows use snake_case. */
function appStatToApi(row: AppStatRow) {
  return {
    packageName: row.package_name,
    appName: row.app_name,
    totalSeconds: Number(row.total_seconds) || 0,
  }
}

function serializeDatetime(v: Date | string): string {
  if (v instanceof Date) return v.toISOString()
  return String(v)
}

function appEventToApi(row: AppEventRow) {
  return {
    id: row.id,
    deviceId: row.device_id,
    packageName: row.package_name,
    appName: row.app_name,
    eventType: row.event_type,
    durationSeconds: Number(row.duration_seconds) || 0,
    occurredAt: serializeDatetime(row.occurred_at),
  }
}

// POST /api/events/batch — Android batch upload (device auth)
router.post('/batch', authenticateDevice, async (req: DeviceRequest, res: Response): Promise<void> => {
  const device = req.device!
  const body = req.body as unknown

  if (!Array.isArray(body) || (body as unknown[]).length === 0) {
    res.status(400).json({ code: 400, message: 'Request body must be a non-empty array' })
    return
  }

  const events: BulkEventInput[] = (body as Array<{
    packageName: string
    appName: string
    eventType: 'foreground' | 'background'
    durationSeconds: number
    occurredAt: string
  }>).map((e) => ({
    deviceId: device.id,
    packageName: e.packageName,
    appName: e.appName ?? '',
    eventType: e.eventType,
    durationSeconds: Number(e.durationSeconds) || 0,
    occurredAt: e.occurredAt,
  }))

  const repo = new EventRepository(getPool())
  const inserted = await repo.bulkInsert(events)

  // push real-time notification to parent WebSocket connections
  broadcastToParent(device.user_id, {
    type: 'new_events',
    deviceId: device.id,
    count: inserted,
  })

  res.status(201).json({ code: 201, data: { inserted } })
})

// JWT-protected endpoints below
router.use(authenticate)

// GET /api/events
router.get('/', async (req: AuthRequest, res: Response): Promise<void> => {
  const {
    deviceId,
    packageName,
    startDate,
    endDate,
    limit = '50',
    offset = '0',
  } = req.query as Record<string, string>

  if (!deviceId) {
    res.status(400).json({ code: 400, message: 'deviceId is required' })
    return
  }

  const deviceRepo = new DeviceRepository(getPool())
  if (!(await deviceRepo.belongsToUser(Number(deviceId), req.user!.userId))) {
    res.status(403).json({ code: 403, message: 'Access denied' })
    return
  }

  const repo = new EventRepository(getPool())
  const { rows, total } = await repo.findMany({
    deviceId: Number(deviceId),
    packageName,
    startDate,
    endDate,
    limit: Math.min(Number(limit), 200),
    offset: Number(offset),
  })

  res.json({
    code: 200,
    data: rows.map(appEventToApi),
    meta: { total, limit: Number(limit), offset: Number(offset) },
  })
})

// GET /api/events/app-stats
router.get('/app-stats', async (req: AuthRequest, res: Response): Promise<void> => {
  const { deviceId, date } = req.query as { deviceId?: string; date?: string }

  if (!deviceId || !date) {
    res.status(400).json({ code: 400, message: 'deviceId and date (YYYY-MM-DD) are required' })
    return
  }

  const deviceRepo = new DeviceRepository(getPool())
  if (!(await deviceRepo.belongsToUser(Number(deviceId), req.user!.userId))) {
    res.status(403).json({ code: 403, message: 'Access denied' })
    return
  }

  const repo = new EventRepository(getPool())
  const stats = await repo.appStats(Number(deviceId), date)

  res.json({ code: 200, data: stats.map(appStatToApi) })
})

export default router
