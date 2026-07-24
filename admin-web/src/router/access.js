export function resolveAccess(to, user) {
  if (to.meta.public) return true
  if (!user?.username) {
    return { path: '/login', query: { redirect: to.fullPath } }
  }
  if (to.meta.roles && !to.meta.roles.includes(user.role)) {
    const home = user.role === 'admin'
      ? '/templates'
      : user.role === 'teacher' ? '/reviews/pending' : '/papers'
    return { path: home }
  }
  return true
}
