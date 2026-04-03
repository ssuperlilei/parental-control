# Parental Control System — Monorepo

A full-stack parental control system with real-time monitoring capabilities.

## Project Structure

```
.
├── android/        # Android child-device monitoring app (Kotlin)
├── backend/        # REST API + WebSocket server (Node.js + Express + TypeScript)
├── web/            # Parent dashboard (Vue 3 + Vite + TypeScript)
└── docker-compose.yml
```

## Quick Start

### 1. Start infrastructure (MySQL + Redis)
```bash
docker-compose up -d
```

### 2. Start backend
```bash
cd backend
cp .env.example .env   # fill in your values
npm install
npm run dev
```

### 3. Start web
```bash
cd web
npm install
npm run dev
```

Backend runs on http://localhost:3000  
Web dev server runs on http://localhost:5173 (proxied to backend)

## Environment Variables
See `backend/.env.example` for all required variables.
