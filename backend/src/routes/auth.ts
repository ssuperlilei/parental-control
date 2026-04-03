import { Router, Request, Response } from 'express'
import bcrypt from 'bcrypt'
import jwt from 'jsonwebtoken'
import { getPool, getRedis } from '../database/db'
import { UserRepository } from '../repositories/UserRepository'
import { authenticate, AuthRequest } from '../middleware/auth'
import { JwtPayload } from '../types'

const router = Router()
const SALT_ROUNDS = 10
const ACCESS_TOKEN_TTL = '1h'
const REFRESH_TOKEN_TTL = 7 * 24 * 3600   // seconds
const REFRESH_TOKEN_TTL_STR = '7d'

function makeTokens(userId: number, email: string): { accessToken: string; refreshToken: string } {
  const secret = process.env.JWT_SECRET!
  const accessToken = jwt.sign({ userId, email }, secret, { expiresIn: ACCESS_TOKEN_TTL })
  const refreshToken = jwt.sign({ userId, email }, secret, { expiresIn: REFRESH_TOKEN_TTL_STR })
  return { accessToken, refreshToken }
}

// POST /api/auth/register
router.post('/register', async (req: Request, res: Response): Promise<void> => {
  const { email, password, displayName } = req.body as {
    email?: string
    password?: string
    displayName?: string
  }

  if (!email || !password || !displayName) {
    res.status(400).json({ code: 400, message: 'email, password and displayName are required' })
    return
  }
  if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) {
    res.status(400).json({ code: 400, message: 'Invalid email format' })
    return
  }
  if (password.length < 8) {
    res.status(400).json({ code: 400, message: 'Password must be at least 8 characters' })
    return
  }

  const repo = new UserRepository(getPool())
  if (await repo.emailExists(email)) {
    res.status(409).json({ code: 409, message: 'Email already registered' })
    return
  }

  const hash = await bcrypt.hash(password, SALT_ROUNDS)
  const id = await repo.create(email, hash, displayName)

  res.status(201).json({ code: 201, message: 'Registration successful', data: { id, email, displayName } })
})

// POST /api/auth/login
router.post('/login', async (req: Request, res: Response): Promise<void> => {
  const { email, password } = req.body as { email?: string; password?: string }

  if (!email || !password) {
    res.status(400).json({ code: 400, message: 'email and password are required' })
    return
  }

  const repo = new UserRepository(getPool())
  const user = await repo.findByEmail(email)
  if (!user) {
    res.status(401).json({ code: 401, message: 'Invalid credentials' })
    return
  }

  const valid = await bcrypt.compare(password, user.password_hash)
  if (!valid) {
    res.status(401).json({ code: 401, message: 'Invalid credentials' })
    return
  }

  const { accessToken, refreshToken } = makeTokens(user.id, user.email)

  const redis = await getRedis()
  await redis.set(`refresh:${user.id}`, refreshToken, { EX: REFRESH_TOKEN_TTL })

  res.json({
    code: 200,
    data: {
      accessToken,
      refreshToken,
      user: { id: user.id, email: user.email, displayName: user.display_name },
    },
  })
})

// POST /api/auth/refresh
router.post('/refresh', async (req: Request, res: Response): Promise<void> => {
  const { refreshToken } = req.body as { refreshToken?: string }
  if (!refreshToken) {
    res.status(400).json({ code: 400, message: 'refreshToken is required' })
    return
  }

  const secret = process.env.JWT_SECRET!
  let payload: JwtPayload
  try {
    payload = jwt.verify(refreshToken, secret) as JwtPayload
  } catch {
    res.status(401).json({ code: 401, message: 'Invalid or expired refresh token' })
    return
  }

  const redis = await getRedis()
  const stored = await redis.get(`refresh:${payload.userId}`)
  if (stored !== refreshToken) {
    res.status(401).json({ code: 401, message: 'Refresh token has been revoked' })
    return
  }

  const tokens = makeTokens(payload.userId, payload.email)
  await redis.set(`refresh:${payload.userId}`, tokens.refreshToken, { EX: REFRESH_TOKEN_TTL })

  res.json({ code: 200, data: tokens })
})

// GET /api/auth/me
router.get('/me', authenticate, async (req: AuthRequest, res: Response): Promise<void> => {
  const repo = new UserRepository(getPool())
  const user = await repo.findById(req.user!.userId)
  if (!user) {
    res.status(404).json({ code: 404, message: 'User not found' })
    return
  }
  res.json({
    code: 200,
    data: { id: user.id, email: user.email, displayName: user.display_name, avatarUrl: user.avatar_url },
  })
})

// POST /api/auth/logout
router.post('/logout', authenticate, async (req: AuthRequest, res: Response): Promise<void> => {
  const redis = await getRedis()
  await redis.del(`refresh:${req.user!.userId}`)
  res.json({ code: 200, message: 'Logged out successfully' })
})

export default router
