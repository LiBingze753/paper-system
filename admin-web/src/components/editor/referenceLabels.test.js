import { describe, expect, it } from 'vitest'
import { citationLabel, referenceLabelMap } from './referenceLabels'

describe('referenceLabels', () => {
  it('numbers references from their current list order', () => {
    const references = [{ id: 9, orderNo: 8 }, { id: 3, orderNo: 1 }]
    expect([...referenceLabelMap(references).entries()]).toEqual([['9', 1], ['3', 2]])
    expect(citationLabel(3, references)).toBe('[2]')
  })

  it('updates citation labels after references are reordered', () => {
    const before = [{ id: 9 }, { id: 3 }]
    const after = [{ id: 3 }, { id: 9 }]
    expect(citationLabel(9, before)).toBe('[1]')
    expect(citationLabel(9, after)).toBe('[2]')
  })

  it('uses a visible unresolved marker for deleted or unknown references', () => {
    expect(citationLabel(99, [{ id: 1 }])).toBe('[?]')
  })
})
