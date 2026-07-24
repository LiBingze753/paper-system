function apiBase() {
  if (import.meta.env.PROD) return '/api/v1'
  const host = typeof window !== 'undefined' ? window.location.hostname : 'localhost'
  return `http://${host}:8080/api/v1`
}

const TOKEN_KEY = 'pps_token'
const USER_KEY = 'pps_user'
let unauthorizedHandler = null

export function setUnauthorizedHandler(handler) {
  unauthorizedHandler = handler
}

export function getToken() {
  return localStorage.getItem(TOKEN_KEY) || ''
}

export function setSession(token, user) {
  localStorage.setItem(TOKEN_KEY, token)
  localStorage.setItem(USER_KEY, JSON.stringify(user))
}

export function clearSession() {
  localStorage.removeItem(TOKEN_KEY)
  localStorage.removeItem(USER_KEY)
}

export function currentUser() {
  const raw = localStorage.getItem(USER_KEY)
  if (!raw) return null
  try {
    return JSON.parse(raw)
  } catch {
    return null
  }
}

async function request(path, options = {}) {
  const headers = { ...(options.headers || {}) }
  if (!(options.body instanceof FormData)) headers['Content-Type'] = 'application/json'
  const token = getToken()
  if (token) headers.Authorization = `Bearer ${token}`

  let res
  try {
    res = await fetch(`${apiBase()}${path}`, {
      ...options,
      headers,
    })
  } catch {
    throw new Error('无法连接服务器，请稍后重试')
  }
  if (res.status === 401) {
    clearSession()
    unauthorizedHandler?.()
  }

  const text = await res.text()
  let body
  try {
    body = text ? JSON.parse(text) : {}
  } catch {
    if (res.status === 502 || res.status === 503) {
      throw new Error('服务暂时不可用，请稍后刷新重试')
    }
    throw new Error(`服务器返回异常（HTTP ${res.status}），请刷新重试`)
  }
  if (body.code !== 0) {
    const err = new Error(body.message || '请求失败')
    err.code = body.code
    err.status = res.status
    throw err
  }
  return body.data
}

async function requestBlob(path) {
  const headers = {}
  const token = getToken()
  if (token) headers.Authorization = `Bearer ${token}`
  let res
  try {
    res = await fetch(`${apiBase()}${path}`, { headers })
  } catch {
    throw new Error('无法连接服务器，请稍后重试')
  }
  if (res.status === 401) {
    clearSession()
    unauthorizedHandler?.()
  }
  if (!res.ok) {
    let body = {}
    try { body = await res.json() } catch { /* ignore non-JSON errors */ }
    const err = new Error(body.message || `下载失败（HTTP ${res.status}）`)
    err.code = body.code
    err.status = res.status
    throw err
  }
  return res.blob()
}

function downloadFilename(disposition, fallback) {
  const encoded = disposition?.match(/filename\*=UTF-8''([^;]+)/i)?.[1]
  if (encoded) {
    try { return decodeURIComponent(encoded.replace(/^"|"$/g, '')) } catch { /* use fallback */ }
  }
  const plain = disposition?.match(/filename="?([^";]+)"?/i)?.[1]
  return plain || fallback
}

async function requestDownload(path, fallback) {
  const headers = {}
  const token = getToken()
  if (token) headers.Authorization = `Bearer ${token}`
  let res
  try {
    res = await fetch(`${apiBase()}${path}`, { headers })
  } catch {
    throw new Error('无法连接服务器，请稍后重试')
  }
  if (res.status === 401) {
    clearSession()
    unauthorizedHandler?.()
  }
  if (!res.ok) {
    let body = {}
    try { body = await res.json() } catch { /* ignore non-JSON errors */ }
    const err = new Error(body.message || `下载失败（HTTP ${res.status}）`)
    err.code = body.code
    err.status = res.status
    throw err
  }
  return {
    blob: await res.blob(),
    filename: downloadFilename(res.headers.get('Content-Disposition'), fallback),
  }
}

