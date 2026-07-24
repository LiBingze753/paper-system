import { Table } from '@tiptap/extension-table'

export const AcademicTable = Table.extend({
  addAttributes() {
    return {
      ...(this.parent?.() || {}),
      tableStyle: {
        default: 'grid',
        parseHTML: (element) => element.dataset.tableStyle || 'grid',
        renderHTML: (attributes) => ({ 'data-table-style': attributes.tableStyle || 'grid' }),
      },
      caption: {
        default: '',
        parseHTML: (element) => element.dataset.caption || '',
        renderHTML: (attributes) => ({ 'data-caption': attributes.caption || '' }),
      },
    }
  },
})

export default AcademicTable
