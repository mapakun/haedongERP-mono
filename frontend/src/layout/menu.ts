export interface MenuItem {
  label: string
  routeName: string
  adminOnly?: boolean
}

export const menuItems: MenuItem[] = [
  { label: '홈', routeName: 'main' },
  { label: '직원 관리', routeName: 'employee-list' },
  { label: '근무표', routeName: 'duty-roster', adminOnly: true },
  { label: '노선 근무표', routeName: 'route-roster', adminOnly: true },
  { label: '노선 관리', routeName: 'route-list' },
  { label: '차량 관리', routeName: 'vehicle-list' },
  { label: '시간표', routeName: 'timetable-list' },
  { label: '단축·심야', routeName: 'special-duty' },
  { label: '위로휴가', routeName: 'comfort-leave' },
  { label: '휴무 신청', routeName: 'leave-apply' },
  { label: '휴무신청 관리', routeName: 'leave-admin', adminOnly: true },
  { label: '결행 관리', routeName: 'missed-trip-list' },
]
