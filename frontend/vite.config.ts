import { existsSync, readFileSync } from 'node:fs'
import { fileURLToPath, URL } from 'node:url'
import { defineConfig, loadEnv } from 'vite'
import vue from '@vitejs/plugin-vue'

function readAppVersion(): string {
  const candidates = [
    fileURLToPath(new URL('../VERSION', import.meta.url)),
    fileURLToPath(new URL('./VERSION', import.meta.url))
  ]
  for (const filePath of candidates) {
    if (existsSync(filePath)) {
      const value = readFileSync(filePath, 'utf8').trim()
      if (value) return value
    }
  }
  const pkgPath = fileURLToPath(new URL('./package.json', import.meta.url))
  const pkg = JSON.parse(readFileSync(pkgPath, 'utf8')) as { version?: string }
  return pkg.version || '0.0.0'
}

// The proxy keeps local development aligned with the production same-origin `/api` contract.
export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, process.cwd(), '')
  const appVersion = readAppVersion()
  return {
    plugins: [vue()],
    define: {
      __APP_VERSION__: JSON.stringify(appVersion)
    },
    resolve: { alias: { '@': fileURLToPath(new URL('./src', import.meta.url)) } },
    server: {
      port: 5174,
      proxy: {
        '/api': { target: env.VITE_PROXY_TARGET || 'http://localhost:18080', changeOrigin: true },
        '/oss': { target: env.VITE_PROXY_TARGET || 'http://localhost:18080', changeOrigin: true }
      }
    }
  }
})
