<!-- 휴무 신청 (기사 본인): 내 한 달 근무 달력에서 날짜를 눌러 신청·취소한다 -->
<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { getErrorMessage } from '@/shared/api/error'
import { todayString } from '@/shared/utils/date'
import { shiftCellClass, shiftShortLabel } from '@/domains/duty/duty.types'
import { applyLeave, cancelLeave, fetchMyLeave } from './leave.api'
import {
  isActive,
  leaveCellClass,
  leaveStatusClass,
  leaveStatusLabel,
  leaveTypeLabel,
  leaveTypeShortLabel,
  roundStateClass,
  roundStateLabel,
  ROUND_LABEL,
  type LeaveRequest,
  type LeaveType,
  type MyLeave,
  type MyLeaveDay,
} from './leave.types'
import LeaveDayModal from './LeaveDayModal.vue'

const WEEKDAYS = ['일', '월', '화', '수', '목', '금', '토']

/** 기본은 다음 달 (보통 다음 달 휴무를 신청하므로) */
function nextMonthString(): string {
  const [year = 0, month = 1] = todayString().split('-').map(Number)
  const date = new Date(year, month, 1)
  return `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}`
}

const yearMonth = ref(nextMonthString())
const data = ref<MyLeave | null>(null)
const loading = ref(false)
const busy = ref(false)
const errorMessage = ref('')
const noticeMessage = ref('')
const selectedDate = ref<string | null>(null)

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
    data.value = await fetchMyLeave(year, month)
  } catch (error) {
    data.value = null
    errorMessage.value = getErrorMessage(error, '휴무 신청 정보를 불러오지 못했습니다.')
  } finally {
    loading.value = false
  }
}

watch(yearMonth, () => {
  noticeMessage.value = ''
  load()
})
onMounted(load)

function moveMonth(delta: number) {
  const { year, month } = selected.value
  const date = new Date(year, month - 1 + delta, 1)
  yearMonth.value = `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}`
}

function weekdayOf(date: string): number {
  const [year = 0, month = 1, day = 1] = date.split('-').map(Number)
  return new Date(year, month - 1, day).getDay()
}

function shortDate(date: string): string {
  return `${Number(date.slice(5, 7))}/${Number(date.slice(8))}(${WEEKDAYS[weekdayOf(date)]})`
}

function formatDateTime(value: string): string {
  const [date = '', time = ''] = value.split('T')
  return `${Number(date.slice(5, 7))}/${Number(date.slice(8))} ${time.slice(0, 5)}`
}

const leadingBlanks = computed(() => (data.value?.days[0] ? weekdayOf(data.value.days[0].date) : 0))

const openRoundInfo = computed(() => data.value?.rounds.find((round) => round.roundNo === data.value?.openRound) ?? null)

/** 날짜 → 살아 있는 내 신청 */
const activeByDate = computed(() => {
  const map = new Map<string, LeaveRequest>()
  for (const request of data.value?.requests ?? []) {
    if (isActive(request.status)) {
      map.set(request.workDate, request)
    }
  }
  return map
})

const selectedDay = computed<MyLeaveDay | null>(
  () => data.value?.days.find((day) => day.date === selectedDate.value) ?? null,
)

function dayNumberClass(day: MyLeaveDay): string {
  const weekday = weekdayOf(day.date)
  if (day.holidayName || weekday === 0) {
    return 'text-danger'
  }
  return weekday === 6 ? 'text-primary' : ''
}

/** 달력 칸 아래 작은 글씨: 열린 차수가 있으면 남은 TO */
function remainingText(day: MyLeaveDay): string {
  if (data.value?.openRound === null || day.shift === 'OFF' || day.shift === null) {
    return ''
  }
  if (day.quota === null || day.slots === null || day.applicants === null) {
    return 'TO -'
  }
  return `남 ${Math.max(day.slots - day.applicants, 0)}`
}

async function onApply(leaveType: LeaveType) {
  const date = selectedDate.value
  if (!date) {
    return
  }
  busy.value = true
  errorMessage.value = ''
  try {
    await applyLeave(date, leaveType)
    selectedDate.value = null
    noticeMessage.value = `${shortDate(date)} ${leaveTypeLabel[leaveType]}을(를) 신청했습니다. 확정은 마감 후 서열 순으로 정해집니다.`
    await load()
  } catch (error) {
    selectedDate.value = null
    noticeMessage.value = ''
    errorMessage.value = getErrorMessage(error, '신청하지 못했습니다.')
    await load()
  } finally {
    busy.value = false
  }
}

