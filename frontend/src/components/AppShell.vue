<template>
  <div class="app-shell">
    <aside class="sidebar">
      <div class="sidebar-top">
        <RouterLink to="/" class="brand-card" aria-label="返回 DigiLedger 总览">
          <div class="brand-logo-wrap">
            <img class="brand-logo" src="@/assets/digiledger-logo.png" alt="DigiLedger logo" />
          </div>
          <div class="brand-copy">
            <div class="brand-title-row">
              <strong>DIGI LEDGER</strong>
              <i class="brand-live-dot" aria-hidden="true" />
            </div>
            <span>我的数字仓库</span>
          </div>
        </RouterLink>
        <div class="nav-group">
          <span class="nav-group-label">WORKSPACE</span>
          <nav aria-label="主导航">
            <RouterLink
              v-for="item in primaryNav"
              :key="item.to"
              :to="item.to"
              class="nav-link"
              :class="{ active: isActive(item.to) }"
            >
              <span class="nav-icon-box">
                <SidebarNavIcon :name="item.icon" />
              </span>
              <span class="nav-label">{{ item.label }}</span>
              <span
                v-if="item.to === '/memberships' && membershipNoticeCount > 0"
                class="nav-badge"
                :aria-label="`${membershipNoticeCount} 项数字会员待关注`"
              >
                {{ membershipNoticeCount > 99 ? '99+' : membershipNoticeCount }}
              </span>
              <i v-else class="nav-indicator" aria-hidden="true" />
            </RouterLink>
          </nav>
        </div>

        <div class="nav-group system-group">
          <span class="nav-group-label">SYSTEM</span>
          <nav aria-label="系统导航">
            <RouterLink
              v-for="item in systemNav"
              :key="item.to"
              :to="item.to"
              class="nav-link"
              :class="{ active: isActive(item.to) }"
            >
              <span class="nav-icon-box">
                <SidebarNavIcon :name="item.icon" />
              </span>
              <span class="nav-label">{{ item.label }}</span>
              <span
                v-if="item.to === '/memberships' && membershipNoticeCount > 0"
                class="nav-badge"
                :aria-label="`${membershipNoticeCount} 项数字会员待关注`"
              >
                {{ membershipNoticeCount > 99 ? '99+' : membershipNoticeCount }}
              </span>
              <i v-else class="nav-indicator" aria-hidden="true" />
            </RouterLink>
          </nav>
        </div>
      </div>

      <div class="sidebar-footer">
        <div class="profile-dock">
          <div class="profile-main">
            <div class="avatar-ring">DL</div>
            <div class="profile-copy">
              <strong>私人物品库</strong>
              <span>本地优先</span>
            </div>
          </div>
          <button
            type="button"
            class="sign-out-btn"
            :disabled="loggingOut"
            :title="loggingOut ? '正在退出…' : '退出登录'"
            @click="signOut"
          >
            <SidebarNavIcon name="logout" />
          </button>
        </div>
        <div class="app-version" :title="`DigiLedger v${appVersion}`">
          <span>版本</span>
          <span class="version-number">v{{ appVersion }}</span>
        </div>
      </div>
    </aside>

    <main class="main-content"><RouterView /></main>
    <AssetEditorDrawer />
  </div>
</template>

<script setup lang="ts">
import { useRoute } from 'vue-router'
import { onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { logout, authError } from '@/auth'
import { fetchExpiringMemberships } from '@/api/memberships'
import AssetEditorDrawer from './AssetEditorDrawer.vue'
import SidebarNavIcon from './SidebarNavIcon.vue'

const route = useRoute()
const loggingOut = ref(false)
const membershipNoticeCount = ref(0)
const appVersion = __APP_VERSION__
onMounted(async () => {
  try {
    const res = await fetchExpiringMemberships({ limit: 1 })
    membershipNoticeCount.value = res.noticeCount || 0
  } catch {
    // 角标静默降级，不阻塞侧栏导航
  }
})
async function signOut() {
  loggingOut.value = true
  try {
    await logout()
  } catch (error) {
    ElMessage.error(authError(error))
  } finally {
    loggingOut.value = false
  }
}

const primaryNav = [
  { to: '/', label: '总览', icon: 'dashboard' as const },
  { to: '/assets', label: '物品中心', icon: 'assets' as const },
  { to: '/memberships', label: '数字会员', icon: 'membership' as const },
  { to: '/wishlist', label: '心愿单', icon: 'wishlist' as const },
  { to: '/upgrade-routes', label: '升级路线', icon: 'upgrade' as const }
]

const systemNav = [
  { to: '/settings', label: '系统设置', icon: 'settings' as const }
]

const isActive = (path: string) => (path === '/' ? route.path === '/' : route.path.startsWith(path))
</script>

<style scoped>
.sidebar {
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  padding: 20px 14px 14px;
  overflow-y: auto;
  background: #0f100e;
  border-right: 1px solid #1e221b;
}
.sidebar-top {
  display: flex;
  flex-direction: column;
  gap: 24px;
}

.brand-card {
  display: flex;
  align-items: center;
  gap: 11px;
  padding: 10px 10px;
  border-radius: 18px;
  background: #151813;
  border: 1px solid #242921;
  text-decoration: none;
  color: #fff;
  transition: border-color .16s ease, background .16s ease;
}
.brand-card:hover {
  border-color: #363e30;
  background: #181c16;
}
.brand-logo-wrap {
  width: 42px;
  height: 42px;
  border-radius: 12px;
  background: #0f100e;
  border: 1px solid #2a3026;
  padding: 3px;
  display: grid;
  place-items: center;
  flex: none;
}
.brand-logo {
  width: 100%;
  height: 100%;
  object-fit: contain;
  border-radius: 9px;
  display: block;
}
.brand-copy { min-width: 0; display: flex; flex-direction: column; gap: 2px; }
.brand-title-row { display: flex; align-items: center; gap: 6px; }
.brand-copy strong {
  font-size: 13.5px;
  font-weight: 800;
  letter-spacing: .06em;
  line-height: 1.2;
  white-space: nowrap;
}
.brand-live-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: var(--dl-lime);
  box-shadow: 0 0 8px rgba(183, 255, 60, .85);
  flex: none;
}
.brand-copy span {
  font-size: 11px;
  color: #8c9386;
}