export const api = {
  login: (username, password) =>
    request('/auth/login', {
      method: 'POST',
      body: JSON.stringify({ username, password }),
    }),
  register: (payload) =>
    request('/auth/register', {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
  listRegisterColleges: () => request('/auth/colleges'),
  changePassword: (oldPassword, newPassword) =>
    request('/auth/password', {
      method: 'PUT',
      body: JSON.stringify({ oldPassword, newPassword }),
    }),
  me: () => request('/auth/me'),
  logout: () => request('/auth/logout', { method: 'POST' }),
  listColleges: (status) =>
    request(status ? `/colleges?status=${status}` : '/colleges'),
  createCollege: (payload) =>
    request('/colleges', { method: 'POST', body: JSON.stringify(payload) }),
  updateCollege: (id, payload) =>
    request(`/colleges/${id}`, { method: 'PUT', body: JSON.stringify(payload) }),
  deleteCollege: (id) => request(`/colleges/${id}`, { method: 'DELETE' }),
  listTemplates: (query = {}) => {
    const q = new URLSearchParams()
    if (query.collegeId) q.set('collegeId', String(query.collegeId))
    if (query.paperType) q.set('paperType', query.paperType)
    if (query.status) q.set('status', query.status)
    const suffix = q.toString()
    return request(suffix ? `/templates?${suffix}` : '/templates')
  },
  getTemplate: (id) => request(`/templates/${id}`),
  createTemplate: (payload) =>
    request('/templates', { method: 'POST', body: JSON.stringify(payload) }),
  publishTemplate: (id, payload) =>
    request(`/templates/${id}`, { method: 'PUT', body: JSON.stringify(payload) }),
  setTemplateStatus: (id, status) =>
    request(`/templates/${id}/status`, {
      method: 'PATCH',
      body: JSON.stringify({ status }),
    }),
  getVersion: (id, ver) => request(`/templates/${id}/versions/${ver}`),
  listVersions: (id) => request(`/templates/${id}/versions`),
  listUsers: (query = {}) => {
    const q = new URLSearchParams()
    if (query.role) q.set('role', query.role)
    if (query.collegeId) q.set('collegeId', String(query.collegeId))
    if (query.status) q.set('status', query.status)
    const qs = q.toString()
    return request(qs ? `/users?${qs}` : '/users')
  },
  getUser: (id) => request(`/users/${id}`),
  createUser: (payload) =>
    request('/users', { method: 'POST', body: JSON.stringify(payload) }),
  updateUser: (id, payload) =>
    request(`/users/${id}`, { method: 'PUT', body: JSON.stringify(payload) }),
  setUserStatus: (id, status) =>
    request(`/users/${id}/status`, {
      method: 'PUT',
      body: JSON.stringify({ status }),
    }),
  resetUserPassword: (id, password) =>
    request(`/users/${id}/password`, {
      method: 'PUT',
      body: JSON.stringify({ password }),
    }),
  deleteUser: (id) => request(`/users/${id}`, { method: 'DELETE' }),
  listPapers: () => request('/papers'),
  listPaperTeachers: () => request('/papers/teachers'),
  getPaper: (id) => request(`/papers/${id}`),
  previewPaper: (id) => request(`/papers/${id}/preview`),
  createPaper: (payload) =>
    request('/papers', { method: 'POST', body: JSON.stringify(payload) }),
  updatePaper: (id, payload) =>
    request(`/papers/${id}`, { method: 'PUT', body: JSON.stringify(payload) }),
  deletePaper: (id) => request(`/papers/${id}`, { method: 'DELETE' }),
  updateChapter: (paperId, chapterId, payload) =>
    request(`/papers/${paperId}/chapters/${chapterId}`, {
      method: 'PUT',
      body: JSON.stringify(payload),
    }),
  listResources: (chapterId) => request(`/resources?chapterId=${encodeURIComponent(chapterId)}`),
  uploadImage: (paperId, chapterId, file) => {
    const form = new FormData()
    form.append('paperId', paperId)
    form.append('chapterId', chapterId)
    form.append('file', file)
    return request('/resources/images', { method: 'POST', body: form })
  },
  resourceContent: (id) => requestBlob(`/resources/${id}/content`),
  deleteResource: (id) => request(`/resources/${id}`, { method: 'DELETE' }),
  listReferences: (paperId) => request(`/papers/${paperId}/references`),
  createReference: (paperId, payload) =>
    request(`/papers/${paperId}/references`, { method: 'POST', body: JSON.stringify(payload) }),
  updateReference: (paperId, id, payload) =>
    request(`/papers/${paperId}/references/${id}`, { method: 'PUT', body: JSON.stringify(payload) }),
  deleteReference: (paperId, id) =>
    request(`/papers/${paperId}/references/${id}`, { method: 'DELETE' }),
  reorderReferences: (paperId, referenceIds) =>
    request(`/papers/${paperId}/references/reorder`, {
      method: 'POST',
      body: JSON.stringify({ referenceIds }),
    }),
  exportDocx: (paperId) => requestDownload(`/papers/${paperId}/export/docx`, 'paper.docx'),
  exportPdf: (paperId) => requestDownload(`/papers/${paperId}/export/pdf`, 'paper.pdf'),
  submitPaper: (paperId) =>
    request('/papers/submit', { method: 'POST', body: JSON.stringify({ paperId }) }),
  pendingReviews: () => request('/reviews/pending'),
  getSnapshot: (id) => request(`/reviews/snapshots/${id}`),
  paperReviewDetail: (paperId) => request(`/papers/detail/${paperId}`),
  paperHistory: (paperId) => request(`/papers/history/${paperId}`),
  listAnnotations: (paperId) => request(`/papers/annotation/${paperId}`),
  createAnnotation: (payload) =>
    request('/papers/annotation', { method: 'POST', body: JSON.stringify(payload) }),
  updateAnnotation: (id, payload) =>
    request(`/papers/annotation/${id}`, { method: 'PUT', body: JSON.stringify(payload) }),
  deleteAnnotation: (id) => request(`/papers/annotation/${id}`, { method: 'DELETE' }),
  reviewPaper: (payload) =>
    request('/reviews', { method: 'POST', body: JSON.stringify(payload) }),
}
