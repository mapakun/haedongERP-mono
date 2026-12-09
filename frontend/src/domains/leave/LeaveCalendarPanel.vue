<!-- 날짜별 TO 입력, 공휴일·금지일 관리 (달력) -->
<script setup lang="ts">
import { computed, ref } from 'vue'
import { getErrorMessage } from '@/shared/api/error'
import {
  addLeaveForbidden,
  createHoliday,
  deleteHoliday,
  deleteLeaveForbidden,
  saveLeaveQuotas,
} from './leave.api'
import { isActive, type LeaveAdmin, type LeaveDay, type QuotaSaveItem } from './leave.types'

const props = defineProps<{
  data: LeaveAdmin
}>()

const emit = defineEmits<{
  changed: [message: string]
  error: [message: string]
}>()

const WEEKDAYS = ['일', '월', '화', '수', '목', '금', '토']

/**
 * 날짜 → 입력 중인 TO (빈 문자열 = 미입력).
 * type="number" 입력칸은 v-model 이 숫자로 바꿔 넣으므로 문자열·숫자 둘 다 올 수 있다 → text() 로 맞춘다
 */
const quotaInputs = ref<Record<string, string | number>>(
  Object.fromEntries(props.data.days.map((day) => [day.date, day.quota === null ? '' : String(day.quota)])),
)
const original = Object.fromEntries(props.data.days.map((day) => [day.date, day.quota === null ? '' : String(day.quota)]))

const busy = ref(false)

function text(value: string | number | undefined): string {
  return String(value ?? '').trim()
}

const changedDates = computed(() =>
  props.data.days.filter((day) => text(quotaInputs.value[day.date]) !== original[day.date]).map((d) => d.date),
)
const dirty = computed(() => changedDates.value.length > 0)

function weekdayOf(date: string): number {
  const [year = 0, month = 1, day = 1] = date.split('-').map(Number)
  return new Date(year, month - 1, day).getDay()
}

/** 달력 앞쪽 빈칸 수 (1일의 요일) */
const leadingBlanks = computed(() => (props.data.days[0] ? weekdayOf(props.data.days[0].date) : 0))

/** 날짜별 인원: 사전휴무 / TO 차지 확정 / TO 차지 신청 중 */
const countsByDate = computed(() => {
  const map = new Map<string, { pre: number; won: number; applied: number }>()
  for (const request of props.data.requests) {
    if (!isActive(request.status)) {
      continue
    }
    const count = map.get(request.workDate) ?? { pre: 0, won: 0, applied: 0 }
    if (request.leaveType === 'PRE') {
      count.pre++
    } else if (request.consumesQuota) {
      if (request.status === 'WON') {
        count.won++
      } else {
        count.applied++
      }
    }
    map.set(request.workDate, count)
  }
  return map
})

function dayClass(day: LeaveDay): string {
  const weekday = weekdayOf(day.date)
  if (day.holidayName || weekday === 0) {
    return 'text-danger'
  }
  return weekday === 6 ? 'text-primary' : ''
}

// ===== 일괄 채우기 =====

const bulkWeekday = ref<string | number>('')
const bulkSaturday = ref<string | number>('')
const bulkHoliday = ref<string | number>('')

/** 평일 / 토요일 / 일요일·공휴일 칸을 한꺼번에 채운다 (저장은 따로) */
function fillBulk() {
  for (const day of props.data.days) {
    const weekday = weekdayOf(day.date)
    const value = day.holidayName || weekday === 0 ? bulkHoliday.value : weekday === 6 ? bulkSaturday.value : bulkWeekday.value
    if (text(value) !== '') {
      quotaInputs.value[day.date] = text(value)
    }
  }
}

