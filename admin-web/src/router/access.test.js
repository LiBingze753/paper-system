import { describe, expect, it } from 'vitest'
import { resolveAccess } from './access'

describe('角色路由', () => {
  it('未登录访问受保护页面时返回登录页和原地址', () => {
    expect(resolveAccess({ fullPath: '/papers/3', meta: {} }, null)).toEqual({
      path: '/login',
      query: { redirect: '/papers/3' },
    })
  })

  it('学生不能进入教师待批阅页', () => {
    const to = { fullPath: '/reviews/pending', meta: { roles: ['teacher'] } }
    expect(resolveAccess(to, { role: 'student', username: 's1' })).toEqual({ path: '/papers' })
  })

  it('教师可以进入教师待批阅页', () => {
    const to = { fullPath: '/reviews/pending', meta: { roles: ['teacher'] } }
    expect(resolveAccess(to, { role: 'teacher', username: 't1' })).toBe(true)
  })

  it('教师误入学生页面时返回教师首页而不是形成重定向循环', () => {
    const to = { fullPath: '/papers', meta: { roles: ['student'] } }
    expect(resolveAccess(to, { role: 'teacher', username: 't1' })).toEqual({ path: '/reviews/pending' })
  })
})
