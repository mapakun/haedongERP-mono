<!-- 사전휴무: 관리자가 특정 날짜(또는 기간)를 미리 빼 주는 휴무. 바로 확정되고 TO 를 차지하지 않는다 -->
<script setup lang="ts">
import { computed, ref } from 'vue'
import { getErrorMessage } from '@/shared/api/error'
import type { DutyDriver } from '@/domains/duty/duty.types'
import DriverPickerModal, { type PickerTarget } from '@/domains/routeroster/DriverPickerModal.vue'
import { createPreLeaves, rejectLeaveRequest } from './leave.api'
import type { LeaveAdmin, LeaveRequest } from './leave.types'

const props = defineProps<{
  data: LeaveAdmin
  drivers: DutyDriver[]
}>()

const emit = defineEmits<{
  changed: [message: string]
  error: [message: string]
}>()

const monthPrefix = computed(() => `${props.data.year}-${String(props.data.month).padStart(2, '0')}`)
const firstDate = computed(() => `${monthPrefix.value}-01`)
const lastDate = computed(() => `${monthPrefix.value}-${String(props.data.lastDay).padStart(2, '0')}`)

const employeeName = ref('')
const fromDate = ref(firstDate.value)
const toDate = ref(lastDate.value)
const memo = ref('')
const busy = ref(false)

const pickerTarget = ref<PickerTarget | null>(null)
const EMPTY = new Map<string, string>()

function onPick(name: string | null) {
  pickerTarget.value = null
  if (name) {
    employeeName.value = name
  }
}

function datesBetween(from: string, to: string): string[] {
  const result: string[] = []
  const start = Number(from.slice(8))
  const end = Number(to.slice(8))
  for (let day = start; day <= end; day++) {
    result.push(`${monthPrefix.value}-${String(day).padStart(2, '0')}`)
  }
  return result
}

function shortDate(date: string): string {
  return `${Number(date.slice(5, 7))}/${Number(date.slice(8))}`
}

async function onSubmit() {
  if (!employeeName.value) {
    emit('error', '기사를 골라 주세요.')
    return
  }
  if (!fromDate.value.startsWith(monthPrefix.value) || !toDate.value.startsWith(monthPrefix.value)) {
    emit('error', '이 달 안의 날짜로 골라 주세요.')
    return
  }
  if (fromDate.value > toDate.value) {
    emit('error', '시작일이 종료일보다 늦습니다.')
    return
  }
  busy.value = true
  try {
    const result = await createPreLeaves(
      props.data.year,
      props.data.month,
      employeeName.value,
      datesBetween(fromDate.value, toDate.value),
      memo.value.trim() || null,
    )
    const skipped = result.skippedOffDates.length
      ? ` (원래 휴무라 건너뛴 날: ${result.skippedOffDates.map(shortDate).join(', ')})`
      : ''
    emit('changed', `${employeeName.value} 사전휴무 ${result.created}일을 넣었습니다.${skipped}`)
  } catch (error) {
    emit('error', getErrorMessage(error, '사전휴무를 넣지 못했습니다.'))
  } finally {
    busy.value = false
  }
}

/** 기사별로 묶은 사전휴무 (살아 있는 것만) */
const preByEmployee = computed(() => {
  const map = new Map<string, LeaveRequest[]>()
  for (const request of props.data.requests) {
    if (request.leaveType === 'PRE' && request.status === 'WON') {
      map.set(request.employeeName, [...(map.get(request.employeeName) ?? []), request])
    }
  }
  return [...map.entries()]
    .map(([name, requests]) => ({ name, seniorityNo: requests[0]?.seniorityNo ?? null, requests }))
    .sort((a, b) => (a.seniorityNo ?? 99999) - (b.seniorityNo ?? 99999))
})

async function onCancel(request: LeaveRequest) {
  busy.value = true
  try {
    await rejectLeaveRequest(request.id, '사전휴무 취소')
    emit('changed', `${request.employeeName} ${shortDate(request.workDate)} 사전휴무를 취소했습니다.`)
  } catch (error) {
    emit('error', getErrorMessage(error, '사전휴무를 취소하지 못했습니다.'))
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <div>
    <div class="mb-4 rounded-md border border-line bg-surface p-3">
      <h3 class="mb-2 text-sm font-semibold">사전휴무 넣기</h3>
      <div class="flex flex-wrap items-end gap-2">
        <label class="flex flex-col gap-1">
          <span class="text-xs text-muted">기사</span>
          <button
            type="button"
            class="input min-w-36 cursor-pointer text-left"
            :class="{ 'text-muted': !employeeName }"
            @click="pickerTarget = { label: '사전휴무', currentName: null }"
          >
            {{ employeeName || '눌러서 고르기' }}
          </button>
        </label>
        <label class="flex flex-col gap-1">
          <span class="text-xs text-muted">시작일</span>
          <input v-model="fromDate" type="date" :min="firstDate" :max="lastDate" class="input w-auto" />
        </label>
        <label class="flex flex-col gap-1">
          <span class="text-xs text-muted">종료일</span>
          <input v-model="toDate" type="date" :min="firstDate" :max="lastDate" class="input w-auto" />
        </label>
        <label class="flex flex-1 flex-col gap-1">
          <span class="text-xs text-muted">메모 (선택)</span>
          <input v-model="memo" type="text" maxlength="200" placeholder="예: 병가, 교육" class="input min-w-40" />
        </label>
        <button type="button" class="btn btn-primary" :disabled="busy" @click="onSubmit">넣기</button>
      </div>
      <p class="mt-2 text-xs text-muted">
        하루만 넣으려면 시작일과 종료일을 같게 하세요. 기간 안에서 원래 "휴"인 날은 자동으로 건너뜁니다.
        사전휴무는 바로 확정되고 TO 에 포함되지 않습니다.
      </p>
    </div>

    <h3 class="mb-2 text-sm font-semibold">이 달 사전휴무</h3>
    <div class="overflow-x-auto rounded-md border border-line bg-surface">
      <table class="data-table text-sm">
        <thead>
        <tr>
          <th>서열</th>
          <th>기사</th>
          <th>일수</th>
          <th class="text-left!">날짜 (× 를 누르면 그날 취소)</th>
        </tr>
        </thead>
        <tbody>
        <tr v-for="group in preByEmployee" :key="group.name">
          <td>{{ group.seniorityNo ?? '-' }}</td>
          <td class="font-semibold">{{ group.name }}</td>
          <td>{{ group.requests.length }}</td>
          <td class="text-left whitespace-normal!">
            <span
              v-for="request in group.requests"
              :key="request.id"
              class="mr-1 mb-1 inline-flex items-center gap-1 rounded bg-violet-100 px-2 py-0.5 text-xs text-violet-800"
              :title="request.memo ?? ''"
            >
              {{ shortDate(request.workDate) }}
              <button
                type="button"
                class="cursor-pointer hover:text-danger disabled:cursor-default"
                :disabled="busy"
                :aria-label="`${shortDate(request.workDate)} 사전휴무 취소`"
                @click="onCancel(request)"
              >
                ×
              </button>
            </span>
          </td>
        </tr>
        <tr v-if="preByEmployee.length === 0">
          <td colspan="4" class="text-muted">사전휴무가 없습니다.</td>
        </tr>
        </tbody>
      </table>
    </div>

    <DriverPickerModal
      :target="pickerTarget"
      :drivers="drivers"
      :elsewhere="EMPTY"
      :same-route="EMPTY"
      @pick="onPick"
      @close="pickerTarget = null"
    />
  </div>
</template>
