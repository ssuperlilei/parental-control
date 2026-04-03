import { Router, Response } from 'express'
import { getPool } from '../database/db'
import { BrowseHistoryRepository } from '../repositories/BrowseHistoryRepository'
import { DeviceRepository } from '../repositories/DeviceRepository'
import { authenticate, AuthRequest } from '../middleware/auth'
import { authenticateDevice, DeviceRequest } from '../middleware/deviceAuth'
import { broadcastToParent } from '../ws'
import type { BrowseHistoryRow } from '../types'

const router = Router()

function serializeDatetime(v: Date | string): string {
  if (v instanceof Date) return v.toISOString()
  return String(v)
}

function browseRowToApi(row: BrowseHistoryRow) {
  return {
    id: row.id,
    deviceId: row.device_id,
    url: row.url,
    title: row.title,
    packageName: row.package_name,
    visitedAt: serializeDatetime(row.visited_at),
  }
}

// POST /api/browse-history/batch — Android (device auth)
router.post('/batch', authenticateDevice, async (req: DeviceRequest, res: Response): Promise<void> => {
  const device = req.device!
  const body = req.body as unknown

  if (!Array.isArray(body) || (body as unknown[]).length === 0) {
    res.status(400).json({ code: 400, message: 'Request body must be a non-empty array' })
    return
  }

  const items = body as Array<{
    url?: string
    title?: string
    packageName?: string
    visitedAt?: string
  }>

  const rows = items
    .filter((e) => typeof e.url === 'string' && e.url.trim().length > 0)
    .map((e) => ({
      deviceId: device.id,
      url: e.url!.trim(),
      title: typeof e.title === 'string' ? e.title.trim() : '',
      packageName: typeof e.packageName === 'string' ? e.packageName.trim() : '',
      visitedAt:
        typeof e.visitedAt === 'string' && e.visitedAt.length > 0
          ? e.visitedAt
          : new Date().toISOString().slice(0, 19).replace('T', ' '),
    }))

  if (rows.length === 0) {
    res.status(400).json({ code: 400, message: 'No valid browse entries' })
    return
  }

  const repo = new BrowseHistoryRepository(getPool())
  const inserted = await repo.bulkInsert(rows)

  broadcastToParent(device.user_id, {
    type: 'new_browse_history',
    deviceId: device.id,
    count: inserted,
  })

  res.status(201).json({ code: 201, data: { inserted } })
})

router.use(authenticate)

// GET /api/browse-history?deviceId=&startDate=&endDate=
router.get('/', async (req: AuthRequest, res: Response): Promise<void> => {
  const { deviceId, startDate, endDate, limit = '80', offset = '0' } = req.query as Record<string, string>

  if (!deviceId) {
    res.status(400).json({ code: 400, message: 'deviceId is required' })
    return
  }

  const deviceRepo = new DeviceRepository(getPool())
  if (!(await deviceRepo.belongsToUser(Number(deviceId), req.user!.userId))) {
    res.status(403).json({ code: 403, message: 'Access denied' })
    return
  }

  const repo = new BrowseHistoryRepository(getPool())
  const { rows, total } = await repo.findMany(
    Number(deviceId),
    startDate,
    endDate,
    Math.min(Number(limit), 200),
    Number(offset),
  )

  res.json({
    code: 200,
    data: rows.map(browseRowToApi),
    meta: { total, limit: Number(limit), offset: Number(offset) },
  })
})

export default router
