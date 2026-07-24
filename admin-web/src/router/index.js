import { createRouter, createWebHashHistory } from 'vue-router'
import { clearSession, currentUser, setUnauthorizedHandler } from '../api/client'
import { resolveAccess } from './access'

const routes = [
  { path: '/login', name: 'login', component: () => import('../views/LoginView.vue'), meta: { public: true } },
  { path: '/register', name: 'register', component: () => import('../views/RegisterView.vue'), meta: { public: true } },
  {
    path: '/',
    component: () => import('../layouts/AdminLayout.vue'),
    children: [
      {
        path: '',
        redirect: () => {
          const role = currentUser()?.role
          if (role === 'student') return '/papers'
          if (role === 'teacher') return '/reviews/pending'
          return '/templates'
        },
      },
      { path: 'users', name: 'users', component: () => import('../views/UsersView.vue'), meta: { roles: ['admin'] } },
      { path: 'colleges', name: 'colleges', component: () => import('../views/CollegeView.vue'), meta: { roles: ['admin'] } },
      { path: 'templates', name: 'templates', component: () => import('../views/TemplateListView.vue'), meta: { roles: ['admin', 'student', 'teacher'] } },
      { path: 'templates-new', name: 'template-new', component: () => import('../views/TemplateEditView.vue'), meta: { roles: ['admin'] } },
      { path: 'templates/:id/edit', name: 'template-edit', component: () => import('../views/TemplateEditView.vue'), meta: { roles: ['admin'] } },
      { path: 'templates/:id', name: 'template-detail', component: () => import('../views/TemplateDetailView.vue'), meta: { roles: ['admin', 'student', 'teacher'] } },
      { path: 'papers', name: 'papers', component: () => import('../views/PaperListView.vue'), meta: { roles: ['student'] } },
      { path: 'papers/new', name: 'paper-new', component: () => import('../views/PaperCreateView.vue'), meta: { roles: ['student'] } },
      { path: 'papers/:id/preview', name: 'paper-preview', component: () => import('../views/PaperPreviewView.vue'), meta: { roles: ['student'] } },
      { path: 'papers/:id', name: 'paper-edit', component: () => import('../views/PaperEditorView.vue'), meta: { roles: ['student'] } },
      { path: 'papers/:id/history', name: 'paper-history', component: () => import('../views/PaperHistoryView.vue'), meta: { roles: ['student', 'teacher'] } },
      { path: 'reviews/pending', name: 'reviews-pending', component: () => import('../views/ReviewPendingView.vue'), meta: { roles: ['teacher'] } },
      { path: 'reviews/:paperId', name: 'review-detail', component: () => import('../views/ReviewDetailView.vue'), meta: { roles: ['teacher'] } },
    ],
  },
  { path: '/:pathMatch(.*)*', redirect: '/' },
]

const router = createRouter({ history: createWebHashHistory(), routes })

router.beforeEach((to) => resolveAccess(to, currentUser()))
setUnauthorizedHandler(() => {
  clearSession()
  if (router.currentRoute.value.name !== 'login') {
    router.replace({ path: '/login', query: { reason: 'expired' } })
  }
})

export default router
