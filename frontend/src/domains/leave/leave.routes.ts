import type { RouteRecordRaw } from 'vue-router'

export const leaveRoutes: RouteRecordRaw[] = [
  {
    path: 'leave',
    name: 'leave-apply',
    component: () => import('./LeaveApplyView.vue'),
  },
  {
    path: 'leave-admin',
    name: 'leave-admin',
    component: () => import('./LeaveAdminView.vue'),
    meta: { adminOnly: true },
  },
]
