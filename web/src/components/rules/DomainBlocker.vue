<template>
  <div class="section">
    <div class="section-header">
      <span class="section-title">网站拦截</span>
      <span class="section-desc">拦截指定域名，支持通配符（如 *.tiktok.com）</span>
    </div>

    <!-- Add domain input -->
    <div class="add-row">
      <el-input
        v-model="newDomain"
        placeholder="输入域名，如 tiktok.com 或 *.example.com"
        clearable
        @keyup.enter="handleAdd"
      >
        <template #prefix>
          <el-icon><Link /></el-icon>
        </template>
      </el-input>
      <el-button type="primary" :loading="adding" @click="handleAdd">添加</el-button>
    </div>

    <!-- Preset categories -->
    <div class="preset-row">
      <span class="preset-label">快速导入：</span>
      <el-button
        v-for="cat in PRESETS"
        :key="cat.key"
        size="small"
        plain
        @click="importPreset(cat)"
      >
        {{ cat.label }}
      </el-button>
    </div>

    <el-divider />

    <!-- Domain list -->
    <el-skeleton v-if="props.loading" :rows="3" animated />

    <div v-else-if="props.rules.length === 0" class="empty-tip">
      <el-icon size="32" style="color: #2d3f54; margin-bottom: 10px"><Link /></el-icon>
      <p>暂无拦截规则</p>
    </div>

    <div v-else class="domain-list">
      <transition-group name="list-slide" tag="div" class="domain-items">
        <div v-for="rule in props.rules" :key="rule.id" class="domain-item">
          <div class="domain-left">
            <div :class="['domain-dot', rule.isActive ? 'active' : 'inactive']" />
            <div class="domain-info">
              <span class="domain-target">{{ rule.target }}</span>
              <span class="domain-date">添加于 {{ formatDate(rule.createdAt) }}</span>
            </div>
          </div>
          <div class="domain-right">
            <el-switch
              :model-value="rule.isActive"
              size="small"
              active-color="#00D4AA"
              @change="(v: boolean) => emit('toggle', rule.id, v)"
            />
            <el-button
              text
              type="danger"
              size="small"
              :icon="Delete"
              circle
              @click="emit('remove', rule.id)"
            />
          </div>
        </div>
      </transition-group>
    </div>

    <!-- Preset import dialog -->
    <el-dialog v-model="presetDialogVisible" :title="`导入预设：${pendingPreset?.label}`" width="400px">
      <p class="preset-info">将导入以下域名：</p>
      <div class="preset-domains">
        <el-tag
          v-for="d in pendingPreset?.domains"
          :key="d"
          size="small"
          class="preset-tag"
        >
          {{ d }}
        </el-tag>
      </div>
      <p class="preset-warn">已存在的域名将自动跳过</p>
      <template #footer>
        <el-button @click="presetDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="importing" @click="confirmImport">确认导入</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import dayjs from 'dayjs'
import { ElMessage } from 'element-plus'
import { Link, Delete } from '@element-plus/icons-vue'
import type { BlockRule } from '@/types'

interface PresetCategory {
  key: string
  label: string
  domains: string[]
}

const PRESETS: PresetCategory[] = [
  {
    key: 'adult',
    label: '🔞 成人内容',
    domains: ['*.pornhub.com', '*.xvideos.com', '*.xnxx.com', '*.xxx'],
  },
  {
    key: 'gaming',
    label: '🎮 游戏平台',
    domains: ['*.roblox.com', 'steampowered.com', 'epicgames.com', '*.battlenet.com'],
  },
  {
    key: 'social',
    label: '📱 社交媒体',
    domains: ['tiktok.com', '*.tiktok.com', 'instagram.com', 'facebook.com', 'twitter.com', 'snapchat.com'],
  },
]

const props = defineProps<{
  rules: BlockRule[]
  loading: boolean
}>()

const emit = defineEmits<{
  add: [domain: string]
  remove: [id: number]
  toggle: [id: number, isActive: boolean]
}>()

const newDomain = ref('')
const adding = ref(false)
const importing = ref(false)
const presetDialogVisible = ref(false)
const pendingPreset = ref<PresetCategory | null>(null)

function handleAdd(): void {
  const domain = newDomain.value.trim()
  if (!domain) { ElMessage.warning('请输入域名'); return }
  if (!/^[\w.*-]+\.[\w.*-]+/.test(domain)) {
    ElMessage.warning('域名格式不正确')
    return
  }
  emit('add', domain)
  newDomain.value = ''
}

function importPreset(cat: PresetCategory): void {
  pendingPreset.value = cat
  presetDialogVisible.value = true
}

async function confirmImport(): Promise<void> {
  if (!pendingPreset.value) return
  importing.value = true
  try {
    const existing = new Set(props.rules.map((r) => r.target))
    const toAdd = pendingPreset.value.domains.filter((d) => !existing.has(d))
    for (const d of toAdd) {
      emit('add', d)
      await new Promise<void>((resolve) => setTimeout(resolve, 50))
    }
    ElMessage.success(`已导入 ${toAdd.length} 条规则`)
    presetDialogVisible.value = false
  } finally {
    importing.value = false
  }
}

function formatDate(d: string): string {
  return dayjs(d).format('MM-DD')
}
</script>

<style scoped>
.section { display: flex; flex-direction: column; gap: 16px; }

.section-header { margin-bottom: 4px; }
.section-title { font-size: 16px; font-weight: 600; color: #e0e8f0; display: block; }
.section-desc { font-size: 13px; color: #7a8ba0; margin-top: 4px; display: block; }

.add-row { display: flex; gap: 10px; }

.preset-row { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }
.preset-label { font-size: 13px; color: #7a8ba0; }

.empty-tip {
  padding: 40px;
  text-align: center;
  color: #4a5568;
  font-size: 14px;
  background: rgba(255,255,255,0.02);
  border-radius: 10px;
  border: 1px dashed rgba(255,255,255,0.06);
  display: flex;
  flex-direction: column;
  align-items: center;
}

.domain-items { display: flex; flex-direction: column; gap: 6px; }

.domain-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 12px 16px;
  background: rgba(255,255,255,0.04);
  border: 1px solid rgba(255,255,255,0.06);
  border-radius: 10px;
  transition: border-color 0.2s;
}
.domain-item:hover { border-color: rgba(255,255,255,0.1); }

.domain-left { display: flex; align-items: center; gap: 12px; }

.domain-dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  flex-shrink: 0;
}
.domain-dot.active { background: #f87171; box-shadow: 0 0 6px rgba(248,113,113,0.4); }
.domain-dot.inactive { background: #4a5568; }

.domain-info { display: flex; flex-direction: column; gap: 2px; }
.domain-target { font-size: 14px; color: #c8d0da; font-family: monospace; }
.domain-date { font-size: 11px; color: #4a5568; }

.domain-right { display: flex; align-items: center; gap: 8px; }

.preset-info { color: #c8d0da; font-size: 14px; margin: 0 0 10px; }
.preset-domains { display: flex; flex-wrap: wrap; gap: 6px; margin-bottom: 12px; }
.preset-tag { font-family: monospace; }
.preset-warn { font-size: 12px; color: #7a8ba0; margin: 0; }

/* List transition */
.list-slide-enter-active { transition: all 0.25s ease; }
.list-slide-leave-active { transition: all 0.2s ease; }
.list-slide-enter-from { opacity: 0; transform: translateX(-12px); }
.list-slide-leave-to { opacity: 0; transform: translateX(12px); height: 0; margin: 0; padding: 0; overflow: hidden; }
</style>
