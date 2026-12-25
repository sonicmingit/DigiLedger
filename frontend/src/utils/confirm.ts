import { createVNode, defineComponent, h, onBeforeUnmount, onMounted, ref, render } from 'vue'

export interface DlConfirmOptions {
  title: string
  message: string
  detail?: string
  badge?: string
  confirmText?: string
  cancelText?: string
  tone?: 'danger' | 'warn' | 'dark'
}

const STYLE_ID = 'dl-confirm-dialog-style'

function ensureConfirmStyle() {
  if (typeof document === 'undefined' || document.getElementById(STYLE_ID)) return
  const style = document.createElement('style')
  style.id = STYLE_ID
  style.textContent = `
.dl-confirm-mask {
  position: fixed;
  inset: 0;
  z-index: 3200;
  background: rgba(15, 16, 14, 0.48);
  backdrop-filter: blur(2px);
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 16px;
  animation: dlConfirmFade .14s ease-out;
}
@keyframes dlConfirmFade {
  from { opacity: 0; }
  to { opacity: 1; }
}
.dl-confirm-shell {
  width: min(440px, calc(100vw - 24px));
  border-radius: 22px;
  overflow: hidden;
  background: var(--dl-bg, #f5f6f3);
  border: 1px solid #cfd4c8;
  box-shadow: 0 24px 60px rgba(15, 16, 14, .28);
  animation: dlConfirmPop .16s cubic-bezier(.16, 1, .3, 1);
}
@keyframes dlConfirmPop {
  from { opacity: 0; transform: translateY(8px) scale(.97); }
  to { opacity: 1; transform: translateY(0) scale(1); }
}
.dl-confirm-head {
  padding: 18px 22px;
  background: var(--dl-black, #0f100e);
  color: #fff;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}
.dl-confirm-head h3 {
  margin: 0;
  font-size: 17px;
  font-weight: 800;
  color: #fff;
  line-height: 1.25;
}
.dl-confirm-head-right {
  display: flex;
  align-items: center;
  gap: 10px;
  flex: none;
}
.dl-confirm-badge {
  padding: 3px 10px;
  border-radius: 999px;
  font-size: 11px;
  font-weight: 700;
}
.dl-confirm-badge.danger {
  background: rgba(217, 75, 75, .2);
  color: #ff9c9c;
  border: 1px solid rgba(217, 75, 75, .45);
}
.dl-confirm-badge.warn {
  background: rgba(183, 255, 60, .16);
  color: var(--dl-lime, #b7ff3c);
  border: 1px solid rgba(183, 255, 60, .38);
}
.dl-confirm-badge.dark {
  background: rgba(255, 255, 255, .12);
  color: #d8ddd4;
  border: 1px solid rgba(255, 255, 255, .2);
}
.dl-confirm-close {
  width: 32px;
  height: 32px;
  border-radius: 999px;
  border: 1px solid #343a2f;
  background: #1e221b;
  color: #d8ddd4;
  font-size: 18px;
  line-height: 1;
  cursor: pointer;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  transition: border-color .15s, color .15s;
}
.dl-confirm-close:hover {
  border-color: var(--dl-lime, #b7ff3c);
  color: #fff;
}
.dl-confirm-body {
  padding: 18px 22px;
  background: var(--dl-bg, #f5f6f3);
}
.dl-confirm-card {
  padding: 16px 18px;
  border-radius: 16px;
  background: #fff;
  border: 1px solid #e6e9e1;
}
.dl-confirm-card strong {
  display: block;
  font-size: 14px;
  color: var(--dl-text, #171915);
  line-height: 1.5;
}
.dl-confirm-card p {
  margin: 8px 0 0;
  font-size: 12.5px;
  color: var(--dl-text-secondary, #5b6158);
  line-height: 1.6;
}
.dl-confirm-foot {
  padding: 14px 22px;
  background: #fff;
  border-top: 1px solid #e4e7e1;
  display: flex;
  justify-content: flex-end;
  gap: 10px;
}
.dl-confirm-btn-cancel {
  height: 38px;
  min-width: 84px;
  padding: 0 18px;
  border-radius: 999px;
  border: 1px solid #d5dacd;
  background: #fff;
  color: var(--dl-text, #171915);
  font-size: 12.5px;
  font-weight: 700;
  cursor: pointer;
}
.dl-confirm-btn-cancel:hover {
  border-color: #9ea598;
}
.dl-confirm-btn-ok {
  height: 38px;
  min-width: 104px;
  padding: 0 20px;
  border-radius: 999px;
  border: 0;
  font-size: 12.5px;
  font-weight: 700;
  cursor: pointer;
}
.dl-confirm-btn-ok.danger {
  background: var(--dl-danger, #dc2626);
  color: #fff;
}
.dl-confirm-btn-ok.danger:hover {
  background: #b91c1c;
}
.dl-confirm-btn-ok.warn,
.dl-confirm-btn-ok.dark {
  background: var(--dl-black, #0f100e);
  color: var(--dl-lime, #b7ff3c);
}
.dl-confirm-btn-ok.warn:hover,
.dl-confirm-btn-ok.dark:hover {
  background: #1f241c;
}
`
  document.head.appendChild(style)
}

