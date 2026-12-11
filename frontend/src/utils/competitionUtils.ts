/**
 * 竞赛状态颜色配置映射
 * 包含文字颜色 (textColor) 和 圆点颜色 (dotColor)
 */
export const COMPETITION_STATUS_COLORS: Record<string, { textColor: string; dotColor: string; bgColor: string }> = {
  PUBLISHED: {
    textColor: 'text-emerald-600',
    dotColor: 'bg-emerald-500',
    bgColor: 'bg-emerald-50'
  },
  REGISTRATION: {
    textColor: 'text-green-600',
    dotColor: 'bg-green-500',
    bgColor: 'bg-green-50'
  },
  PREPARING: {
    textColor: 'text-zinc-500',
    dotColor: 'bg-zinc-400',
    bgColor: 'bg-zinc-50'
  },
  ONGOING: {
    textColor: 'text-blue-600',
    dotColor: 'bg-blue-500',
    bgColor: 'bg-blue-50'
  },
  REVIEWING: {
    textColor: 'text-indigo-600',
    dotColor: 'bg-indigo-500',
    bgColor: 'bg-indigo-50'
  },
  RESULT_ANNOUNCED: {
    textColor: 'text-rose-600',
    dotColor: 'bg-rose-500',
    bgColor: 'bg-rose-50'
  },
  ENDED: {
    textColor: 'text-gray-500',
    dotColor: 'bg-gray-400',
    bgColor: 'bg-gray-50'
  },
  CANCELLED: {
    textColor: 'text-red-600',
    dotColor: 'bg-red-500',
    bgColor: 'bg-red-50'
  }
}

/**
 * 获取竞赛级别标签 (国际化)
 * @param level 级别代码或名称
 * @param t i18n 转换函数
 */
export const getLevelLabel = (level: string, t: any) => {
  return t(`competition.levels.${level}`) || level
}

/**
 * 获取竞赛类型标签 (国际化)
 * @param type 类型代码或名称
 * @param t i18n 转换函数
 */
export const getTypeLabel = (type: string, t: any) => {
  return t(`competition.types.${type}`) || type
}

/**
 * 获取状态颜色配置
 * @param status 状态码
 */
export const getStatusConfig = (status: string) => {
  return COMPETITION_STATUS_COLORS[status] || {
    textColor: 'text-gray-500',
    dotColor: 'bg-gray-400',
    bgColor: 'bg-gray-50'
  }
}
