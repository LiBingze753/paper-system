import { describe, expect, it, vi } from 'vitest'
import { applyBlockStyle, toolbarState } from './editorCommands'

function mockEditor() {
  const chain = {
    focus: vi.fn(() => chain),
    setParagraph: vi.fn(() => chain),
    toggleHeading: vi.fn(() => chain),
    setTextAlign: vi.fn(() => chain),
    setFirstLineIndent: vi.fn(() => chain),
    run: vi.fn(() => true),
  }
  return {
    chain: vi.fn(() => chain),
    isActive: vi.fn((name, attrs) => name === 'bold' || (name === 'heading' && attrs?.level === 2)),
    getAttributes: vi.fn((name) => name === 'paragraph' ? { firstLineIndent: 2 } : { textAlign: 'justify' }),
    chainApi: chain,
  }
}

describe('editorCommands', () => {
  it('derives a stable toolbar state from the editor selection', () => {
    const editor = mockEditor()

    expect(toolbarState(editor)).toEqual({
      block: 'heading-2',
      bold: true,
      alignment: 'justify',
      firstLineIndent: 2,
    })
  })

  it('applies paragraph and heading styles through a focused chain', () => {
    const paragraphEditor = mockEditor()
    applyBlockStyle(paragraphEditor, 'paragraph')
    expect(paragraphEditor.chainApi.setParagraph).toHaveBeenCalled()
    expect(paragraphEditor.chainApi.run).toHaveBeenCalled()

    const headingEditor = mockEditor()
    applyBlockStyle(headingEditor, 'heading-3')
    expect(headingEditor.chainApi.toggleHeading).toHaveBeenCalledWith({ level: 3 })
    expect(headingEditor.chainApi.run).toHaveBeenCalled()
  })

  it('does nothing safely when the editor has not mounted', () => {
    expect(toolbarState(null)).toEqual({
      block: 'paragraph',
      bold: false,
      alignment: 'left',
      firstLineIndent: 0,
    })
    expect(applyBlockStyle(null, 'heading-1')).toBe(false)
  })
})
