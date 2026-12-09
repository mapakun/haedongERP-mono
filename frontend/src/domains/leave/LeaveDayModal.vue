<!-- 기사 신청 화면에서 날짜를 눌렀을 때: 그날 정보, 내 신청, 신청·취소 버튼 -->
<script setup lang="ts">
import { computed } from 'vue'
import BaseModal from '@/shared/components/BaseModal.vue'
import { shiftCellClass, shiftLabel } from '@/domains/duty/duty.types'
import {
  isActive,
  leaveStatusClass,
  leaveStatusLabel,
  leaveTypeLabel,
  ROUND_LABEL,
  ROUND_TYPES,
  type LeaveType,
  type MyLeave,
  type MyLeaveDay,
} from './leave.types'

const props = defineProps<{
  day: MyLeaveDay | null
  data: MyLeave
  busy: boolean
}>()

const emit = defineEmits<{
  apply: [leaveType: LeaveType]
  cancel: [id: number]
  close: []
}>()

const WEEKDAYS = ['일', '월', '화', '수', '목', '금', '토']

const title = computed(() => {
  if (!props.day) {
    return ''
  }
  const [year = 0, month = 1, date = 1] = props.day.date.split('-').map(Number)
  return `${month}월 ${date}일 (${WEEKDAYS[new Date(year, month - 1, date).getDay()]})`
})

/** 이 날의 내 신청 (살아 있는 것 우선, 없으면 가장 최근 것) */
const myRequest = computed(() => {
  const mine = props.data.requests.filter((r) => r.workDate === props.day?.date)
  return mine.find((r) => isActive(r.status)) ?? mine[mine.length - 1] ?? null
})

const activeRequest = computed(() => (myRequest.value && isActive(myRequest.value.status) ? myRequest.value : null))

/** 취소 가능: 확정 전이고, 그 차수가 지금 열려 있을 때 */
const canCancel = computed(
  () => activeRequest.value?.status === 'APPLIED' && activeRequest.value.roundNo === props.data.openRound,
)

/** 원래 근무가 "휴"가 아니면 TO 를 차지한다 */
const usesQuota = computed(() => props.day?.shift !== 'OFF')

/** 남은 TO (이번 차수 자리 − 신청자) */
const remaining = computed(() => {
  const { slots, applicants } = props.day ?? {}
  return slots === null || slots === undefined || applicants === null || applicants === undefined
    ? null
    : slots - applicants
})

/**
 * 종류별로 신청할 수 없는 이유 (없으면 빈 문자열 = 신청 가능).
 * 화면에서 미리 알려주는 용도이고, 최종 판단은 서버가 다시 한다.
 */
function blockReason(type: LeaveType): string {
  const day = props.day
  const data = props.data
  if (!day || data.openRound === null) {
    return '지금은 신청 기간이 아닙니다.'
  }
  if (data.seniorityNo === null) {
    return '서열이 있는 전속기사만 신청할 수 있습니다.'
  }
  if (data.blockedRounds.includes(data.openRound)) {
    return '이번 차수 신청이 막혀 있습니다. 관리자에게 문의해 주세요.'
  }
  if (day.shift === null) {
    return '근무표가 설정되지 않은 날입니다.'
  }
  if (activeRequest.value) {
    return '이미 휴무를 신청한 날입니다.'
  }
  const holidayOrForbidden = Boolean(day.holidayName) || day.forbidden
  switch (type) {
    case 'SELECT': {
      if (day.shift === 'OFF') {
        return '원래 휴무인 날에는 선택휴무를 넣을 수 없습니다.'
      }
      if (data.selectCount >= 2) {
        return '선택휴무는 한 달에 2개까지입니다.'
      }
      const hasAfternoon = data.requests.some(
        (r) => r.leaveType === 'SELECT' && isActive(r.status) && r.baseShift === 'AFTERNOON',
      )
      if (day.shift === 'AFTERNOON' && hasAfternoon) {
        return '오후 근무 두 날은 함께 선택휴무로 넣을 수 없습니다.'
      }
      break
    }
    case 'COMFORT':
      if (holidayOrForbidden) {
        return day.holidayName ? '공휴일에는 위로휴무를 넣을 수 없습니다.' : '위로·연차 금지일입니다.'
      }
      if (data.comfortAvailable === null) {
        return '위로휴가 대상자가 아닙니다.'
      }
      if (data.comfortAvailable <= 0) {
        return '남은 위로휴가가 없습니다.'
      }
      break
    case 'ANNUAL':
      if (holidayOrForbidden) {
        return day.holidayName ? '공휴일에는 연차를 넣을 수 없습니다.' : '위로·연차 금지일입니다.'
      }
      break
    case 'ABSENCE':
      if (day.shift === 'OFF') {
        return '원래 휴무인 날에는 결근을 넣을 수 없습니다.'
      }
      break
    case 'PRE':
      return '사전휴무는 관리자가 넣습니다.'
  }
  if (day.shift !== 'OFF') {
    if (day.quota === null) {
      return '이 날은 TO 가 정해지지 않아 신청할 수 없습니다.'
    }
    if (day.canEnter === false) {
      return '서열상 이 날은 들어갈 수 없습니다.'
    }
  }
  return ''
}

