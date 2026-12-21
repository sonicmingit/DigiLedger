import { createRouter, createWebHistory } from 'vue-router'
import { installAuthGuard } from '@/auth'

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes: [
    { path: '/login', name: 'login', component: () => import('@/views/LoginView.vue') },
    { path: '/', name: 'dashboard', component: () => import('@/views/DashboardView.vue') },
    { path: '/assets', name: 'assets', component: () => import('@/views/AssetsView.vue') },
    { path: '/assets/:id', name: 'asset-detail', component: () => import('@/views/AssetDetailView.vue') },
    { path: '/memberships', name: 'memberships', component: () => import('@/views/MembershipsView.vue') },
    { path: '/memberships/:id', name: 'membership-detail', component: () => import('@/views/MembershipDetailView.vue') },
    { path: '/wishlist', name: 'wishlist', component: () => import('@/views/WishlistView.vue') },
    { path: '/upgrade-routes', name: 'upgrade-routes', component: () => import('@/views/UpgradeRoutesView.vue') },
    { path: '/settings', name: 'settings', component: () => import('@/views/SettingsView.vue') },
    { path: '/:pathMatch(.*)*', redirect: '/' }
  ],
  scrollBehavior: () => ({ top: 0 })
})

installAuthGuard(router)
export default router
