import { Extension } from '@tiptap/core'

export const FirstLineIndent = Extension.create({
  name: 'firstLineIndent',

  addGlobalAttributes() {
    return [{
      types: ['paragraph'],
      attributes: {
        firstLineIndent: {
          default: 0,
          parseHTML: (element) => Number.parseFloat(element.style.textIndent) || 0,
          renderHTML: (attributes) => {
            const value = Number(attributes.firstLineIndent || 0)
            return value > 0 ? { style: `text-indent: ${value}em` } : {}
          },
        },
      },
    }]
  },

  addCommands() {
    return {
      setFirstLineIndent: (value) => ({ commands }) => commands.updateAttributes('paragraph', {
        firstLineIndent: Math.max(0, Math.min(10, Number(value) || 0)),
      }),
    }
  },
})

export default FirstLineIndent
