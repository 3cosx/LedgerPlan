import { useState } from 'react'

export function useEditor<T>() {
  const [state, setState] = useState<{ version: number; open: boolean; value?: T }>({ version: 0, open: false })

  function edit(value?: T) {
    setState((current) => ({ version: current.version + 1, open: true, value }))
  }

  function close() {
    // A save that finished late must not close a newly opened form.
    setState((current) => current.version === state.version ? { ...current, open: false } : current)
  }

  return { ...state, edit, close }
}