async function onCancel(id: number) {
  const request = data.value?.requests.find((r) => r.id === id)
  busy.value = true
  errorMessage.value = ''
  try {
    await cancelLeave(id)
    selectedDate.value = null
    noticeMessage.value = request ? `${shortDate(request.workDate)} 신청을 취소했습니다.` : '신청을 취소했습니다.'
    await load()
  } catch (error) {
    selectedDate.value = null
    errorMessage.value = getErrorMessage(error, '취소하지 못했습니다.')
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <section>
    <h2 class="mb-4 text-xl font-bold">휴무 신청</h2>

    <div class="mb-3 flex items-center gap-2">
      <button type="button" class="btn" :disabled="loading" @click="moveMonth(-1)">◀</button>
      <input v-model="yearMonth" type="month" class="input w-auto" />
      <button type="button" class="btn" :disabled="loading" @click="moveMonth(1)">▶</button>
    </div>

    <p v-if="errorMessage" class="mb-2 text-danger">{{ errorMessage }}</p>
    <p v-if="noticeMessage" class="mb-2 text-primary">{{ noticeMessage }}</p>
    <p v-if="!data && !errorMessage">불러오는 중...</p>

    <template v-else-if="data">
      <!-- 지금 상태 -->
      <div class="mb-3 rounded-md border border-line bg-surface p-3 text-sm">
        <p v-if="data.seniorityNo === null" class="text-danger">서열이 있는 전속기사만 휴무를 신청할 수 있습니다.</p>
        <template v-else>
          <p v-if="openRoundInfo" class="font-semibold text-primary">
            지금 {{ ROUND_LABEL[openRoundInfo.roundNo] }} 신청 중 · {{ formatDateTime(openRoundInfo.closeAt) }} 마감
          </p>
          <p v-else class="font-semibold text-muted">지금은 신청 받는 차수가 없습니다.</p>
          <p
            v-if="data.openRound !== null && data.blockedRounds.includes(data.openRound)"
            class="mt-1 text-danger"
          >
            이번 차수 신청이 막혀 있습니다. 관리자에게 문의해 주세요.
          </p>
          <div class="mt-2 flex flex-wrap gap-x-4 gap-y-1 text-xs text-muted">
            <span>내 서열 {{ data.seniorityNo }}번</span>
            <span>선택휴무 {{ data.selectCount }}/2</span>
            <span v-if="data.comfortAvailable !== null">
              남은 위로 <strong :class="data.comfortAvailable <= 0 ? 'text-danger' : 'text-ink'">{{ data.comfortAvailable }}</strong>개
            </span>
          </div>
        </template>

        <!-- 차수 일정 -->
        <ul v-if="data.rounds.length" class="mt-2 flex flex-col gap-1 border-t border-line pt-2 text-xs">
          <li v-for="round in data.rounds" :key="round.roundNo" class="flex flex-wrap items-center gap-2">
            <span class="w-24 font-semibold">{{ ROUND_LABEL[round.roundNo] }}</span>
            <span class="text-muted">{{ formatDateTime(round.openAt) }} ~ {{ formatDateTime(round.closeAt) }}</span>
            <span class="rounded px-1.5 py-0.5" :class="roundStateClass[round.state]">{{ roundStateLabel[round.state] }}</span>
          </li>
        </ul>
      </div>

      <!-- 달력: 날짜를 누르면 신청·취소 창 -->
      <div class="grid grid-cols-7 gap-1" :class="{ 'opacity-60': loading }">
        <div
          v-for="(label, index) in WEEKDAYS"
          :key="label"
          class="py-1 text-center text-xs font-semibold"
          :class="index === 0 ? 'text-danger' : index === 6 ? 'text-primary' : 'text-muted'"
        >
          {{ label }}
        </div>
        <div v-for="blank in leadingBlanks" :key="`blank-${blank}`"></div>

        <button
          v-for="day in data.days"
          :key="day.date"
          type="button"
          class="flex min-h-16 cursor-pointer flex-col items-center gap-0.5 rounded-md border bg-surface p-1 text-xs hover:border-primary"
          :class="day.forbidden || day.holidayName ? 'border-rose-300' : 'border-line'"
          @click="selectedDate = day.date"
        >
          <span class="font-semibold" :class="dayNumberClass(day)">{{ Number(day.date.slice(8)) }}</span>
          <span
            v-if="activeByDate.get(day.date)"
            class="w-full rounded py-0.5 text-center"
            :class="leaveCellClass(activeByDate.get(day.date)?.status === 'WON')"
          >
            {{ leaveTypeShortLabel[activeByDate.get(day.date)?.leaveType ?? 'SELECT'] }}
          </span>
          <span v-else-if="day.shift" class="w-full rounded py-0.5 text-center" :class="shiftCellClass[day.shift]">
            {{ shiftShortLabel[day.shift] }}
          </span>
          <span v-else class="text-muted">·</span>
          <span class="text-[10px] text-muted">{{ remainingText(day) }}</span>
        </button>
      </div>
      <p class="mt-2 text-xs text-muted">
        날짜를 누르면 신청·취소할 수 있습니다. 보라색은 내 휴무(진하면 확정, 점선은 신청 중), "남"은 이번 차수 남은 TO 입니다.
        확정은 마감 후 서열 순으로 정해집니다.
      </p>

      <!-- 내 신청 목록 -->
      <h3 class="mt-5 mb-2 font-semibold">내 신청</h3>
      <ul v-if="data.requests.length" class="flex flex-col gap-1">
        <li
          v-for="request in data.requests"
          :key="request.id"
          class="flex items-center justify-between gap-2 rounded-md border border-line bg-surface px-3 py-2 text-sm"
        >
          <button type="button" class="cursor-pointer text-left hover:text-primary" @click="selectedDate = request.workDate">
            {{ shortDate(request.workDate) }} · {{ leaveTypeLabel[request.leaveType] }}
          </button>
          <span class="flex items-center gap-1">
            <span v-if="request.status === 'APPLIED' && request.projectedWin === false" class="text-xs text-danger">밀림</span>
            <span class="rounded px-2 py-0.5 text-xs" :class="leaveStatusClass[request.status]">
              {{ leaveStatusLabel[request.status] }}
            </span>
          </span>
        </li>
      </ul>
      <p v-else class="text-sm text-muted">이 달 신청이 없습니다.</p>

      <LeaveDayModal
        :day="selectedDay"
        :data="data"
        :busy="busy"
        @apply="onApply"
        @cancel="onCancel"
        @close="selectedDate = null"
      />
    </template>
  </section>
</template>