/**
 * 统一曜石黑风格二次确认弹窗（替代 Element Plus 默认 ElMessageBox.confirm）。
 * 确认 resolve，取消/关闭 reject('cancel')。
 */
export function dlConfirm(options: DlConfirmOptions): Promise<void> {
  ensureConfirmStyle()
  return new Promise<void>((resolve, reject) => {
    const container = document.createElement('div')
    document.body.appendChild(container)
    let settled = false

    const cleanup = () => {
      render(null, container)
      container.remove()
    }

    const handleCancel = () => {
      if (settled) return
      settled = true
      cleanup()
      reject('cancel')
    }

    const handleConfirm = () => {
      if (settled) return
      settled = true
      cleanup()
      resolve()
    }

    const tone = options.tone || 'danger'
    const badgeText = options.badge ?? (tone === 'danger' ? '不可撤销' : '二次确认')
    const confirmText = options.confirmText || (tone === 'danger' ? '确认删除' : '确认继续')
    const cancelText = options.cancelText || '取消'

    const DialogComp = defineComponent({
      name: 'DlConfirmDialog',
      setup() {
        const confirmBtnRef = ref<HTMLButtonElement | null>(null)
        const onKeydown = (e: KeyboardEvent) => {
          if (e.key === 'Escape') {
            e.preventDefault()
            handleCancel()
          }
        }
        onMounted(() => {
          document.addEventListener('keydown', onKeydown)
          confirmBtnRef.value?.focus()
        })
        onBeforeUnmount(() => {
          document.removeEventListener('keydown', onKeydown)
        })

        return () =>
          h(
            'div',
            {
              class: 'dl-confirm-mask',
              role: 'alertdialog',
              'aria-modal': 'true',
              'aria-label': options.title,
              onClick: (e: MouseEvent) => {
                if (e.target === e.currentTarget) handleCancel()
              },
            },
            [
              h('div', { class: 'dl-confirm-shell' }, [
                h('div', { class: 'dl-confirm-head' }, [
                  h('h3', options.title),
                  h('div', { class: 'dl-confirm-head-right' }, [
                    badgeText ? h('span', { class: ['dl-confirm-badge', tone] }, badgeText) : null,
                    h(
                      'button',
                      {
                        type: 'button',
                        class: 'dl-confirm-close',
                        'aria-label': '关闭',
                        onClick: handleCancel,
                      },
                      '×',
                    ),
                  ]),
                ]),
                h('div', { class: 'dl-confirm-body' }, [
                  h('div', { class: 'dl-confirm-card' }, [
                    h('strong', options.message),
                    options.detail ? h('p', options.detail) : null,
                  ]),
                ]),
                h('div', { class: 'dl-confirm-foot' }, [
                  h(
                    'button',
                    { type: 'button', class: 'dl-confirm-btn-cancel', onClick: handleCancel },
                    cancelText,
                  ),
                  h(
                    'button',
                    {
                      ref: confirmBtnRef,
                      type: 'button',
                      class: ['dl-confirm-btn-ok', tone],
                      onClick: handleConfirm,
                    },
                    confirmText,
                  ),
                ]),
              ]),
            ],
          )
      },
    })

    const vnode = createVNode(DialogComp)
    render(vnode, container)
  })
}
