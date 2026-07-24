import { api, clearSession, currentUser as readUser, setSession } from '../api/client'
import {
  DEFAULT_FORMAT,
  buildCourseStructure,
  buildGraduationStructure,
} from '../data/seed'

export { currentUser } from '../api/client'

export async function login(username, password) {
  const data = await api.login(username, password)
  setSession(data.token, data.user)
  return data.user
}

export async function register(payload) {
  return api.register(payload)
}

export async function listRegisterColleges() {
  return api.listRegisterColleges()
}

export async function changePassword(oldPassword, newPassword) {
  return api.changePassword(oldPassword, newPassword)
}

export async function logout() {
  try {
    await api.logout()
  } catch {
    // ignore
  }
  clearSession()
}

export async function listColleges(status) {
  return api.listColleges(status)
}

export async function saveCollege(college) {
  const payload = {
    name: college.name,
    code: college.code,
    status: college.status,
  }
  if (college.id) {
    return api.updateCollege(college.id, payload)
  }
  return api.createCollege(payload)
}

export async function removeCollege(id) {
  return api.deleteCollege(id)
}

export async function listUsers(query) {
  return api.listUsers(query)
}

export async function saveUser(user) {
  if (user.id) {
    return api.updateUser(user.id, {
      name: user.name,
      role: user.role,
      collegeId: user.collegeId,
      status: user.status,
    })
  }
  return api.createUser({
    username: user.username,
    password: user.password,
    name: user.name,
    role: user.role,
    collegeId: user.collegeId,
    status: user.status,
  })
}

export async function removeUser(id) {
  return api.deleteUser(id)
}

export async function setUserStatus(id, status) {
  return api.setUserStatus(id, status)
}

export async function resetUserPassword(id, password) {
  return api.resetUserPassword(id, password)
}

export async function listTemplates(query) {
  return api.listTemplates(query)
}

export async function getTemplate(id) {
  return api.getTemplate(id)
}

export async function saveTemplate(payload) {
  const body = {
    name: payload.name,
    collegeId: payload.collegeId,
    paperType: payload.paperType,
    status: payload.status,
    structure: payload.structure,
    format: payload.format,
  }
  if (payload.id) {
    return api.publishTemplate(payload.id, body)
  }
  return api.createTemplate(body)
}

export async function setTemplateStatus(id, status) {
  return api.setTemplateStatus(id, status)
}

export function defaultStructureByType(paperType) {
  if (paperType === 'course') return buildCourseStructure()
  return buildGraduationStructure()
}

export function defaultFormat() {
  return JSON.parse(JSON.stringify(DEFAULT_FORMAT))
}

export function resetDemoData() {
  throw new Error('暂无可用数据，请稍后重试')
}

export function ensureSeed() {
}
