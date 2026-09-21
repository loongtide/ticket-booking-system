/**
 * 公共常量与工具函数
 * 统一管理状态文本、分类名称、时间格式化等，避免各页面重复定义
 */

/** 活动状态文本 */
export function eventStatusText(status: number): string {
  const map: Record<number, string> = {
    0: '草稿',
    1: '售票中',
    2: '已下架',
    3: '已结束'
  }
  return map[status] ?? '未知'
}

/** 活动状态标签类型 */
export function eventStatusType(status: number): string {
  const map: Record<number, string> = {
    0: 'info',
    1: 'success',
    2: 'warning',
    3: ''
  }
  return map[status] ?? ''
}

/** 订单状态文本 */
export function orderStatusText(status: number): string {
  const map: Record<number, string> = {
    0: '待支付',
    1: '已支付',
    2: '已出票',
    3: '已退票',
    4: '已取消',
    5: '已完成'
  }
  return map[status] ?? '未知'
}

/** 订单状态标签类型 */
export function orderStatusType(status: number): string {
  const map: Record<number, string> = {
    0: 'warning',
    1: 'success',
    2: '',
    3: 'danger',
    4: 'info',
    5: ''
  }
  return map[status] ?? ''
}

/** 活动分类名称 */
export function categoryName(category: number): string {
  const map: Record<number, string> = {
    1: '演唱会',
    2: '话剧歌剧',
    3: '音乐会',
    4: '体育赛事',
    5: '展览休闲'
  }
  return map[category] ?? '其他'
}

/** 格式化时间 (ISO → yyyy-MM-dd HH:mm) */
export function formatTime(t: string | null | undefined): string {
  return t ? t.substring(0, 16).replace('T', ' ') : ''
}

/** 格式化精确时间 (ISO → yyyy-MM-dd HH:mm:ss) */
export function formatTimeFull(t: string | null | undefined): string {
  return t ? t.substring(0, 19).replace('T', ' ') : ''
}

/** 格式化倒计时秒数 → m:ss */
export function formatCountdown(seconds: number): string {
  const m = Math.floor(seconds / 60)
  const s = seconds % 60
  return `${m}:${s.toString().padStart(2, '0')}`
}