const types = computed<LeaveType[]>(() => (props.data.openRound ? (ROUND_TYPES[props.data.openRound] ?? []) : []))
</script>

<template>
  <BaseModal :open="day !== null" :title="title" @close="emit('close')">
    <template v-if="day">
      <!-- 그날 정보 -->
      <div class="mb-3 flex flex-wrap items-center gap-2 text-sm">
        <span v-if="day.shift" class="rounded px-2 py-0.5" :class="shiftCellClass[day.shift]">
          원래 {{ shiftLabel[day.shift] }}
        </span>
        <span v-else class="rounded bg-canvas px-2 py-0.5 text-muted">근무 미설정</span>
        <span v-if="day.holidayName" class="rounded bg-rose-100 px-2 py-0.5 text-rose-700">{{ day.holidayName }}</span>
        <span v-if="day.forbidden" class="rounded bg-rose-100 px-2 py-0.5 text-rose-700">위로·연차 금지일</span>
      </div>

      <dl v-if="data.openRound !== null && usesQuota" class="mb-3 grid grid-cols-2 gap-2 text-sm">
        <div class="rounded bg-canvas p-2">
          <dt class="text-xs text-muted">이번 차수 자리</dt>
          <dd class="font-semibold">{{ day.slots ?? 'TO 미정' }}</dd>
        </div>
        <div class="rounded bg-canvas p-2">
          <dt class="text-xs text-muted">남은 TO</dt>
          <dd class="font-semibold" :class="{ 'text-danger': remaining !== null && remaining <= 0 }">
            {{ remaining === null ? '-' : Math.max(remaining, 0) }}
            <span v-if="remaining !== null && remaining < 0" class="text-xs font-normal">({{ -remaining }}명 초과)</span>
          </dd>
        </div>
        <div class="rounded bg-canvas p-2">
          <dt class="text-xs text-muted">신청자</dt>
          <dd class="font-semibold">{{ day.applicants ?? 0 }}명</dd>
        </div>
        <div class="rounded bg-canvas p-2">
          <dt class="text-xs text-muted">내 서열 순위</dt>
          <dd class="font-semibold" :class="{ 'text-danger': day.canEnter === false }">
            {{ day.myRank ?? '-' }}위
            <span class="text-xs font-normal">{{ day.canEnter ? '(들어감)' : '(밀림)' }}</span>
          </dd>
        </div>
      </dl>
      <p v-else-if="data.openRound !== null" class="mb-3 text-sm text-muted">
        원래 휴무인 날이라 TO 와 상관없이 위로·연차를 넣을 수 있습니다 (유급 처리용).
      </p>

      <!-- 내 신청 -->
      <div v-if="myRequest" class="mb-3 rounded-md border border-line p-3 text-sm">
        <div class="flex items-center justify-between gap-2">
          <span>
            {{ ROUND_LABEL[myRequest.roundNo] }} · <strong>{{ leaveTypeLabel[myRequest.leaveType] }}</strong>
          </span>
          <span class="rounded px-2 py-0.5 text-xs" :class="leaveStatusClass[myRequest.status]">
            {{ leaveStatusLabel[myRequest.status] }}
          </span>
        </div>
        <p v-if="myRequest.status === 'APPLIED' && myRequest.projectedWin === false" class="mt-1 text-xs text-danger">
          지금은 서열에서 밀려 있습니다. 마감 전에 다른 날로 바꾸는 것을 고려해 주세요.
        </p>
        <p v-if="myRequest.memo && myRequest.status === 'REJECTED'" class="mt-1 text-xs text-muted">
          반려 사유: {{ myRequest.memo }}
        </p>
        <button
          v-if="canCancel && activeRequest"
          type="button"
          class="btn btn-danger mt-2 w-full"
          :disabled="busy"
          @click="emit('cancel', activeRequest.id)"
        >
          신청 취소
        </button>
      </div>

      <!-- 신청 버튼 -->
      <div v-if="!activeRequest" class="flex flex-col gap-2">
        <p v-if="types.length === 0" class="text-sm text-muted">지금은 신청 기간이 아닙니다.</p>
        <div v-for="type in types" :key="type">
          <button
            type="button"
            class="btn w-full"
            :class="blockReason(type) ? '' : 'btn-primary'"
            :disabled="busy || Boolean(blockReason(type))"
            @click="emit('apply', type)"
          >
            {{ leaveTypeLabel[type] }} 신청
          </button>
          <p v-if="blockReason(type)" class="mt-1 text-xs text-danger">{{ blockReason(type) }}</p>
        </div>
      </div>
    </template>
  </BaseModal>
</template>
