<template>
  <!-- 原创统一几何双色科技风侧栏图标组（20x20 网格，统一 1.85px 笔触） -->
  <svg v-if="name === 'dashboard'" class="nav-glyph" viewBox="0 0 24 24" fill="none" aria-hidden="true">
    <rect x="3.2" y="3.2" width="7.6" height="9.2" rx="2.4" class="glyph-fill" stroke="currentColor" stroke-width="1.85" />
    <rect x="13.2" y="3.2" width="7.6" height="6.2" rx="2.4" class="glyph-accent" stroke="currentColor" stroke-width="1.85" />
    <rect x="13.2" y="11.6" width="7.6" height="9.2" rx="2.4" class="glyph-fill" stroke="currentColor" stroke-width="1.85" />
    <rect x="3.2" y="14.6" width="7.6" height="6.2" rx="2.4" stroke="currentColor" stroke-width="1.85" />
  </svg>

  <svg v-else-if="name === 'assets'" class="nav-glyph" viewBox="0 0 24 24" fill="none" aria-hidden="true">
    <path d="M12 2.8 20 7.3v9.4L12 21.2 4 16.7V7.3L12 2.8Z" class="glyph-fill" stroke="currentColor" stroke-width="1.85" stroke-linejoin="round" />
    <path d="M12 2.8 20 7.3 12 11.8 4 7.3 12 2.8Z" class="glyph-accent" />
    <path d="M4.3 7.5 12 11.9l7.7-4.4M12 11.9v9.1" stroke="currentColor" stroke-width="1.85" stroke-linecap="round" stroke-linejoin="round" />
    <circle cx="12" cy="11.9" r="1.4" fill="currentColor" />
  </svg>

  <svg v-else-if="name === 'membership'" class="nav-glyph" viewBox="0 0 24 24" fill="none" aria-hidden="true">
    <rect x="2.8" y="5.2" width="18.4" height="13.6" rx="3" class="glyph-fill" stroke="currentColor" stroke-width="1.85" />
    <path d="M2.8 9.6h18.4" stroke="currentColor" stroke-width="1.85" />
    <rect x="5.8" y="13.1" width="5.2" height="2.4" rx="1.2" class="glyph-accent-solid" />
    <circle cx="17.2" cy="14.3" r="1.4" class="glyph-accent" stroke="currentColor" stroke-width="1.4" />
  </svg>

  <svg v-else-if="name === 'wishlist'" class="nav-glyph" viewBox="0 0 24 24" fill="none" aria-hidden="true">
    <path d="M12 20.4c-.4 0-.8-.15-1.12-.43C6.15 15.85 3.2 13.05 3.2 9.25A4.95 4.95 0 0 1 8.15 4.3c1.56 0 2.98.73 3.85 1.88a4.9 4.9 0 0 1 3.85-1.88 4.95 4.95 0 0 1 4.95 4.95c0 3.8-2.95 6.6-7.68 10.72-.32.28-.72.43-1.12.43Z" class="glyph-fill" stroke="currentColor" stroke-width="1.85" stroke-linejoin="round" />
    <path d="M12 8.2 13.15 10.55l2.35 1.15-2.35 1.15L12 15.2l-1.15-2.35L8.5 11.7l2.35-1.15L12 8.2Z" class="glyph-accent-solid" />
  </svg>

  <svg v-else-if="name === 'upgrade'" class="nav-glyph" viewBox="0 0 24 24" fill="none" aria-hidden="true">
    <path d="M7.5 8.5v7M7.5 12h4.2a3.3 3.3 0 0 1 3.3 3.3v.2" stroke="currentColor" stroke-width="1.85" stroke-linecap="round" />
    <rect x="4.5" y="3.2" width="6" height="5.3" rx="2" class="glyph-accent" stroke="currentColor" stroke-width="1.85" />
    <rect x="4.5" y="15.5" width="6" height="5.3" rx="2" class="glyph-fill" stroke="currentColor" stroke-width="1.85" />
    <circle cx="16.5" cy="17.5" r="3" class="glyph-fill" stroke="currentColor" stroke-width="1.85" />
    <path d="M15.2 6.8h4.6M17.5 4.5v4.6" stroke="currentColor" stroke-width="1.85" stroke-linecap="round" />
  </svg>

  <svg v-else-if="name === 'settings'" class="nav-glyph" viewBox="0 0 24 24" fill="none" aria-hidden="true">
    <path d="M4 6.8h4.5M14.5 6.8H20M4 12h8.5M18.5 12H20M4 17.2h4.5M14.5 17.2H20" stroke="currentColor" stroke-width="1.85" stroke-linecap="round" />
    <rect x="8.5" y="4.3" width="6" height="5" rx="2.2" class="glyph-accent" stroke="currentColor" stroke-width="1.85" />
    <rect x="12.5" y="9.5" width="6" height="5" rx="2.2" class="glyph-fill" stroke="currentColor" stroke-width="1.85" />
    <rect x="8.5" y="14.7" width="6" height="5" rx="2.2" class="glyph-fill" stroke="currentColor" stroke-width="1.85" />
  </svg>

  <svg v-else class="nav-glyph" viewBox="0 0 24 24" fill="none" aria-hidden="true">
    <path d="M14.5 7.5V5.6A2.1 2.1 0 0 0 12.4 3.5H6.1A2.1 2.1 0 0 0 4 5.6v12.8a2.1 2.1 0 0 0 2.1 2.1h6.3a2.1 2.1 0 0 0 2.1-2.1v-1.9" stroke="currentColor" stroke-width="1.85" stroke-linecap="round" />
    <path d="M10.5 12h9.5m-3-3 3 3-3 3" stroke="currentColor" stroke-width="1.85" stroke-linecap="round" stroke-linejoin="round" />
  </svg>
</template>

<script setup lang="ts">
defineProps<{ name: 'dashboard' | 'assets' | 'membership' | 'wishlist' | 'upgrade' | 'settings' | 'logout' }>()
</script>

<style scoped>
.nav-glyph {
  width: 19px;
  height: 19px;
  flex: none;
  display: block;
}
.glyph-fill { fill: rgba(255, 255, 255, .08); }
.glyph-accent { fill: rgba(183, 255, 60, .24); }
.glyph-accent-solid { fill: #b7ff3c; }
</style>