async function onSaveQuotas() {
  const items: QuotaSaveItem[] = []
  for (const date of changedDates.value) {
    const value = text(quotaInputs.value[date])
    const quota = value === '' ? null : Number(value)
    if (quota !== null && (!Number.isInteger(quota) || quota < 0 || quota > 999)) {
      emit('error', `${Number(date.slice(8))}일 TO 는 0~999 사이 정수로 입력해 주세요.`)
      return
    }
    items.push({ workDate: date, quota })
  }
  busy.value = true
  try {
    await saveLeaveQuotas(props.data.year, props.data.month, items)
    emit('changed', `TO ${items.length}일을 저장했습니다.`)
  } catch (error) {
    emit('error', getErrorMessage(error, 'TO 를 저장하지 못했습니다.'))
  } finally {
    busy.value = false
  }
}

// ===== 공휴일·금지일 (누르면 바로 저장) =====

const holidayDate = ref('')
const holidayName = ref('')
const forbiddenMemo = ref('')

async function run(action: () => Promise<void>, success: string, failure: string) {
  busy.value = true
  try {
    await action()
    emit('changed', success)
  } catch (error) {
    emit('error', getErrorMessage(error, failure))
  } finally {
    busy.value = false
  }
}

function onAddHoliday() {
  if (!holidayDate.value || !holidayName.value.trim()) {
    emit('error', '공휴일 날짜와 이름을 입력해 주세요.')
    return
  }
  const date = holidayDate.value
  run(() => createHoliday(date, holidayName.value.trim()), `${date} 공휴일을 등록했습니다.`, '공휴일을 등록하지 못했습니다.')
}

function onDeleteHoliday(day: LeaveDay) {
  run(() => deleteHoliday(day.date), `${day.date} 공휴일을 지웠습니다.`, '공휴일을 지우지 못했습니다.')
}

function onToggleForbidden(day: LeaveDay) {
  if (day.forbidden) {
    run(() => deleteLeaveForbidden(day.date), `${day.date} 금지일을 풀었습니다.`, '금지일을 풀지 못했습니다.')
  } else {
    const memo = forbiddenMemo.value.trim() || null
    run(() => addLeaveForbidden(day.date, memo), `${day.date}을 금지일로 정했습니다.`, '금지일을 정하지 못했습니다.')
  }
}
</script>

