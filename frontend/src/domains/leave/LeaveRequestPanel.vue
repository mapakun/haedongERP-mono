<!-- 신청 현황: 날짜·차수별 신청 목록, 서열 순 확정 예상, 반려 -->
<script setup lang="ts">
import { computed, ref } from 'vue'
import BaseModal from '@/shared/components/BaseModal.vue'
import { getErrorMessage } from '@/shared/api/error'
import { shiftCellClass, shiftShortLabel } from '@/domains/duty/duty.types'
import { rejectLeaveRequest } from './leave.api'
import {
  isActive,
  leaveStatusClass,
  leaveStatusLabel,
  leaveTypeLabel,
  ROUND_LABEL,
  type LeaveAdmin,
  type LeaveRequest,
} from './leave.types'

const props = defineProps<{
  data: LeaveAdmin
}>()

const emit = defineEmits<{
  changed: [message: string]
  error: [message: string]
}>()

const WEEKDAYS = ['일', '월', '화', '수', '목', '금', '토']

const roundFilter = ref<number | 'all'>('all')
const dateFilter = ref('all')
const activeOnly = ref(true)
const keyword = ref('')

function onKeywordInput(event: Event) {
  // 한글 조합 중에도 바로 걸러지게 (v-model 은 조합이 끝나야 값을 바꾼다)
  keyword.value = (event.target as HTMLInputElement).value
}

/** 날짜 → 차수 → 서열 순 (확정 계산과 같은 순서) */
const filtered = computed(() => {
  const word = keyword.value.trim()
  return props.data.requests
    .filter((r) => roundFilter.value === 'all' || r.roundNo === roundFilter.value)
    .filter((r) => dateFilter.value === 'all' || r.workDate === dateFilter.value)
    .filter((r) => !activeOnly.value || isActive(r.status))
    .filter((r) => !word || r.employeeName.includes(word) || String(r.seniorityNo) === word)
    .slice()
    .sort(
      (a, b) =>
        a.workDate.localeCompare(b.workDate) ||
        a.roundNo - b.roundNo ||
        (a.seniorityNo ?? 99999) - (b.seniorityNo ?? 99999) ||
        a.id - b.id,
    )
})

/** 신청이 있는 날짜 (날짜 고르기용) */
const requestDates = computed(() => [...new Set(props.data.requests.map((r) => r.workDate))].sort())

const quotaByDate = computed(() => new Map(props.data.days.map((day) => [day.date, day.quota])))

function dateLabel(date: string): string {
  const [year = 0, month = 1, day = 1] = date.split('-').map(Number)
  return `${month}/${day}(${WEEKDAYS[new Date(year, month - 1, day).getDay()]})`
}

function projectedText(request: LeaveRequest): string {
  if (request.status !== 'APPLIED') {
    return ''
  }
  if (!request.consumesQuota) {
    return 'TO 무관'
  }
  return request.projectedWin ? '들어감' : '밀림'
}

function comfortText(request: LeaveRequest): string {
  if (request.leaveType !== 'COMFORT' || !isActive(request.status)) {
    return ''
  }
  return request.comfortRecorded ? '기록됨' : '미기록'
}

// ===== 반려 =====

const rejectTarget = ref<LeaveRequest | null>(null)
const rejectMemo = ref('')
const busy = ref(false)

function openReject(request: LeaveRequest) {
  rejectTarget.value = request
  rejectMemo.value = ''
}

