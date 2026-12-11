export const normalizeMatchScore = (score: number | null | undefined) => {
  if (score == null || Number.isNaN(Number(score))) return 0
  const numericScore = Number(score)
  if (numericScore <= 1) return Math.max(0, numericScore)
  return Math.min(Math.max(numericScore / 100, 0), 1)
}

export const getMatchPercent = (score: number | null | undefined) => {
  return Math.round(normalizeMatchScore(score) * 100)
}