<template>
  <div>
    <!-- 일괄 채우기 -->
    <div class="mb-3 flex flex-wrap items-end gap-2 rounded-md border border-line bg-surface p-3 text-sm">
      <label class="flex flex-col gap-1">
        <span class="text-xs text-muted">평일 TO</span>
        <input v-model="bulkWeekday" type="number" min="0" class="input w-20" />
      </label>
      <label class="flex flex-col gap-1">
        <span class="text-xs text-primary">토요일 TO</span>
        <input v-model="bulkSaturday" type="number" min="0" class="input w-20" />
      </label>
      <label class="flex flex-col gap-1">
        <span class="text-xs text-danger">일요일·공휴일 TO</span>
        <input v-model="bulkHoliday" type="number" min="0" class="input w-20" />
      </label>
      <button type="button" class="btn" @click="fillBulk">달력에 채우기</button>
      <div class="ml-auto flex items-center gap-2">
        <span v-if="dirty" class="text-xs text-danger">저장하지 않은 TO {{ changedDates.length }}일</span>
        <button type="button" class="btn btn-primary" :disabled="busy || !dirty" @click="onSaveQuotas">TO 저장</button>
      </div>
    </div>

    <!-- 달력 -->
    <div class="overflow-x-auto">
      <div class="grid min-w-[760px] grid-cols-7 gap-1">
        <div
          v-for="(label, index) in WEEKDAYS"
          :key="label"
          class="py-1 text-center text-xs font-semibold"
          :class="index === 0 ? 'text-danger' : index === 6 ? 'text-primary' : 'text-muted'"
        >
          {{ label }}
        </div>
        <div v-for="blank in leadingBlanks" :key="`blank-${blank}`"></div>

        <div
          v-for="day in data.days"
          :key="day.date"
          class="flex min-h-28 flex-col gap-1 rounded-md border bg-surface p-1.5 text-xs"
          :class="day.forbidden ? 'border-danger' : 'border-line'"
        >
          <div class="flex items-center justify-between gap-1">
            <span class="text-sm font-semibold" :class="dayClass(day)">{{ Number(day.date.slice(8)) }}</span>
            <button
              type="button"
              class="cursor-pointer rounded px-1.5 py-0.5 disabled:cursor-default disabled:opacity-50"
              :class="day.forbidden ? 'bg-danger text-white' : 'bg-canvas text-muted hover:text-ink'"
              :disabled="busy || dirty"
              :title="day.forbidden ? '눌러서 금지일 풀기' : '눌러서 금지일로 정하기 (위로·연차 불가)'"
              @click="onToggleForbidden(day)"
            >
              금지
            </button>
          </div>

          <div v-if="day.holidayName" class="flex items-center gap-1 text-danger">
            <span class="truncate">{{ day.holidayName }}</span>
            <button
              type="button"
              class="cursor-pointer text-muted hover:text-danger disabled:cursor-default"
              :disabled="busy || dirty"
              aria-label="공휴일 지우기"
              title="공휴일 지우기"
              @click="onDeleteHoliday(day)"
            >
              ×
            </button>
          </div>
          <div v-if="day.forbidden && day.forbiddenMemo" class="truncate text-danger">{{ day.forbiddenMemo }}</div>

          <label class="mt-auto flex items-center gap-1">
            <span class="text-muted">TO</span>
            <input
              v-model="quotaInputs[day.date]"
              type="number"
              min="0"
              class="w-full rounded border px-1 py-0.5 text-right outline-none focus:border-primary"
              :class="text(quotaInputs[day.date]) !== original[day.date] ? 'border-danger' : 'border-line'"
              :aria-label="`${day.date} TO`"
            />
          </label>
          <div class="text-muted">
            사전 {{ countsByDate.get(day.date)?.pre ?? 0 }} · 확정 {{ countsByDate.get(day.date)?.won ?? 0 }} · 신청
            {{ countsByDate.get(day.date)?.applied ?? 0 }}
          </div>
        </div>
      </div>
    </div>

    <p class="mt-2 text-xs text-muted">
      TO 를 비워 둔 날은 근무일 신청을 받지 않습니다. 사전휴무는 TO 에 포함되지 않으니 빼고 입력해 주세요.
      "확정"·"신청"은 TO 를 차지하는 휴무만 셉니다(원래 "휴"인 날의 위로·연차 제외).
    </p>

    <!-- 공휴일·금지일 -->
    <div class="mt-4 grid gap-3 md:grid-cols-2">
      <div class="rounded-md border border-line bg-surface p-3">
        <h3 class="mb-2 text-sm font-semibold">공휴일 등록</h3>
        <div class="flex flex-wrap items-center gap-2">
          <input v-model="holidayDate" type="date" class="input w-auto" />
          <input v-model="holidayName" type="text" maxlength="50" placeholder="이름 (예: 성탄절)" class="input w-40" />
          <button type="button" class="btn" :disabled="busy || dirty" @click="onAddHoliday">등록</button>
        </div>
        <p class="mt-2 text-xs text-muted">공휴일에는 위로·연차를 넣을 수 없습니다. 다른 화면(시간표 등)에서도 같이 씁니다.</p>
      </div>
      <div class="rounded-md border border-line bg-surface p-3">
        <h3 class="mb-2 text-sm font-semibold">금지일 메모</h3>
        <input v-model="forbiddenMemo" type="text" maxlength="100" placeholder="새로 정하는 금지일에 붙일 메모 (선택)" class="input" />
        <p class="mt-2 text-xs text-muted">달력의 "금지"를 누르면 바로 정해지고, 한 번 더 누르면 풀립니다.</p>
      </div>
    </div>
    <p v-if="dirty" class="mt-2 text-xs text-danger">공휴일·금지일을 바꾸려면 먼저 TO 를 저장해 주세요.</p>
  </div>
</template>
