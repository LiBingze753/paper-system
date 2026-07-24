export function normalizeSelection(content, rangeStart, rangeEnd) {
  const text = String(content ?? '')
  if (!Number.isInteger(rangeStart) || !Number.isInteger(rangeEnd)
      || rangeStart < 0 || rangeEnd > text.length || rangeStart >= rangeEnd) return null
  return { rangeStart, rangeEnd, selectedText: text.slice(rangeStart, rangeEnd) }
}

export function selectionFromDom(root, selection = globalThis.getSelection?.()) {
  if (!root || !selection || selection.rangeCount !== 1 || selection.isCollapsed) return null
  const range = selection.getRangeAt(0)
  if (!root.contains(range.commonAncestorContainer)) return null
  const prefix = range.cloneRange()
  prefix.selectNodeContents(root)
  prefix.setEnd(range.startContainer, range.startOffset)
  const rangeStart = prefix.toString().length
  return normalizeSelection(root.textContent || '', rangeStart, rangeStart + range.toString().length)
}

export function buildHighlightSegments(content, annotations = []) {
  const text = String(content ?? '')
  const valid = annotations.filter((item) => item?.selectedText
    && Number.isInteger(item.rangeStart) && Number.isInteger(item.rangeEnd)
    && item.rangeStart >= 0 && item.rangeStart < item.rangeEnd && item.rangeEnd <= text.length
    && text.slice(item.rangeStart, item.rangeEnd) === item.selectedText)
  const boundaries = [...new Set([0, text.length, ...valid.flatMap((item) => [item.rangeStart, item.rangeEnd])])]
    .sort((left, right) => left - right)
  return boundaries.slice(0, -1).map((start, index) => {
    const end = boundaries[index + 1]
    return {
      text: text.slice(start, end),
      annotationIds: valid.filter((item) => item.rangeStart <= start && item.rangeEnd >= end)
        .map((item) => item.id),
    }
  }).filter((item) => item.text)
}