.nav-group { display: flex; flex-direction: column; gap: 8px; }
.system-group {
  padding-top: 16px;
  border-top: 1px solid #1f231c;
}
.nav-group-label {
  padding: 0 10px;
  font-family: var(--dl-font-mono);
  font-size: 10px;
  font-weight: 700;
  letter-spacing: .12em;
  color: #676e62;
}
.sidebar nav {
  display: flex;
  flex-direction: column;
  gap: 6px;
  margin-top: 0;
}

.nav-link {
  display: flex;
  align-items: center;
  gap: 11px;
  width: 100%;
  height: 46px;
  padding: 0 10px 0 8px;
  border-radius: 16px;
  border: 1px solid transparent;
  color: #c8cfc3;
  font-size: 13.5px;
  font-weight: 600;
  text-decoration: none;
  transition: background .16s ease, border-color .16s ease, color .16s ease, transform .14s ease;
}
.nav-icon-box {
  width: 32px;
  height: 32px;
  border-radius: 11px;
  background: #171b14;
  border: 1px solid #252a21;
  color: #d6dcd2;
  display: grid;
  place-items: center;
  flex: none;
  transition: background .16s ease, border-color .16s ease, color .16s ease;
}
.nav-label {
  flex: 1;
  min-width: 0;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.nav-indicator {
  width: 6px;
  height: 6px;
  border-radius: 999px;
  background: transparent;
  transition: background .16s ease, transform .16s ease;
}
.nav-badge {
  min-width: 20px;
  height: 20px;
  padding: 0 6px;
  border-radius: 999px;
  background: #d94b4b;
  color: #fff;
  font-size: 11px;
  font-weight: 700;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex: none;
}
.nav-link.active .nav-badge {
  background: var(--dl-black);
  color: var(--dl-lime);
}

.nav-link:hover {
  background: #171b14;
  border-color: #272d23;
  color: #fff;
  transform: translateX(2px);
}
.nav-link:hover .nav-icon-box {
  background: #1f241b;
  border-color: rgba(183, 255, 60, .4);
  color: var(--dl-lime);
}

.nav-link.active {
  background: var(--dl-lime);
  border-color: var(--dl-lime);
  color: var(--dl-black);
  font-weight: 800;
  box-shadow: 0 8px 20px rgba(183, 255, 60, .2);
  transform: none;
}
.nav-link.active .nav-icon-box {
  background: var(--dl-black);
  border-color: var(--dl-black);
  color: var(--dl-lime);
}
.nav-link.active :deep(.glyph-fill) {
  fill: rgba(183, 255, 60, .14);
}
.nav-link.active :deep(.glyph-accent) {
  fill: rgba(183, 255, 60, .32);
}
.nav-link.active .nav-indicator {
  background: var(--dl-black);
}

.sidebar-footer {
  margin-top: 20px;
  display: flex;
  flex-direction: column;
  gap: 8px;
}
.profile-dock {
  padding: 10px 10px 10px 12px;
  border-radius: 18px;
  background: #151813;
  border: 1px solid #242921;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}
.profile-main {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 0;
}
.avatar-ring {
  width: 32px;
  height: 32px;
  border-radius: 10px;
  background: var(--dl-lime);
  color: var(--dl-black);
  font-family: var(--dl-font-mono);
  font-size: 11px;
  font-weight: 800;
  display: grid;
  place-items: center;
  flex: none;
}
.profile-copy {
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
}
.profile-copy strong {
  font-size: 12.5px;
  font-weight: 700;
  color: #fff;
  white-space: nowrap;
}
.profile-copy span {
  font-size: 10.5px;
  color: #8c9386;
}

.sign-out-btn {
  width: 32px;
  height: 32px;
  border-radius: 10px;
  border: 1px solid #2c3228;
  background: #1c2019;
  color: #a7aea1;
  display: grid;
  place-items: center;
  cursor: pointer;
  flex: none;
  transition: border-color .15s, color .15s, background .15s;
}
.sign-out-btn:hover:not(:disabled) {
  border-color: var(--dl-lime);
  color: var(--dl-lime);
  background: #22271e;
}
.sign-out-btn:disabled {
  opacity: .45;
  cursor: not-allowed;
}

.app-version {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 2px 10px;
  color: rgba(255, 255, 255, .4);
  font-size: 11px;
  line-height: 16px;
  font-variant-numeric: tabular-nums;
  transition: color .18s;
}
.app-version:hover {
  color: rgba(255, 255, 255, .72);
}
.version-number {
  font-family: var(--dl-font-mono);
  letter-spacing: .02em;
}
</style>
