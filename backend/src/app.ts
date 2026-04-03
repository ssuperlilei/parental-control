import 'express-async-errors'
import 'dotenv/config'
import express, { Request, Response, NextFunction } from 'express'
import cors from 'cors'
import helmet from 'helmet'
import path from 'path'

import authRouter from './routes/auth'
import devicesRouter from './routes/devices'
import eventsRouter from './routes/events'
import screenshotsRouter from './routes/screenshots'
import locationRouter from './routes/location'
import rulesRouter from './routes/rules'
import browseHistoryRouter from './routes/browseHistory'
import { initWebSocket } from './ws'
import { ensureCoreSchema } from './database/db'

const app = express()
const PORT = Number(process.env.PORT) || 3000

// ─── Security & parsing ──────────────────────────────────────────────────────
app.use(helmet())
app.use(cors({
  origin: process.env.CORS_ORIGIN || 'http://localhost:5173',
  credentials: true,
}))
app.use(express.json({ limit: '10mb' }))
app.use(express.urlencoded({ extended: true }))

// ─── Static uploads ──────────────────────────────────────────────────────────
app.use('/uploads', express.static(path.join(__dirname, '..', 'uploads')))

// ─── Routes ──────────────────────────────────────────────────────────────────
app.use('/api/auth',        authRouter)
app.use('/api/devices',     devicesRouter)
app.use('/api/events',      eventsRouter)
app.use('/api/screenshots', screenshotsRouter)
app.use('/api/location',    locationRouter)
app.use('/api/rules',       rulesRouter)
app.use('/api/browse-history', browseHistoryRouter)

app.get('/api/health', (_req, res) => {
  res.json({ status: 'ok', timestamp: new Date().toISOString() })
})

// ─── Global error handler ─────────────────────────────────────────────────────
app.use((err: Error, _req: Request, res: Response, _next: NextFunction) => {
  console.error('[Error]', err.stack ?? err.message)
  res.status(500).json({ code: 500, message: 'Internal server error' })
})

// ─── Start ────────────────────────────────────────────────────────────────────
void ensureCoreSchema()
  .then(() => {
    const server = app.listen(PORT, () => {
      console.log(`[Server] HTTP listening on port ${PORT}`)
    })
    initWebSocket(server)
  })
  .catch((err: unknown) => {
    console.error('[DB] Failed to ensure core schema:', err)
    process.exit(1)
  })

export default app
