import { useAuth } from 'react-oidc-context'

import { ApiError } from '@/api/ApiError'
import { useConfig } from '@/app/config'

/**
 * Opens an uploaded file in a new tab. A plain link cannot carry the Bearer token, so the file
 * is fetched with it and shown from a temporary object URL.
 */
export function useOpenFile() {
  const { apiBaseUrl } = useConfig()
  const token = useAuth().user?.access_token

  return async (fileId: string, fileName: string): Promise<void> => {
    // Open the tab now, inside the click, so pop-up blockers allow it; fill it when ready.
    const tab = window.open('', '_blank')
    try {
      const response = await fetch(
        new URL(`${apiBaseUrl}/files/${encodeURIComponent(fileId)}`, window.location.origin),
        { headers: token ? { Authorization: `Bearer ${token}` } : {} },
      )
      if (!response.ok) throw await ApiError.fromResponse(response)
      const url = URL.createObjectURL(await response.blob())
      if (tab) {
        tab.location.href = url
        tab.document.title = fileName
      } else {
        // Pop-ups blocked: download instead.
        const link = document.createElement('a')
        link.href = url
        link.download = fileName
        link.click()
      }
      setTimeout(() => {
        URL.revokeObjectURL(url)
      }, 60_000)
    } catch (error) {
      tab?.close()
      throw error
    }
  }
}
