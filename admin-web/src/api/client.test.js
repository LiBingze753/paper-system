import { beforeEach, describe, expect, it, vi } from 'vitest'
import { api, setSession, setUnauthorizedHandler } from './client'

function memoryStorage() {
  const data = new Map()
  return {
    getItem: (key) => data.get(key) ?? null,
    setItem: (key, value) => data.set(key, String(value)),
    removeItem: (key) => data.delete(key),
  }
}

describe('API 会话与错误处理', () => {
  beforeEach(() => {
    globalThis.localStorage = memoryStorage()
    globalThis.window = { location: { hostname: 'localhost' } }
  })

  it('401 时清除本地会话并通知登录失效', async () => {
    setSession('expired-token', { username: 'student' })
    const onUnauthorized = vi.fn()
    setUnauthorizedHandler(onUnauthorized)
    globalThis.fetch = vi.fn().mockResolvedValue({
      status: 401,
      text: async () => JSON.stringify({ code: 401, message: '登录已失效' }),
    })

    await expect(api.me()).rejects.toMatchObject({ status: 401 })
    expect(localStorage.getItem('pps_token')).toBeNull()
    expect(localStorage.getItem('pps_user')).toBeNull()
    expect(onUnauthorized).toHaveBeenCalledOnce()
  })

  it('保留 409 状态供编辑器展示并发冲突', async () => {
    globalThis.fetch = vi.fn().mockResolvedValue({
      status: 409,
      text: async () => JSON.stringify({ code: 409, message: '章节已被更新' }),
    })

    await expect(api.updateChapter(3, 8, { content: '新内容', lockVersion: 1 }))
      .rejects.toMatchObject({ status: 409, code: 409, message: '章节已被更新' })
  })

  it('PDF 下载保留服务端 UTF-8 文件名', async () => {
    globalThis.fetch = vi.fn().mockResolvedValue({
      ok: true,
      status: 200,
      headers: { get: () => "attachment; filename*=UTF-8''%E7%A4%BA%E4%BE%8B.pdf" },
      blob: async () => new Blob(['%PDF'], { type: 'application/pdf' }),
    })

    const download = await api.exportPdf(8)

    expect(download.filename).toBe('示例.pdf')
    expect(download.blob.type).toBe('application/pdf')
  })

  it('模板列表把学院、类型和状态编码到查询参数', async () => {
    globalThis.fetch = vi.fn().mockResolvedValue({
      status: 200,
      text: async () => JSON.stringify({ code: 0, data: [] }),
    })

    await api.listTemplates({ collegeId: 2, paperType: 'course', status: 'enabled' })

    expect(fetch.mock.calls[0][0]).toContain('/templates?collegeId=2&paperType=course&status=enabled')
  })
})
