import { Router, Response } from 'express'
import { getPool } from '../database/db'
import { RuleRepository } from '../repositories/RuleRepository'
import { DeviceRepository } from '../repositories/DeviceRepository'
import { authenticate, AuthRequest } from '../middleware/auth'
import { broadcastToDevice } from '../ws'

const router = Router()

router.use(authenticate)

// GET /api/rules/:deviceId
router.get('/:deviceId', async (req: AuthRequest, res: Response): Promise<void> => {
  const deviceId = Number(req.params.deviceId)

  const deviceRepo = new DeviceRepository(getPool())
  if (!(await deviceRepo.belongsToUser(deviceId, req.user!.userId))) {
    res.status(403).json({ code: 403, message: 'Access denied' })
    return
  }

  const repo = new RuleRepository(getPool())
  const rules = await repo.findByDevice(deviceId)
  res.json({ code: 200, data: rules })
})

// POST /api/rules
router.post('/', async (req: AuthRequest, res: Response): Promise<void> => {
  const { deviceId, ruleType, target, scheduleStart, scheduleEnd } = req.body as {
    deviceId?: number
    ruleType?: 'app' | 'keyword' | 'domain' | 'time'
    target?: string
    scheduleStart?: string
    scheduleEnd?: string
  }

  if (!deviceId || !ruleType || !target) {
    res.status(400).json({ code: 400, message: 'deviceId, ruleType and target are required' })
    return
  }

  const validTypes = ['app', 'keyword', 'domain', 'time'] as const
  if (!validTypes.includes(ruleType)) {
    res.status(400).json({ code: 400, message: `ruleType must be one of: ${validTypes.join(', ')}` })
    return
  }

  const deviceRepo = new DeviceRepository(getPool())
  if (!(await deviceRepo.belongsToUser(deviceId, req.user!.userId))) {
    res.status(403).json({ code: 403, message: 'Access denied' })
    return
  }

  const repo = new RuleRepository(getPool())
  const id = await repo.create({ deviceId, ruleType, target, scheduleStart, scheduleEnd })

  const newRule = await repo.findById(id)

  // push updated rule set to Android device in real-time
  broadcastToDevice(deviceId, { type: 'rules_updated', action: 'add', rule: newRule })

  res.status(201).json({ code: 201, data: newRule })
})

// PATCH /api/rules/:id/toggle — enable / disable a rule
router.patch('/:id/toggle', async (req: AuthRequest, res: Response): Promise<void> => {
  const id = Number(req.params.id)
  const { isActive } = req.body as { isActive?: boolean }

  if (isActive === undefined) {
    res.status(400).json({ code: 400, message: 'isActive (boolean) is required' })
    return
  }

  const repo = new RuleRepository(getPool())
  const rule = await repo.findById(id)
  if (!rule) {
    res.status(404).json({ code: 404, message: 'Rule not found' })
    return
  }

  const deviceRepo = new DeviceRepository(getPool())
  if (!(await deviceRepo.belongsToUser(rule.device_id, req.user!.userId))) {
    res.status(403).json({ code: 403, message: 'Access denied' })
    return
  }

  await repo.setActive(id, isActive)
  broadcastToDevice(rule.device_id, { type: 'rules_updated', action: 'toggle', ruleId: id, isActive })

  res.json({ code: 200, message: `Rule ${isActive ? 'enabled' : 'disabled'}` })
})

// DELETE /api/rules/:id
router.delete('/:id', async (req: AuthRequest, res: Response): Promise<void> => {
  const id = Number(req.params.id)

  const repo = new RuleRepository(getPool())
  const rule = await repo.findById(id)
  if (!rule) {
    res.status(404).json({ code: 404, message: 'Rule not found' })
    return
  }

  const deviceRepo = new DeviceRepository(getPool())
  if (!(await deviceRepo.belongsToUser(rule.device_id, req.user!.userId))) {
    res.status(403).json({ code: 403, message: 'Access denied' })
    return
  }

  await repo.delete(id)
  broadcastToDevice(rule.device_id, { type: 'rules_updated', action: 'delete', ruleId: id })

  res.json({ code: 200, message: 'Rule deleted' })
})

export default router
