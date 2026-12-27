import { useEffect, useRef, useState } from 'react'
import { useMutation, type UseMutationOptions } from '@tanstack/react-query'

const delay = 300
const minimum = 500

// Both timers live with the region, so a fast second navigation cannot dismiss a visible placeholder.
export function useWait(pending: boolean) {
  const [shownAt, setShownAt] = useState<number>()
  useEffect(() => {
    if (pending === (shownAt !== undefined)) return
    const ms = shownAt === undefined ? delay : Math.max(0, minimum - (performance.now() - shownAt))
    const timer = window.setTimeout(() => setShownAt(pending ? performance.now() : undefined), ms)
    return () => window.clearTimeout(timer)
  }, [pending, shownAt])
  return { waiting: pending || shownAt !== undefined, visible: shownAt !== undefined }
}

// Keep a submitting dialog open until its own indicator has finished, even when the server fails.
export function useAction<Data, Input = void>({ mutationFn, refresh, ...options }:
  Pick<UseMutationOptions<Data, Error, Input>, 'onSuccess' | 'onError'> & {
    mutationFn: (input: Input) => Promise<Data>
    refresh?: () => Promise<unknown>
  }) {
  const [spinning, setSpinning] = useState(false)
  const locked = useRef(false)
  const mutation = useMutation<Data, Error, Input>({
    ...options,
    retry: false,
    networkMode: 'always',
    mutationFn: async (input) => {
      let shownAt: number | undefined
      const timer = window.setTimeout(() => {
        shownAt = performance.now()
        setSpinning(true)
      }, delay)
      try {
        const result = await mutationFn(input)
        await refresh?.()
        return result
      } finally {
        window.clearTimeout(timer)
        if (shownAt !== undefined) {
          const remaining = minimum - (performance.now() - shownAt)
          if (remaining > 0) await new Promise((resolve) => window.setTimeout(resolve, remaining))
          setSpinning(false)
        }
      }
    },
    onSettled: () => { locked.current = false },
  })
  function mutate(...args: Parameters<typeof mutation.mutate>) {
    if (locked.current) return
    locked.current = true
    mutation.mutate(...args)
  }
  return { ...mutation, mutate, spinning }
}
