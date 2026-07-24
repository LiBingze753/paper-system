import { describe, expect, it, vi } from 'vitest'
import { createChapterSaver } from './chapterSave'

describe('章节自动保存', () => {
  it('防抖期间只保存最后一次输入', async () => {
    vi.useFakeTimers()
    const save = vi.fn().mockResolvedValue({ lockVersion: 2 })
    const saver = createChapterSaver(save, 500)

    saver.schedule({ content: '第一稿', lockVersion: 1 })
    saver.schedule({ content: '最终稿', lockVersion: 1 })
    await vi.advanceTimersByTimeAsync(500)

    expect(save).toHaveBeenCalledOnce()
    expect(save).toHaveBeenCalledWith({ content: '最终稿', lockVersion: 1 })
    expect(saver.state.status).toBe('saved')
    vi.useRealTimers()
  })

  it('409 时进入冲突状态并保留错误信息', async () => {
    const error = Object.assign(new Error('章节已被更新'), { status: 409 })
    const saver = createChapterSaver(vi.fn().mockRejectedValue(error), 10)

    await saver.saveNow({ content: '本地内容', lockVersion: 0 })

    expect(saver.state.status).toBe('conflict')
    expect(saver.state.error).toBe('章节已被更新')
  })

  it('提交等关键动作前会立即刷新仍在防抖中的正文', async () => {
    vi.useFakeTimers()
    const save = vi.fn().mockResolvedValue({ lockVersion: 3 })
    const saver = createChapterSaver(save, 900)
    saver.schedule({ chapterId: 2, content: '最后输入', lockVersion: 2 })

    await saver.flush()

    expect(save).toHaveBeenCalledOnce()
    expect(save).toHaveBeenCalledWith({ chapterId: 2, content: '最后输入', lockVersion: 2 })
    vi.useRealTimers()
  })

  it('串行等待在途保存并用最新版本保存后续输入', async () => {
    vi.useFakeTimers()
    let resolveFirst
    const first = new Promise((resolve) => { resolveFirst = resolve })
    const save = vi.fn()
      .mockImplementationOnce(() => first)
      .mockResolvedValueOnce({ lockVersion: 3 })
    const saver = createChapterSaver(save, 100)

    saver.schedule({ chapterId: 2, content: 'A', lockVersion: 1 })
    await vi.advanceTimersByTimeAsync(100)
    saver.schedule({ chapterId: 2, content: 'B', lockVersion: 1 })
    const flushed = saver.flush()

    expect(save).toHaveBeenCalledTimes(1)
    resolveFirst({ lockVersion: 2 })
    await flushed

    expect(save).toHaveBeenCalledTimes(2)
    expect(save).toHaveBeenLastCalledWith({ chapterId: 2, content: 'B', lockVersion: 2 })
    vi.useRealTimers()
  })
})
