import { http } from '@/shared/api/http'
import type {
  ConfirmResult,
  Holiday,
  LeaveAdmin,
  LeaveBlock,
  LeaveType,
  MyLeave,
  PreLeaveResult,
  QuotaSaveItem,
  RoundSaveItem,
} from './leave.types'

// ===== 기사 본인 =====

export async function fetchMyLeave(year: number, month: number): Promise<MyLeave> {
  const { data } = await http.get<MyLeave>('/leave/me', { params: { year, month } })
  return data
}

/** 지금 열린 차수에 신청한다 (누가 신청하는지는 로그인 정보로 서버가 정한다) */
export async function applyLeave(workDate: string, leaveType: LeaveType): Promise<void> {
  await http.post('/leave/requests', { workDate, leaveType })
}

export async function cancelLeave(id: number): Promise<void> {
  await http.post(`/leave/requests/${id}/cancel`)
}

// ===== 관리자 =====

export async function fetchLeaveAdmin(year: number, month: number): Promise<LeaveAdmin> {
  const { data } = await http.get<LeaveAdmin>('/leave-admin', { params: { year, month } })
  return data
}

/** 그달 차수 일정을 통째로 저장한다 (빠진 차수는 삭제) */
export async function saveLeaveRounds(year: number, month: number, rounds: RoundSaveItem[]): Promise<void> {
  await http.put('/leave-admin/rounds', { rounds }, { params: { year, month } })
}

export async function confirmLeaveRound(year: number, month: number, roundNo: number): Promise<ConfirmResult> {
  const { data } = await http.post<ConfirmResult>(`/leave-admin/rounds/${roundNo}/confirm`, null, {
    params: { year, month },
  })
  return data
}

/** 보낸 날짜의 TO 만 바꾼다 */
export async function saveLeaveQuotas(year: number, month: number, items: QuotaSaveItem[]): Promise<void> {
  await http.put('/leave-admin/quotas', { items }, { params: { year, month } })
}

export async function addLeaveForbidden(workDate: string, memo: string | null): Promise<void> {
  await http.post('/leave-admin/forbidden', { workDate, memo })
}

export async function deleteLeaveForbidden(workDate: string): Promise<void> {
  await http.delete(`/leave-admin/forbidden/${workDate}`)
}

/** 그달 Block 을 통째로 저장한다 */
export async function saveLeaveBlocks(year: number, month: number, items: LeaveBlock[]): Promise<void> {
  await http.put('/leave-admin/blocks', { items }, { params: { year, month } })
}

export async function createPreLeaves(
  year: number,
  month: number,
  employeeName: string,
  dates: string[],
  memo: string | null,
): Promise<PreLeaveResult> {
  const { data } = await http.post<PreLeaveResult>(
    '/leave-admin/pre-leaves',
    { employeeName, dates, memo },
    { params: { year, month } },
  )
  return data
}

export async function rejectLeaveRequest(id: number, memo: string | null): Promise<void> {
  await http.post(`/leave-admin/requests/${id}/reject`, { memo })
}

// ===== 공휴일 =====

export async function fetchHolidays(year: number): Promise<Holiday[]> {
  const { data } = await http.get<Holiday[]>('/holidays', { params: { year } })
  return data
}

export async function createHoliday(holidayDate: string, name: string): Promise<void> {
  await http.post('/holidays', { holidayDate, name })
}

export async function deleteHoliday(holidayDate: string): Promise<void> {
  await http.delete(`/holidays/${holidayDate}`)
}
