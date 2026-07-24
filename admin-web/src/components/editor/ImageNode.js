import { mergeAttributes, Node } from '@tiptap/core'

export function buildImageNode(resource, options = {}) {
  return {
    type: 'image',
    attrs: {
      resourceId: Number(resource.id),
      caption: options.caption ?? resource.caption ?? resource.originalName ?? '',
      alignment: options.alignment || 'center',
      widthPercent: Number(options.widthPercent || 70),
    },
  }
}

export const ImageNode = Node.create({
  name: 'image',
  group: 'block',
  atom: true,
  selectable: true,
  draggable: true,

  addOptions() {
    return {
      resourceUrl: () => '',
    }
  },

  addAttributes() {
    return {
      resourceId: {
        default: null,
        parseHTML: (element) => Number(element.dataset.resourceId) || null,
      },
      caption: {
        default: '',
        parseHTML: (element) => element.dataset.caption || '',
      },
      alignment: {
        default: 'center',
        parseHTML: (element) => element.dataset.alignment || 'center',
      },
      widthPercent: {
        default: 70,
        parseHTML: (element) => Number(element.dataset.widthPercent) || 70,
      },
    }
  },

  parseHTML() {
    return [{ tag: 'figure[data-paper-image]' }]
  },

  renderHTML({ node, HTMLAttributes }) {
    const { resourceId, caption, alignment, widthPercent } = node.attrs
    const url = this.options.resourceUrl(resourceId)
    const figureAttributes = mergeAttributes(HTMLAttributes, {
      'data-paper-image': '',
      'data-resource-id': resourceId,
      'data-caption': caption || '',
      'data-alignment': alignment,
      'data-width-percent': widthPercent,
      class: `paper-image align-${alignment}`,
      style: `width:${widthPercent}%`,
    })
    const image = url
      ? ['img', { src: url, alt: caption || `图片 ${resourceId}`, draggable: 'false' }]
      : ['div', { class: 'paper-image-missing' }, `图片 ${resourceId}`]
    return ['figure', figureAttributes, image, ['figcaption', {}, caption || '']]
  },
})

export default ImageNode
