import type { Shift } from '@/domains/duty/duty.types'

/** 휴무 종류. 차수가 종류를 정한다: 0차 사전휴무, 1차 선택, 2차 위로, 3차 연차·결근 */
export type LeaveType = 'PRE' | 'SELECT' | 'COMFORT' | 'ANNUAL' | 'ABSENCE'

export type LeaveStatus = 'APPLIED' | 'WON' | 'LOST' | 'REJECTED' | 'CANCELED'

export type RoundState = 'BEFORE_OPEN' | 'WAITING_PREVIOUS' | 'OPEN' | 'CLOSED' | 'CONFIRMED'

export const leaveTypeLabel: Record<LeaveType, string> = {
  PRE: '사전휴무',
  SELECT: '선택휴무',
  COMFORT: '위로휴무',
  ANNUAL: '연차',
  ABSENCE: '결근',
}

/** 근무표 칸 등에 쓰는 한 글자 */
export const leaveTypeShortLabel: Record<LeaveType, string> = {
  PRE: '사',
  SELECT: '선',
  COMFORT: '위',
  ANNUAL: '연',
  ABSENCE: '결',
}

/** 근무표 칸의 휴무 표시: 확정은 진한 보라, 신청 중은 연한 보라 + 점선 테두리 */
export function leaveCellClass(confirmed: boolean): string {
  return confirmed
    ? 'bg-violet-600 text-white'
    : 'bg-violet-50 text-violet-800 outline-1 -outline-offset-1 outline-dashed outline-violet-500'
}

/** 근무표 칸 설명에 붙일 휴무 문구 (예: "· 휴무: 선택휴무(신청 중)") */
export function leaveTitle(leaveType: LeaveType | null, confirmed: boolean): string {
  return leaveType ? `· 휴무: ${leaveTypeLabel[leaveType]}(${confirmed ? '확정' : '신청 중'})` : ''
}

export const leaveStatusLabel: Record<LeaveStatus, string> = {
  APPLIED: '신청',
  WON: '확정',
  LOST: '탈락',
  REJECTED: '반려',
  CANCELED: '취소',
}

export const leaveStatusClass: Record<LeaveStatus, string> = {
  APPLIED: 'bg-sky-100 text-sky-800',
  WON: 'bg-emerald-100 text-emerald-800',
  LOST: 'bg-gray-100 text-muted',
  REJECTED: 'bg-rose-100 text-rose-700',
  CANCELED: 'bg-gray-100 text-muted',
}

export const roundStateLabel: Record<RoundState, string> = {
  BEFORE_OPEN: '오픈 전',
  WAITING_PREVIOUS: '앞 차수 확정 대기',
  OPEN: '신청 받는 중',
  CLOSED: '마감 · 확정 대기',
  CONFIRMED: '확정 완료',
}

export const roundStateClass: Record<RoundState, string> = {
  BEFORE_OPEN: 'bg-gray-100 text-muted',
  WAITING_PREVIOUS: 'bg-amber-100 text-amber-800',
  OPEN: 'bg-sky-100 text-sky-800',
  CLOSED: 'bg-amber-100 text-amber-800',
  CONFIRMED: 'bg-emerald-100 text-emerald-800',
}

export const ROUND_LABEL: Record<number, string> = {
  0: '사전',
  1: '1차 선택',
  2: '2차 위로',
  3: '3차 연차·결근',
}

/** 시각은 한국 시간 'YYYY-MM-DDTHH:mm:ss' */
export interface LeaveRound {
  roundNo: number
  openAt: string
  closeAt: string
  confirmedAt: string | null
  confirmedByName: string | null
  state: RoundState
}

/**
 * projectedWin: 신청(APPLIED) 상태일 때 지금 확정한다면 들어가는지 (그 밖의 상태는 null)
 * comfortRecorded: 위로휴가 메뉴에 같은 날짜 사용 기록이 있는지 (2차 위로에서만 의미)
 */
export interface LeaveRequest {
  id: number
  employeeName: string
  seniorityNo: number | null
  workDate: string
  roundNo: number
  leaveType: LeaveType
  baseShift: Shift
  status: LeaveStatus
  memo: string | null
  consumesQuota: boolean
  projectedWin: boolean | null
  comfortRecorded: boolean
  createdAt: string
  decidedAt: string | null
  decidedByName: string | null
}

export interface LeaveDay {
  date: string
  holidayName: string | null
  forbidden: boolean
  forbiddenMemo: string | null
  quota: number | null
}

export interface LeaveBlock {
  roundNo: number
  employeeName: string
  memo: string | null
}

export interface LeaveAdmin {
  year: number
  month: number
  lastDay: number
  rounds: LeaveRound[]
  days: LeaveDay[]
  blocks: LeaveBlock[]
  requests: LeaveRequest[]
}

export interface RoundSaveItem {
  roundNo: number
  openAt: string
  closeAt: string
}

export interface QuotaSaveItem {
  workDate: string
  /** null 이면 그날 TO 삭제 */
  quota: number | null
}

export interface PreLeaveResult {
  created: number
  skippedOffDates: string[]
}

export interface ConfirmResult {
  won: number
  lost: number
}

export interface Holiday {
  holidayDate: string
  name: string
}

/**
 * 기사 신청 화면의 날짜 한 칸. slots·applicants·myRank·canEnter 는 지금 열린 차수 기준 (없으면 null).
 * slots = TO − 앞 차수 확정 인원, myRank = 내가 신청했거나 신청한다면 서열 순위
 */
export interface MyLeaveDay {
  date: string
  shift: Shift | null
  holidayName: string | null
  forbidden: boolean
  quota: number | null
  slots: number | null
  applicants: number | null
  myRank: number | null
  canEnter: boolean | null
}

/** seniorityNo 가 null 이면 전속기사가 아니라 신청 불가. comfortAvailable 이 null 이면 위로휴가 대상자 아님 */
export interface MyLeave {
  year: number
  month: number
  lastDay: number
  employeeName: string
  seniorityNo: number | null
  openRound: number | null
  rounds: LeaveRound[]
  blockedRounds: number[]
  comfortAvailable: number | null
  selectCount: number
  days: MyLeaveDay[]
  requests: LeaveRequest[]
}

/** 차수별로 신청할 수 있는 종류 */
export const ROUND_TYPES: Record<number, LeaveType[]> = {
  1: ['SELECT'],
  2: ['COMFORT'],
  3: ['ANNUAL', 'ABSENCE'],
}

export function isActive(status: LeaveStatus): boolean {
  return status === 'APPLIED' || status === 'WON'
}
