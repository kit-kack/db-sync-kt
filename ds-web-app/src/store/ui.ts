import { atom } from 'jotai'
import type { ReactNode } from 'react'

export const $bannerUi = atom<null | ReactNode>(null)
