import { Router, Response } from 'express'
import { getPool } from '../database/db'
import { LocationRepository } from '../repositories/LocationRepository'
import { DeviceRepository } from '../repositories/DeviceRepository'
import { authenticate, AuthRequest } from '../middleware/auth'
import { authenticateDevice, DeviceRequest } from '../middleware/deviceAuth'
import { broadcastToParent } from '../ws'
import type { LocationRow } from '../types'

const router = Router()

function serializeRecordedAt(value: Date | string): string {
  if (value instanceof Date) return value.toISOString()
  return String(value)
}

function locationToApi(row: LocationRow) {
  return {
    id: row.id,
    deviceId: row.device_id,
    latitude: Number(row.latitude),
    longitude: Number(row.longitude),
    accuracy: Number(row.accuracy),
    address: row.address,
    recordedAt: serializeRecordedAt(row.recorded_at),
  }
}

// POST /api/location/report — Android device auth
router.post('/report', authenticateDevice, async (req: DeviceRequest, res: Response): Promise<void> => {
  const device = req.device!
  const { latitude, longitude, accuracy, address, recordedAt } = req.body as {
    latitude?: number
    longitude?: number
    accuracy?: number
    address?: string
    recordedAt?: string
  }

  if (latitude === undefined || longitude === undefined) {
    res.status(400).json({ code: 400, message: 'latitude and longitude are required' })
    return
  }

  const ts = recordedAt ?? new Date().toISOString().slice(0, 19).replace('T', ' ')
  const repo = new LocationRepository(getPool())
  const id = await repo.create(device.id, latitude, longitude, accuracy ?? 0, address ?? null, ts)

  broadcastToParent(device.user_id, {
    type: 'location_update',
    deviceId: device.id,
    location: {
      id,
      deviceId: device.id,
      latitude,
      longitude,
      accuracy,
      address: address ?? null,
      recordedAt: ts,
    },
  })

  res.status(201).json({ code: 201, data: { id } })
})

// JWT-protected endpoints below
router.use(authenticate)

// GET /api/location/:deviceId/latest
router.get('/:deviceId/latest', async (req: AuthRequest, res: Response): Promise<void> => {
  const deviceId = Number(req.params.deviceId)

  const deviceRepo = new DeviceRepository(getPool())
  if (!(await deviceRepo.belongsToUser(deviceId, req.user!.userId))) {
    res.status(403).json({ code: 403, message: 'Access denied' })
    return
  }

  const repo = new LocationRepository(getPool())
  const row = await repo.findLatest(deviceId)

  res.json({ code: 200, data: row ? locationToApi(row) : null })
})

// GET /api/location/:deviceId/history
router.get('/:deviceId/history', async (req: AuthRequest, res: Response): Promise<void> => {
  const deviceId = Number(req.params.deviceId)
  const { startDate, endDate, limit = '100', offset = '0' } = req.query as Record<string, string>

  const deviceRepo = new DeviceRepository(getPool())
  if (!(await deviceRepo.belongsToUser(deviceId, req.user!.userId))) {
    res.status(403).json({ code: 403, message: 'Access denied' })
    return
  }

  const repo = new LocationRepository(getPool())
  const { rows, total } = await repo.findHistory(
    deviceId,
    startDate,
    endDate,
    Math.min(Number(limit), 500),
    Number(offset),
  )

  res.json({
    code: 200,
    data: rows.map(locationToApi),
    meta: { total, limit: Number(limit), offset: Number(offset) },
  })
})

export default router
