import { Request, Response, NextFunction } from 'express'
import { DeviceRepository } from '../repositories/DeviceRepository'
import { getPool } from '../database/db'
import { DeviceRow } from '../types'

export interface DeviceRequest extends Request {
  device?: DeviceRow
}

/**
 * Android devices authenticate with:
 *   Authorization: Device <device_token>
 */
export function authenticateDevice(req: DeviceRequest, res: Response, next: NextFunction): void {
  const authHeader = req.headers.authorization
  if (!authHeader?.startsWith('Device ')) {
    res.status(401).json({ code: 401, message: 'Missing device token (Authorization: Device <token>)' })
    return
  }

  const token = authHeader.slice(7).trim()
  const repo = new DeviceRepository(getPool())

  repo.findByToken(token)
    .then((device) => {
      if (!device) {
        res.status(401).json({ code: 401, message: 'Unknown device token' })
        return
      }
      req.device = device
      // update last_seen_at asynchronously
      void repo.setOnlineStatus(device.id, true)
      next()
    })
    .catch(next)
}
