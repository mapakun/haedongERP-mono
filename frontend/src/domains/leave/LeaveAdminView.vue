<!-- 휴무신청 관리 (관리자): 일정·Block / TO·금지일 / 사전휴무 / 신청 현황 -->
<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { getErrorMessage } from '@/shared/api/error'
import { todayString } from '@/shared/utils/date'
import { fetchDutyDrivers } from '@/domains/duty/duty.api'
import type { DutyDriver } from '@/domains/duty/duty.types'
import { fetchLeaveAdmin } from './leave.api'
import { roundStateClass, roundStateLabel, ROUND_LABEL, type LeaveAdmin } from './leave.types'
import LeaveRoundPanel from './LeaveRoundPanel.vue'
import LeaveBlockPanel from './LeaveBlockPanel.vue'
import LeaveCalendarPanel from './LeaveCalendarPanel.vue'
import LeavePrePanel from './LeavePrePanel.vue'
import LeaveRequestPanel from './LeaveRequestPanel.vue'

type Tab = 'schedule' | 'calendar' | 'pre' | 'requests'

const TABS: { key: Tab; label: string }[] = [
  { key: 'schedule', label: '일정·Block' },
  { key: 'calendar', label: 'TO·금지일' },
  { key: 'pre', label: '사전휴무' },
  { key: 'requests', label: '신청 현황' },
]

/** 기본은 다음 달 (보통 다음 달 휴무를 미리 받으므로) */
function nextMonthString(): string {
  const [year = 0, month = 1] = todayString().split('-').map(Number)
  const date = new Date(year, month, 1)
  return `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}`
}

const yearMonth = ref(nextMonthString())
const tab = ref<Tab>('schedule')
const data = ref<LeaveAdmin | null>(null)
const drivers = ref<DutyDriver[]>([])
const loading = ref(false)
const errorMessage = ref('')
const noticeMessage = ref('')
/** 불러올 때마다 올려서, 입력 칸이 있는 하위 화면을 서버 값으로 새로 그리게 한다 */
const version = ref(0)

const selected = computed(() => {
  const [year = 0, month = 0] = yearMonth.value.split('-').map(Number)
  return { year, month }
})

async function load() {
  const { year, month } = selected.value
  if (!year || !month) {
    return
  }
  loading.value = true
  errorMessage.value = ''
  try {
    data.value = await fetchLeaveAdmin(year, month)
    version.value++
  } catch (error) {
    data.value = null
    errorMessage.value = getErrorMessage(error, '휴무신청 현황을 불러오지 못했습니다.')
  } finally {
    loading.value = false
  }
}

async function loadDrivers() {
  try {
    drivers.value = await fetchDutyDrivers()
  } catch (error) {
    errorMessage.value = getErrorMessage(error, '전속기사 목록을 불러오지 못했습니다.')
  }
}

watch(yearMonth, () => {
  noticeMessage.value = ''
  load()
})

onMounted(() => {
  load()
  loadDrivers()
})

function moveMonth(delta: number) {
  const { year, month } = selected.value
  const date = new Date(year, month - 1 + delta, 1)
  yearMonth.value = `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}`
}

/** 하위 화면에서 저장이 끝나면: 알림을 띄우고 다시 불러온다 */
async function onChanged(message: string) {
  errorMessage.value = ''
  noticeMessage.value = message
  await load()
}

function onError(message: string) {
  noticeMessage.value = ''
  errorMessage.value = message
}
</script>

<template>
  <section>
    <h2 class="mb-4 text-xl font-bold">휴무신청 관리</h2>

    <div class="mb-3 flex flex-wrap items-center gap-2">
      <button type="button" class="btn" :disabled="loading" @click="moveMonth(-1)">◀</button>
      <input v-model="yearMonth" type="month" class="input w-auto" />
      <button type="button" class="btn" :disabled="loading" @click="moveMonth(1)">▶</button>

      <!-- 차수 상태 요약 -->
      <div v-if="data" class="ml-auto flex flex-wrap gap-1 text-xs">
        <span v-if="data.rounds.length === 0" class="rounded bg-gray-100 px-2 py-1 text-muted">신청 일정 없음</span>
        <span
          v-for="round in data.rounds"
          :key="round.roundNo"
          class="rounded px-2 py-1"
          :class="roundStateClass[round.state]"
        >
          {{ ROUND_LABEL[round.roundNo] }} · {{ roundStateLabel[round.state] }}
        </span>
      </div>
    </div>

    <div class="mb-3 flex flex-wrap gap-1 border-b border-line">
      <button
        v-for="item in TABS"
        :key="item.key"
        type="button"
        class="-mb-px cursor-pointer border-b-2 px-4 py-2 text-sm"
        :class="tab === item.key ? 'border-primary font-semibold text-primary' : 'border-transparent text-muted hover:text-ink'"
        @click="tab = item.key"
      >
        {{ item.label }}
      </button>
    </div>

    <p v-if="errorMessage" class="mb-2 text-danger">{{ errorMessage }}</p>
    <p v-if="noticeMessage" class="mb-2 text-primary">{{ noticeMessage }}</p>

    <p v-if="!data && !errorMessage">불러오는 중...</p>

    <div v-else-if="data" :class="{ 'opacity-60': loading }">
      <template v-if="tab === 'schedule'">
        <LeaveRoundPanel
          :key="`round-${version}`"
          :data="data"
          @changed="onChanged"
          @error="onError"
        />
        <LeaveBlockPanel
          :key="`block-${version}`"
          class="mt-6"
          :data="data"
          :drivers="drivers"
          @changed="onChanged"
          @error="onError"
        />
      </template>
      <LeaveCalendarPanel
        v-else-if="tab === 'calendar'"
        :key="`calendar-${version}`"
        :data="data"
        @changed="onChanged"
        @error="onError"
      />
      <LeavePrePanel
        v-else-if="tab === 'pre'"
        :data="data"
        :drivers="drivers"
        @changed="onChanged"
        @error="onError"
      />
      <LeaveRequestPanel v-else :data="data" @changed="onChanged" @error="onError" />
    </div>
  </section>
</template>
