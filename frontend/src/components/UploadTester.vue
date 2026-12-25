<template>
  <div class="upload-tester-grid">
    <!-- 左：对象存储上传测试 -->
    <section class="tester-panel">
      <div class="panel-dark-head">
        <div>
          <span class="head-eyebrow mono">STORAGE CHECK</span>
          <h2>对象存储上传测试</h2>
          <p>验证当前环境文件上传、代理转发与访问地址是否正常。</p>
        </div>
        <span class="head-pill mono" :class="{ ready: Boolean(uploaded) }">
          {{ uploaded ? 'OK' : 'IDLE' }}
        </span>
      </div>

      <div class="panel-body">
        <AttachmentDropzone panel label="选择测试文件" hint="拖拽文件、点击选择，或直接粘贴截图" @files="upload" />
        <div v-if="uploading" class="tester-status">正在上传测试文件…</div>
        <div v-else-if="uploaded" class="upload-result-dark">
          <div v-if="isImage(uploaded.url)" class="result-preview-box">
            <img :src="uploaded.url" alt="上传测试预览" />
          </div>
          <div class="result-meta">
            <strong>上传成功</strong>
            <span class="mono">{{ uploaded.objectKey }}</span>
            <a :href="uploaded.url" target="_blank" rel="noopener">打开访问地址 ↗</a>
          </div>
        </div>
      </div>
    </section>

    <!-- 右：手动清理未使用附件 -->
    <section class="tester-panel">
      <div class="panel-dark-head">
        <div>
          <span class="head-eyebrow mono">GARBAGE COLLECTOR</span>
          <h2>清理未使用文件</h2>
          <p>扫描未被任何记录引用的孤立附件，删除前可逐项复核。</p>
        </div>
        <button type="button" class="scan-lime-btn" :disabled="scanning" @click="scan">
          {{ scanning ? '扫描中…' : '扫描附件' }}
        </button>
      </div>

      <div class="panel-body">
        <div v-if="!scanned" class="cleanup-idle-dark">
          <strong>等待扫描对象存储</strong>
          <p>点击右上角“扫描附件”检查孤立未引用文件。</p>
        </div>
        <div v-else-if="!unused.length" class="cleanup-idle-dark clean">
          <strong>存储干净 · 0 个未引用文件</strong>
          <p>所有附件均已被物品、交易或心愿记录引用。</p>
        </div>
        <template v-else>
          <div class="cleanup-bar">
            <label class="select-all">
              <input v-model="allSelected" type="checkbox" />
              <span>全选 {{ unused.length }} 个未引用文件</span>
            </label>
            <span class="mono selected-count">已选 {{ selectedKeys.length }}</span>
          </div>

          <div class="unused-list">
            <label v-for="file in unused" :key="file.objectKey" class="unused-item" :class="{ checked: selectedKeys.includes(file.objectKey) }">
              <input v-model="selectedKeys" type="checkbox" :value="file.objectKey" />
              <div class="unused-thumb">
                <img v-if="isImage(file.url)" :src="file.url" alt="" />
                <span v-else class="mono">FILE</span>
              </div>
              <div class="unused-copy">
                <strong>{{ fileName(file.objectKey) }}</strong>
                <small class="mono">{{ file.objectKey }}</small>
              </div>
            </label>
          </div>

          <div class="cleanup-footer">
            <span class="cleanup-warn">永久删除后无法恢复</span>
            <button type="button" class="cleanup-danger-btn" :disabled="!selectedKeys.length || deleting" @click="removeSelected">
              {{ deleting ? '删除中…' : `删除选中项 (${selectedKeys.length})` }}
            </button>
          </div>
        </template>
      </div>
    </section>
  </div>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { dlConfirm } from '@/utils/confirm'
import { cleanupUnusedAttachments, fetchUnusedAttachments, uploadFile, type UnusedAttachment } from '@/api/files'
import AttachmentDropzone from './AttachmentDropzone.vue'

const uploading = ref(false)
const scanned = ref(false)
const scanning = ref(false)
const deleting = ref(false)
const uploaded = ref<{ url: string; objectKey: string }>()
const unused = ref<UnusedAttachment[]>([])
const selectedKeys = ref<string[]>([])

const allSelected = computed({
  get: () => unused.value.length > 0 && selectedKeys.value.length === unused.value.length,
  set: value => { selectedKeys.value = value ? unused.value.map(v => v.objectKey) : [] }
})

const isImage = (url?: string) => !!url && /\.(png|jpe?g|gif|webp|bmp|svg)(?:\?|$)/i.test(url)
const fileName = (key: string) => key.split('/').pop() || key

async function upload(files: File[]) {
  const file = files[0]
  if (!file) return
  uploading.value = true
  try {
    uploaded.value = await uploadFile(file)
    ElMessage.success('测试文件上传成功')
  } catch (e) {
    ElMessage.error((e as Error).message || '上传失败')
  } finally {
    uploading.value = false
  }
}

async function scan() {
  scanning.value = true
  try {
    unused.value = await fetchUnusedAttachments()
    selectedKeys.value = []
    scanned.value = true
    ElMessage.success(`扫描完成，发现 ${unused.value.length} 个未使用文件`)
  } catch (e) {
    ElMessage.error((e as Error).message || '扫描失败')
  } finally {
    scanning.value = false
  }
}

