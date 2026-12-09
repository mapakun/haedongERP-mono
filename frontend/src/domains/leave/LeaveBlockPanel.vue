<!-- 그달 차수별 신청 막기 (Block). 한 기사를 한 달 전체 막으려면 1·2·3차를 모두 체크 -->
<script setup lang="ts">
import { ref } from 'vue'
import { getErrorMessage } from '@/shared/api/error'
import type { DutyDriver } from '@/domains/duty/duty.types'
import DriverPickerModal, { type PickerTarget } from '@/domains/routeroster/DriverPickerModal.vue'
import { saveLeaveBlocks } from './leave.api'
import { ROUND_LABEL, type LeaveAdmin, type LeaveBlock } from './leave.types'

const props = defineProps<{
  data: LeaveAdmin
  drivers: DutyDriver[]
}>()

const emit = defineEmits<{
  changed: [message: string]
  error: [message: string]
}>()

const ROUND_NOS = [1, 2, 3]

interface BlockLine {
  employeeName: string
  rounds: Record<number, boolean>
  memo: string
}

/** 서버의 (차수, 기사) 줄을 기사별 한 줄로 묶는다 */
function toLines(blocks: LeaveBlock[]): BlockLine[] {
  const map = new Map<string, BlockLine>()
  for (const block of blocks) {
    let line = map.get(block.employeeName)
    if (!line) {
      line = { employeeName: block.employeeName, rounds: { 1: false, 2: false, 3: false }, memo: '' }
      map.set(block.employeeName, line)
    }
    line.rounds[block.roundNo] = true
    if (!line.memo && block.memo) {
      line.memo = block.memo
    }
  }
  return [...map.values()]
}

const lines = ref<BlockLine[]>(toLines(props.data.blocks))
const saving = ref(false)
const dirty = ref(false)

const pickerTarget = ref<PickerTarget | null>(null)
const EMPTY = new Map<string, string>()

function onPick(name: string | null) {
  pickerTarget.value = null
  if (!name) {
    return
  }
  if (lines.value.some((line) => line.employeeName === name)) {
    emit('error', `${name} 기사는 이미 목록에 있습니다.`)
    return
  }
  lines.value.push({ employeeName: name, rounds: { 1: true, 2: true, 3: true }, memo: '' })
  dirty.value = true
}

function remove(index: number) {
  lines.value.splice(index, 1)
  dirty.value = true
}

function setAll(line: BlockLine, value: boolean) {
  ROUND_NOS.forEach((roundNo) => (line.rounds[roundNo] = value))
  dirty.value = true
}

async function onSave() {
  const items: LeaveBlock[] = []
  for (const line of lines.value) {
    for (const roundNo of ROUND_NOS) {
      if (line.rounds[roundNo]) {
        items.push({ roundNo, employeeName: line.employeeName, memo: line.memo.trim() || null })
      }
    }
  }
  saving.value = true
  try {
    await saveLeaveBlocks(props.data.year, props.data.month, items)
    emit('changed', 'Block 목록을 저장했습니다.')
  } catch (error) {
    emit('error', getErrorMessage(error, 'Block 목록을 저장하지 못했습니다.'))
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <div>
    <h3 class="mb-2 font-semibold">신청 막기 (Block)</h3>
    <div class="overflow-x-auto rounded-md border border-line bg-surface">
      <table class="data-table text-sm">
        <thead>
        <tr>
          <th>기사</th>
          <th v-for="roundNo in ROUND_NOS" :key="roundNo">{{ ROUND_LABEL[roundNo] }}</th>
          <th>메모</th>
          <th></th>
        </tr>
        </thead>
        <tbody>
        <tr v-for="(line, index) in lines" :key="line.employeeName">
          <td class="font-semibold">{{ line.employeeName }}</td>
          <td v-for="roundNo in ROUND_NOS" :key="roundNo">
            <input
              v-model="line.rounds[roundNo]"
              type="checkbox"
              class="size-4 cursor-pointer"
              :aria-label="`${line.employeeName} ${roundNo}차 막기`"
              @change="dirty = true"
            />
          </td>
          <td>
            <input v-model="line.memo" type="text" maxlength="100" class="input min-w-40" @input="dirty = true" />
          </td>
          <td class="whitespace-nowrap">
            <button type="button" class="btn px-2 py-1" @click="setAll(line, true)">전체</button>
            <button type="button" class="btn ml-1 px-2 py-1" @click="setAll(line, false)">해제</button>
            <button type="button" class="btn btn-danger ml-1 px-2 py-1" @click="remove(index)">삭제</button>
          </td>
        </tr>
        <tr v-if="lines.length === 0">
          <td colspan="6" class="text-muted">막은 기사가 없습니다.</td>
        </tr>
        </tbody>
      </table>
    </div>

    <div class="mt-3 flex flex-wrap items-center gap-2">
      <button type="button" class="btn" @click="pickerTarget = { label: 'Block', currentName: null }">기사 추가</button>
      <button type="button" class="btn btn-primary" :disabled="saving || !dirty" @click="onSave">
        {{ saving ? '저장 중...' : 'Block 저장' }}
      </button>
      <span class="text-xs text-muted">체크한 차수에는 그 기사가 신청할 수 없습니다. 이미 넣은 신청은 그대로 남습니다.</span>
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
