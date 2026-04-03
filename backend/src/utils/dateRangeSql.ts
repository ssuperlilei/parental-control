const DATE_ONLY = /^\d{4}-\d{2}-\d{2}$/

/**
 * Query param YYYY-MM-DD means whole calendar day (DB session UTC, +00:00).
 * Plain date string alone compares as midnight only and breaks inclusive end filters.
 */
export function sqlDatetimeLowerBound(value: string): string {
  return DATE_ONLY.test(value) ? `${value} 00:00:00` : value
}

export function sqlDatetimeUpperClause(
  column: string,
  value: string,
): { sql: string; bound: string } {
  if (DATE_ONLY.test(value)) {
    const [y, m, d] = value.split('-').map(Number)
    const next = new Date(Date.UTC(y, m - 1, d + 1))
    const bound = next.toISOString().slice(0, 19).replace('T', ' ')
    return { sql: `${column} < ?`, bound }
  }
  return { sql: `${column} <= ?`, bound: value }
}
