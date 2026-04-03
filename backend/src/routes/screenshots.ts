import { Router, Response, Request } from 'express'
import multer from 'multer'
import path from 'path'
import fs from 'fs'
import { getPool } from '../database/db'
import { ScreenshotRepository } from '../repositories/ScreenshotRepository'
import { DeviceRepository } from '../repositories/DeviceRepository'
import { authenticate, AuthRequest } from '../middleware/auth'
import { authenticateDevice, DeviceRequest } from '../middleware/deviceAuth'
import { broadcastToParent } from '../ws'
import { ScreenshotRow } from '../types'

const uploadDir = process.env.LOCAL_UPLOAD_DIR
  ? path.resolve(process.env.LOCAL_UPLOAD_DIR)
  : path.join(__dirname, '../../uploads')

if (!fs.existsSync(uploadDir)) fs.mkdirSync(uploadDir, { recursive: true })

const storage = multer.diskStorage({
  destination: (_req, _file, cb) => cb(null, uploadDir),
  filename: (_req, file, cb) => {
    const ext = path.extname(file.originalname) || '.jpg'
    cb(null, `${Date.now()}-${Math.random().toString(36).slice(2)}${ext}`)
  },
})

const upload = multer({
  storage,
  limits: { fileSize: 8 * 1024 * 1024 },
  fileFilter: (_req, file, cb) => {
    if (file.mimetype.startsWith('image/')) cb(null, true)
    else cb(new Error('Only image files are allowed'))
  },
})

const router = Router()

function serializeTakenAt(value: Date | string): string {
  if (value instanceof Date) return value.toISOString()
  return typeof value === 'string' ? value : String(value)
}

/** JSON shape expected by the Vue console (camelCase). */
function screenshotToApi(row: ScreenshotRow) {
  return {
    id: row.id,
    deviceId: row.device_id,
    fileKey: row.file_key,
    fileUrl: row.file_url,
    trigger: row.trigger,
    takenAt: serializeTakenAt(row.taken_at as Date | string),
  }
}

// POST /api/screenshots/upload — Android device auth
router.post(
  '/upload',
  authenticateDevice,
  upload.single('screenshot'),
  async (req: DeviceRequest & Request, res: Response): Promise<void> => {
    if (!req.file) {
      res.status(400).json({ code: 400, message: 'No file uploaded' })
      return
    }

    const device = req.device!
    const trigger = (req.body as { trigger?: string }).trigger ?? 'scheduled'
    const validTriggers = ['scheduled', 'manual', 'keyword'] as const
    const safetrigger = validTriggers.includes(trigger as typeof validTriggers[number])
      ? (trigger as typeof validTriggers[number])
      : 'scheduled'

    const fileKey = req.file.filename
    const fileUrl = `/uploads/${req.file.filename}`
    const takenAt = new Date().toISOString().slice(0, 19).replace('T', ' ')

    const repo = new ScreenshotRepository(getPool())
    const id = await repo.create(device.id, fileKey, fileUrl, safetrigger, takenAt)

    broadcastToParent(device.user_id, {
      type: 'new_screenshot',
      deviceId: device.id,
      screenshot: { id, fileUrl, takenAt },
    })

    res.status(201).json({ code: 201, data: { id, fileUrl, takenAt } })
  },
)

// JWT-protected endpoints
router.use(authenticate)

// GET /api/screenshots
router.get('/', async (req: AuthRequest, res: Response): Promise<void> => {
  const { deviceId, startDate, endDate, limit = '20', offset = '0' } = req.query as Record<string, string>

  if (!deviceId) {
    res.status(400).json({ code: 400, message: 'deviceId is required' })
    return
  }

  const deviceRepo = new DeviceRepository(getPool())
  if (!(await deviceRepo.belongsToUser(Number(deviceId), req.user!.userId))) {
    res.status(403).json({ code: 403, message: 'Access denied' })
    return
  }

  const repo = new ScreenshotRepository(getPool())
  const { rows, total } = await repo.findMany(
    Number(deviceId),
    startDate,
    endDate,
    Math.min(Number(limit), 100),
    Number(offset),
  )

  res.json({
    code: 200,
    data: rows.map(screenshotToApi),
    meta: { total, limit: Number(limit), offset: Number(offset) },
  })
})

export default router
