<!-- 차수별 신청 일정(오픈·마감)과 차수 확정 -->
<script setup lang="ts">
import { computed, ref } from 'vue'
import { getErrorMessage } from '@/shared/api/error'
import { confirmLeaveRound, saveLeaveRounds } from './leave.api'
import {
  roundStateClass,
  roundStateLabel,
  ROUND_LABEL,
  type LeaveAdmin,
  type RoundSaveItem,
} from './leave.types'

const props = defineProps<{
  data: LeaveAdmin
}>()

const emit = defineEmits<{
  changed: [message: string]
  error: [message: string]
}>()

const ROUND_NOS = [1, 2, 3]

interface RoundForm {
  roundNo: number
  enabled: boolean
  /** 'YYYY-MM-DDTHH:mm' (datetime-local 입력 형식, 한국 시간) */
  openAt: string
  closeAt: string
}

const forms = ref<RoundForm[]>(
  ROUND_NOS.map((roundNo) => {
    const round = props.data.rounds.find((item) => item.roundNo === roundNo)
    return {
      roundNo,
      enabled: Boolean(round),
      openAt: round ? round.openAt.slice(0, 16) : '',
      closeAt: round ? round.closeAt.slice(0, 16) : '',
    }
  }),
)

const saving = ref(false)
/** 확정 확인 중인 차수 (두 번 눌러야 확정 — 되돌릴 수 없으므로) */
const confirmingRound = ref<number | null>(null)

function roundOf(roundNo: number) {
  return props.data.rounds.find((item) => item.roundNo === roundNo)
}

/** 차수별 신청 수: 신청 중 / 확정 예상 / 밀림 예상 */
const counts = computed(() => {
  const result = new Map<number, { applied: number; win: number; lose: number }>()
  for (const roundNo of ROUND_NOS) {
    const applied = props.data.requests.filter((r) => r.roundNo === roundNo && r.status === 'APPLIED')
    result.set(roundNo, {
      applied: applied.length,
      win: applied.filter((r) => r.projectedWin).length,
      lose: applied.filter((r) => r.projectedWin === false).length,
    })
  }
  return result
})

function stateClass(roundNo: number): string {
  const round = roundOf(roundNo)
  return round ? roundStateClass[round.state] : 'text-muted'
}

function stateText(roundNo: number): string {
  const round = roundOf(roundNo)
  return round ? roundStateLabel[round.state] : '저장 전'
}

function confirmedText(roundNo: number): string {
  const round = roundOf(roundNo)
  if (!round?.confirmedAt) {
    return ''
  }
  return `${round.confirmedAt.slice(0, 16).replace('T', ' ')} ${round.confirmedByName ?? ''}`.trim()
}

function countText(roundNo: number): string {
  const count = counts.value.get(roundNo)
  if (!count?.applied) {
    return '-'
  }
  return `${count.applied}건 (예상 확정 ${count.win} · 밀림 ${count.lose})`
}

async function onSave() {
  const items: RoundSaveItem[] = []
  for (const form of forms.value) {
    if (!form.enabled) {
      continue
    }
    if (!form.openAt || !form.closeAt) {
      emit('error', `${form.roundNo}차 오픈·마감 일시를 모두 입력해 주세요.`)
      return
    }
    items.push({ roundNo: form.roundNo, openAt: form.openAt, closeAt: form.closeAt })
  }
  saving.value = true
  try {
    await saveLeaveRounds(props.data.year, props.data.month, items)
    emit('changed', '신청 일정을 저장했습니다.')
  } catch (error) {
    emit('error', getErrorMessage(error, '신청 일정을 저장하지 못했습니다.'))
  } finally {
    saving.value = false
  }
}

async function onConfirm(roundNo: number) {
  saving.value = true
  try {
    const result = await confirmLeaveRound(props.data.year, props.data.month, roundNo)
    confirmingRound.value = null
    emit('changed', `${roundNo}차를 확정했습니다. 확정 ${result.won}건, 탈락 ${result.lost}건`)
  } catch (error) {
    emit('error', getErrorMessage(error, `${roundNo}차를 확정하지 못했습니다.`))
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <div>
    <h3 class="mb-2 font-semibold">신청 일정</h3>
    <div class="overflow-x-auto rounded-md border border-line bg-surface">
      <table class="data-table text-sm">
        <thead>
        <tr>
          <th>차수</th>
          <th>사용</th>
          <th>오픈</th>
          <th>마감</th>
          <th>상태</th>
          <th>신청</th>
          <th></th>
        </tr>
        </thead>
        <tbody>
        <tr v-for="form in forms" :key="form.roundNo">
          <td class="font-semibold">{{ ROUND_LABEL[form.roundNo] }}</td>
          <td>
            <input
              v-model="form.enabled"
              type="checkbox"
              class="size-4 cursor-pointer"
              :disabled="Boolean(roundOf(form.roundNo)?.confirmedAt)"
              :aria-label="`${form.roundNo}차 사용`"
            />
          </td>
          <td>
            <input v-model="form.openAt" type="datetime-local" class="input w-auto" :disabled="!form.enabled" />
          </td>
          <td>
            <input v-model="form.closeAt" type="datetime-local" class="input w-auto" :disabled="!form.enabled" />
          </td>
          <td>
            <span class="rounded px-2 py-1 text-xs" :class="stateClass(form.roundNo)">
              {{ stateText(form.roundNo) }}
            </span>
            <div v-if="confirmedText(form.roundNo)" class="mt-1 text-xs text-muted">
              {{ confirmedText(form.roundNo) }}
            </div>
          </td>
          <td class="text-xs">{{ countText(form.roundNo) }}</td>
          <td>
            <template v-if="roundOf(form.roundNo)?.state === 'CLOSED'">
              <button
                v-if="confirmingRound !== form.roundNo"
                type="button"
                class="btn btn-primary px-3 py-1"
                :disabled="saving"
                @click="confirmingRound = form.roundNo"
              >
                확정
              </button>
              <span v-else class="inline-flex items-center gap-1">
                <button type="button" class="btn btn-danger px-3 py-1" :disabled="saving" @click="onConfirm(form.roundNo)">
                  확정하기
                </button>
                <button type="button" class="btn px-3 py-1" :disabled="saving" @click="confirmingRound = null">
                  취소
                </button>
              </span>
            </template>
          </td>
        </tr>
        </tbody>
      </table>
    </div>

    <p v-if="confirmingRound !== null" class="mt-2 text-xs text-danger">
      {{ confirmingRound }}차를 확정하면 서열 순으로 확정·탈락이 정해지고 되돌릴 수 없습니다. 확정 전에 TO 를 다시 확인해 주세요.
    </p>

    <div class="mt-3 flex flex-wrap items-center gap-2">
      <button type="button" class="btn btn-primary" :disabled="saving" @click="onSave">
        {{ saving ? '저장 중...' : '일정 저장' }}
      </button>
      <span class="text-xs text-muted">
        시각은 한국 시간입니다. 다음 차수 오픈은 앞 차수 마감 이후여야 하고, 앞 차수를 확정해야 다음 차수 신청이 열립니다.
        마감이 지나면 "확정" 버튼이 나타납니다.
      </span>
    </div>
  </div>
</template>
