export function formatTime(value) {
  if (!value) {
    return '-'
  }
  return String(value).replace('T', ' ').slice(0, 19)
}

export const STATUS_TEXT = {
  PENDING: '待处理',
  PROCESSING: '处理中',
  RESOLVED: '已解决',
  CLOSED: '已关闭'
}

export const STATUS_TAG = {
  PENDING: 'warning',
  PROCESSING: 'primary',
  RESOLVED: 'success',
  CLOSED: 'info'
}

export const PRIORITY_TEXT = {
  LOW: '低',
  MEDIUM: '中',
  HIGH: '高'
}

export const PRIORITY_TAG = {
  LOW: 'info',
  MEDIUM: 'primary',
  HIGH: 'danger'
}
