import { mergeAttributes, Node } from '@tiptap/core'

export const CitationNode = Node.create({
  name: 'citation',
  group: 'inline',
  inline: true,
  atom: true,
  selectable: true,

  addOptions() {
    return {
      labelResolver: (referenceId) => `[${referenceId ?? '?'}]`,
    }
  },

  addAttributes() {
    return {
      referenceId: {
        default: null,
        parseHTML: (element) => Number(element.dataset.citationReferenceId) || null,
      },
    }
  },

  parseHTML() {
    return [{ tag: 'span[data-citation-reference-id]' }]
  },

  renderHTML({ node, HTMLAttributes }) {
    const referenceId = node.attrs.referenceId
    return ['span', mergeAttributes(HTMLAttributes, {
      class: 'paper-citation',
      'data-citation-reference-id': referenceId,
      contenteditable: 'false',
    }), this.options.labelResolver(referenceId)]
  },

  renderText({ node }) {
    return this.options.labelResolver(node.attrs.referenceId)
  },
})

export default CitationNode
