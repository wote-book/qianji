export const IDENTITY_OPTIONS = [
  { value: 'MIDDLE_SCHOOL', label: '中学生' },
  { value: 'COLLEGE', label: '大学生' },
  { value: 'EMPLOYEE', label: '上班族' },
  { value: 'BOSS', label: '老板 / 个体' },
  { value: 'OTHER', label: '其他' }
]

export const IDENTITY_LABELS = IDENTITY_OPTIONS.reduce((map, item) => {
  map[item.value] = item.label
  return map
}, {})

export function identityLabel(value) {
  return IDENTITY_LABELS[value] || '未设置'
}
