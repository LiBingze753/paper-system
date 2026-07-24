export function createChapterSaver(save, delay = 800) {
  let timer = null
  let pendingPayload = null
  let inFlight = null
  const state = {
    status: 'idle',
    error: '',
    lastResult: null,
  }

  async function performSave(payload) {
    state.status = 'saving'
    state.error = ''
    try {
      const result = await save(payload)
      state.lastResult = result
      if (pendingPayload
          && pendingPayload.chapterId === payload.chapterId
          && result?.lockVersion !== undefined) {
        pendingPayload = { ...pendingPayload, lockVersion: result.lockVersion }
      }
      state.status = pendingPayload ? 'waiting' : 'saved'
      return result
    } catch (error) {
      state.status = error.status === 409 ? 'conflict' : 'error'
      state.error = error.message || '保存失败'
      pendingPayload = null
      return null
    }
  }

  function ensureWorker() {
    if (inFlight) return inFlight
    const worker = (async () => {
      while (pendingPayload) {
        const payload = pendingPayload
        pendingPayload = null
        const result = await performSave(payload)
        if (!result) return null
      }
      return state.lastResult
    })()
    inFlight = worker.finally(() => {
      inFlight = null
      if (pendingPayload) ensureWorker()
    })
    return inFlight
  }

  async function saveNow(payload) {
    pendingPayload = payload
    return flush()
  }

  function schedule(payload) {
    if (timer) clearTimeout(timer)
    pendingPayload = payload
    state.status = 'waiting'
    timer = setTimeout(() => {
      timer = null
      if (pendingPayload) ensureWorker()
    }, delay)
  }

  async function flush() {
    if (timer) {
      clearTimeout(timer)
      timer = null
    }
    while (pendingPayload || inFlight) {
      const result = await ensureWorker()
      if (!result) return null
    }
    return state.lastResult
  }

  function cancel() {
    if (timer) clearTimeout(timer)
    timer = null
    pendingPayload = null
  }

  return { state, schedule, saveNow, flush, cancel }
}