async function onReject() {
  const target = rejectTarget.value
  if (!target) {
    return
  }
  busy.value = true
  try {
    await rejectLeaveRequest(target.id, rejectMemo.value.trim() || null)
    rejectTarget.value = null
    emit('changed', `${target.employeeName} ${dateLabel(target.workDate)} ${leaveTypeLabel[target.leaveType]}을(를) 반려했습니다.`)
  } catch (error) {
    emit('error', getErrorMessage(error, '반려하지 못했습니다.'))
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <div>
    <div class="mb-3 flex flex-wrap items-center gap-2 text-sm">
      <select v-model="roundFilter" class="input w-auto">
        <option value="all">전체 차수</option>
        <option v-for="roundNo in [0, 1, 2, 3]" :key="roundNo" :value="roundNo">{{ ROUND_LABEL[roundNo] }}</option>
      </select>
      <select v-model="dateFilter" class="input w-auto">
        <option value="all">전체 날짜</option>
        <option v-for="date in requestDates" :key="date" :value="date">
          {{ dateLabel(date) }} · TO {{ quotaByDate.get(date) ?? '미입력' }}
        </option>
      </select>
      <input
        :value="keyword"
        type="search"
        placeholder="이름 또는 서열"
        class="input w-40"
        @input="onKeywordInput"
      />
      <label class="flex items-center gap-1">
        <input v-model="activeOnly" type="checkbox" class="size-4" />
        신청·확정만
      </label>
      <span class="ml-auto text-xs text-muted">{{ filtered.length }}건</span>
    </div>

    <div class="overflow-x-auto rounded-md border border-line bg-surface">
      <table class="data-table text-sm">
        <thead>
        <tr>
          <th>날짜</th>
          <th>TO</th>
          <th>종류</th>
          <th>서열</th>
          <th>기사</th>
          <th>원래</th>
          <th>상태</th>
          <th>확정 예상</th>
          <th>위로 기록</th>
          <th>메모</th>
          <th></th>
        </tr>
        </thead>
        <tbody>
        <tr v-for="request in filtered" :key="request.id">
          <td>{{ dateLabel(request.workDate) }}</td>
          <td>{{ quotaByDate.get(request.workDate) ?? '-' }}</td>
          <td>{{ leaveTypeLabel[request.leaveType] }}</td>
          <td>{{ request.seniorityNo ?? '-' }}</td>
          <td class="font-semibold">{{ request.employeeName }}</td>
          <td>
            <span class="rounded px-1.5 py-0.5 text-xs" :class="shiftCellClass[request.baseShift]">
              {{ shiftShortLabel[request.baseShift] }}
            </span>
          </td>
          <td>
            <span class="rounded px-2 py-0.5 text-xs" :class="leaveStatusClass[request.status]">
              {{ leaveStatusLabel[request.status] }}
            </span>
          </td>
          <td :class="request.projectedWin === false ? 'text-danger' : 'text-muted'">{{ projectedText(request) }}</td>
          <td :class="request.comfortRecorded ? 'text-muted' : 'text-danger'">{{ comfortText(request) }}</td>
          <td class="max-w-48 truncate text-left" :title="request.memo ?? ''">{{ request.memo ?? '' }}</td>
          <td>
            <button
              v-if="isActive(request.status)"
              type="button"
              class="btn btn-danger px-2 py-1"
              :disabled="busy"
              @click="openReject(request)"
            >
              반려
            </button>
          </td>
        </tr>
        <tr v-if="filtered.length === 0">
          <td colspan="11" class="text-muted">신청이 없습니다.</td>
        </tr>
        </tbody>
      </table>
    </div>
    <p class="mt-2 text-xs text-muted">
      같은 날·같은 차수 안에서는 서열 순으로 정렬됩니다. "밀림"은 지금 확정하면 TO 밖이라 탈락할 신청입니다.
      "위로 기록"이 미기록이면 위로휴가 메뉴에 같은 날짜로 사용 기록을 넣어 주세요.
    </p>

    <BaseModal :open="rejectTarget !== null" title="휴무 반려" @close="rejectTarget = null">
      <template v-if="rejectTarget">
        <p class="mb-3 text-sm">
          <strong>{{ rejectTarget.employeeName }}</strong> · {{ dateLabel(rejectTarget.workDate) }} ·
          {{ leaveTypeLabel[rejectTarget.leaveType] }} ({{ leaveStatusLabel[rejectTarget.status] }})
        </p>
        <label class="flex flex-col gap-1">
          <span class="text-sm font-semibold">반려 사유 (선택)</span>
          <input v-model="rejectMemo" type="text" maxlength="200" class="input" />
        </label>
        <p class="mt-3 text-xs text-danger">반려하면 근무표에서 바로 사라지고 되돌릴 수 없습니다. 그 자리(TO)는 비게 됩니다.</p>
      </template>
      <template #footer>
        <button type="button" class="btn" @click="rejectTarget = null">취소</button>
        <button type="button" class="btn btn-danger" :disabled="busy" @click="onReject">
          {{ busy ? '처리 중...' : '반려' }}
        </button>
      </template>
    </BaseModal>
  </div>
</template>
