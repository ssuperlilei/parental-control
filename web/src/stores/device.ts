import { defineStore } from 'pinia'
import { ref } from 'vue'
import type { Device } from '@/types'
import { getDevices } from '@/api/devices'

export const useDeviceStore = defineStore('device', () => {
  const devices = ref<Device[]>([])
  const currentDevice = ref<Device | null>(null)

  async function fetchDevices(): Promise<void> {
    const res = await getDevices()
    devices.value = res.data
    if (devices.value.length > 0 && !currentDevice.value) {
      currentDevice.value = devices.value[0]
    }
  }

  function selectDevice(device: Device): void {
    currentDevice.value = device
  }

  /** Keep list + selector in sync with realtime WS payloads */
  function patchOnlineStatus(deviceId: number, isOnline: boolean): void {
    devices.value = devices.value.map((d) =>
      d.id === deviceId ? { ...d, isOnline } : d,
    )
    if (currentDevice.value?.id === deviceId) {
      currentDevice.value = { ...currentDevice.value, isOnline }
    }
  }

  return { devices, currentDevice, fetchDevices, selectDevice, patchOnlineStatus }
})