async function removeSelected() {
  try {
    await dlConfirm({
      title: '清理未使用文件',
      message: `确认永久删除选中的 ${selectedKeys.value.length} 个未使用文件？`,
      detail: '清理后对象存储中的对应文件将被永久移除，此操作无法撤销。',
      badge: '不可撤销',
      confirmText: '确认删除',
    })
    deleting.value = true
    await cleanupUnusedAttachments(selectedKeys.value)
    ElMessage.success('已清理选中文件')
    await scan()
  } catch (e) {
    if (e !== 'cancel' && e !== 'close') ElMessage.error((e as Error).message || '清理失败')
  } finally {
    deleting.value = false
  }
}
</script>

<style scoped>
.mono { font-family: var(--dl-font-mono); }
.upload-tester-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 18px;
  align-items: start;
}
.tester-panel {
  border-radius: 24px;
  overflow: hidden;
  background: #fff;
  border: 1px solid #e3e6de;
  box-shadow: 0 8px 24px rgba(15, 16, 14, .05);
}
.panel-dark-head {
  padding: 20px 22px;
  background: var(--dl-black);
  color: #fff;
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 14px;
}
.head-eyebrow { display: block; font-size: 10px; font-weight: 800; letter-spacing: .14em; color: var(--dl-lime); }
.panel-dark-head h2 { margin: 5px 0 4px; font-size: 18px; font-weight: 800; }
.panel-dark-head p { margin: 0; font-size: 12px; color: #9ea598; line-height: 1.5; }
.head-pill {
  padding: 3px 10px;
  border-radius: 999px;
  background: #22261f;
  border: 1px solid #32382d;
  color: #aeb6a8;
  font-size: 10.5px;
  font-weight: 800;
  flex: none;
}
.head-pill.ready { background: var(--dl-lime); border-color: var(--dl-lime); color: var(--dl-black); }
.scan-lime-btn {
  flex: none;
  height: 36px;
  padding: 0 16px;
  border: 0;
  border-radius: 999px;
  background: var(--dl-lime);
  color: var(--dl-black);
  font-size: 12px;
  font-weight: 800;
  cursor: pointer;
}
.scan-lime-btn:disabled { opacity: .5; cursor: not-allowed; }

.panel-body { padding: 20px 22px 22px; display: flex; flex-direction: column; gap: 14px; }
.tester-status { font-size: 12px; color: var(--dl-text-secondary); }

.upload-result-dark {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 14px;
  border-radius: 16px;
  background: var(--dl-black);
  border: 1px solid #2b3126;
  color: #fff;
}
.result-preview-box {
  width: 68px;
  height: 68px;
  border-radius: 12px;
  overflow: hidden;
  background: #fff;
  flex: none;
}
.result-preview-box img { width: 100%; height: 100%; object-fit: cover; display: block; }
.result-meta { min-width: 0; flex: 1; display: flex; flex-direction: column; gap: 4px; }
.result-meta strong { font-size: 13.5px; color: var(--dl-lime); }
.result-meta span { font-size: 11px; color: #a7aea1; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.result-meta a { font-size: 12px; font-weight: 700; color: #fff; text-decoration: none; }
.result-meta a:hover { color: var(--dl-lime); }

.cleanup-idle-dark {
  min-height: 220px;
  padding: 28px 20px;
  border-radius: 18px;
  background: var(--dl-black);
  border: 1px solid #262b22;
  color: #fff;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 6px;
  text-align: center;
}
.cleanup-idle-dark strong { font-size: 14.5px; }
.cleanup-idle-dark.clean strong { color: var(--dl-lime); }
.cleanup-idle-dark p { margin: 0; font-size: 12px; color: #9ea598; }

.cleanup-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding-bottom: 10px;
  border-bottom: 1px solid #eef0eb;
}
.select-all { display: inline-flex; align-items: center; gap: 8px; font-size: 12.5px; font-weight: 700; cursor: pointer; }
.selected-count { font-size: 11.5px; color: var(--dl-muted); font-weight: 700; }

.unused-list { display: grid; gap: 8px; max-height: 330px; overflow-y: auto; }
.unused-item {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 9px 12px;
  border-radius: 12px;
  background: #fafbf8;
  border: 1px solid #e6eae1;
  cursor: pointer;
}
.unused-item.checked { background: #f6ffdf; border-color: var(--dl-black); }
.unused-thumb {
  width: 40px;
  height: 40px;
  border-radius: 10px;
  overflow: hidden;
  background: var(--dl-bg-alt);
  display: grid;
  place-items: center;
  font-size: 10px;
  font-weight: 700;
  color: var(--dl-text-secondary);
  flex: none;
}
.unused-thumb img { width: 100%; height: 100%; object-fit: cover; display: block; }
.unused-copy { min-width: 0; flex: 1; display: flex; flex-direction: column; gap: 2px; }
.unused-copy strong,
.unused-copy small { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.unused-copy strong { font-size: 12.5px; }
.unused-copy small { font-size: 10.5px; color: var(--dl-muted); }

.cleanup-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding-top: 12px;
  border-top: 1px solid #eef0eb;
}
.cleanup-warn { font-size: 11.5px; color: var(--dl-muted); }
.cleanup-danger-btn {
  height: 36px;
  padding: 0 16px;
  border: 0;
  border-radius: 999px;
  background: var(--dl-danger);
  color: #fff;
  font-size: 12px;
  font-weight: 700;
  cursor: pointer;
}
.cleanup-danger-btn:disabled { opacity: .45; cursor: not-allowed; }

@media (max-width: 1080px) {
  .upload-tester-grid { grid-template-columns: 1fr; }
}
</style>
