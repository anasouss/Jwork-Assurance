import type { ReferenceOption } from "../types";

export function configuredGridUsageIds(
  lines: readonly ReferenceOption[] = [],
  formulas: readonly ReferenceOption[] = [],
) {
  const ids = new Set<string>();
  for (const options of [lines, formulas]) {
    for (const option of options) {
      if (option.usageId && option.actif !== false) ids.add(String(option.usageId));
    }
  }
  return ids;
}
